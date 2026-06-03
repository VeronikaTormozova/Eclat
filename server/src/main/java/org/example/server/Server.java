package org.example.server;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.example.server.model.DatabaseManager;
import org.example.shared.Message;
import java.io.*;
import java.net.*;
import java.util.*;


public class Server extends Application {
    private static final int PORT = 8080;
    private static final Map<String, PrintWriter> clients = new HashMap<>();

    private static org.example.server.controller.ServerController serverController;
    private static final Map<String, List<String>> sessionLogs = new HashMap<>();

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) throws Exception {
        DatabaseManager.initDatabase();
        new Thread(this::startSocketServer).start();
        FXMLLoader fxmlLoader = new FXMLLoader(Server.class.getResource("view/server-view.fxml"));
        primaryStage.initStyle(StageStyle.UNDECORATED);
        primaryStage.setScene(new Scene(fxmlLoader.load(), 850, 550));
        primaryStage.setTitle("Éclat Server");
        primaryStage.show();
    }

    private void startSocketServer() {
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                Socket clientSocket = serverSocket.accept();
                new Thread(new ClientHandler(clientSocket)).start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    static class ClientHandler implements Runnable {
        private final Socket socket;
        private PrintWriter out;
        private BufferedReader in;
        private String phone;
        private String currentChatPartner = "";

        public ClientHandler(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try {
                in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                out = new PrintWriter(socket.getOutputStream(), true);

                String authXml = in.readLine();
                if (authXml == null) return;
                Message authMsg = Message.fromXml(authXml);

                this.phone = authMsg.getFrom();
                String inputPass = authMsg.getPassword();
                String dbResult = null;

                synchronized (clients) {
                    if (clients.containsKey(this.phone)) {
                        Message errorMessage = new Message();
                        errorMessage.setFrom("Server");
                        errorMessage.setTo(this.phone);
                        errorMessage.setType("auth_error");
                        errorMessage.setText("user_already_online");
                        out.println(errorMessage.toXml());
                        return;
                    }
                }

                if (authMsg.getType().equals("login_request")) {
                    dbResult = DatabaseManager.loginUser(this.phone, inputPass);
                    if (dbResult == null) {
                        boolean userExists = DatabaseManager.isPhoneExists(this.phone);
                        String errorDetail = userExists ? "wrong_password" : "user_not_found";

                        Message errorMessage = new Message();
                        errorMessage.setFrom("Server");
                        errorMessage.setTo(this.phone);
                        errorMessage.setType("auth_error");
                        errorMessage.setText(errorDetail);

                        out.println(errorMessage.toXml());
                        return;
                    }
                } else if (authMsg.getType().equals("register_request")) {
                    String rawText = authMsg.getText();
                    String[] data = rawText.split(" \\| ");

                    String inputUsername = (data.length > 0) ? data[0] : "@id" + this.phone;
                    String inputDisplayName = (data.length > 1) ? data[1] : this.phone;
                    String inputBirth = (data.length > 2) ? data[2] : "not specified";
                    String inputAvatar = (data.length > 3) ? data[3] : "default";

                    if (DatabaseManager.isUsernameExists(inputUsername)) {
                        Message errorMessage = new Message();
                        errorMessage.setFrom("Server");
                        errorMessage.setTo(this.phone);
                        errorMessage.setType("auth_error");
                        errorMessage.setText("username_taken");
                        out.println(errorMessage.toXml());
                        return;
                    }

                    dbResult = DatabaseManager.registerUser(this.phone, inputUsername, inputDisplayName, inputPass, inputBirth, inputAvatar);
                    if (dbResult == null) {
                        Message errorMessage = new Message("Server", this.phone, "phone_already_exists", "auth_error");
                        out.println(errorMessage.toXml());
                        return;
                    }
                }

                synchronized (clients) {
                    clients.put(this.phone, out);
                }

                out.println(new Message("Server", this.phone, dbResult, "auth_success").toXml());
                try { Thread.sleep(50); } catch (InterruptedException ignored) {}

                for (Message h : DatabaseManager.getUserHistory(this.phone)) {
                    out.println(h.toXml());
                }

                DatabaseManager.markMessagesAsDelivered(this.phone);

                synchronized (clients) {
                    for (String senderPhone : clients.keySet()) {
                        if (DatabaseManager.hasUndeliveredMessages(senderPhone, this.phone)) {
                            Message deliveredNotification = new Message();
                            deliveredNotification.setType("status_update");
                            deliveredNotification.setFrom(this.phone);
                            deliveredNotification.setTo(senderPhone);
                            deliveredNotification.setStatus("delivered");

                            PrintWriter senderOut = clients.get(senderPhone);
                            if (senderOut != null) {
                                senderOut.println(deliveredNotification.toXml());
                            }
                        }
                    }
                }

                sendGlobalUserListUpdate();

                String line;
                while ((line = in.readLine()) != null) {
                    Message msg = Message.fromXml(line);
                    if (msg == null) continue;

                    if (msg.getType().equals("message") || msg.getType().equals("file_transfer")) {
                        String timeStr = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
                        msg.setTime(timeStr);

                        String initialStatus = "sent";

                        synchronized (clients) {
                            if (clients.containsKey(msg.getTo())) {
                                initialStatus = "delivered";
                            }
                        }
                        String activePartnerOfReceiver = Server.getClientActivePartner(msg.getTo());
                        if (this.phone.equals(activePartnerOfReceiver)) {
                            initialStatus = "read";
                        }
                        msg.setStatus(initialStatus);

                        int generatedId = DatabaseManager.saveMessage(
                            msg.getFrom(),
                            msg.getTo(),
                            msg.getText(),
                            timeStr,
                            initialStatus,
                            msg.getType()
                        );
                        msg.setId(generatedId);
                        String xmlMsg = msg.toXml();

                        Server.logMessageToSession(msg.getFrom(), msg.getTo(), msg.getText(), msg.getType());
                        sendToUser(msg.getTo(), xmlMsg);
                        sendToUser(msg.getFrom(), xmlMsg);
                        updateUserChatList(msg.getTo());
                        updateUserChatList(msg.getFrom());
                    }
                    else if (msg.getType().equals("active_chat_change")) {
                        String targetPartner = msg.getText();
                        this.currentChatPartner = targetPartner;
                        Server.setClientActivePartner(this.phone, targetPartner);

                        Server.triggerUiRefresh();

                        if (!targetPartner.isEmpty()) {
                            DatabaseManager.markMessagesAsRead(this.phone, targetPartner);

                            Message readNotification = new Message();
                            readNotification.setType("status_update");
                            readNotification.setFrom(this.phone);
                            readNotification.setTo(targetPartner);
                            readNotification.setStatus("read");

                            String statusXml = readNotification.toXml();
                            sendToUser(targetPartner, statusXml);
                            sendToUser(this.phone, statusXml);
                        }
                    }
                    else if (msg.getType().equals("search_request")) {
                        String res = DatabaseManager.searchUser(msg.getText(), this.phone);
                        if (res != null) {
                            out.println(new Message("Server", this.phone, res, "search_success").toXml());
                            String foundUserPhone = res.split("\\|\\|")[0].trim();

                            synchronized (clients) {
                                List<String> formattedChats = new ArrayList<>();
                                List<String> rawChats = DatabaseManager.getActiveChats(this.phone);
                                boolean alreadyInList = false;

                                for (String chatEntry : rawChats) {
                                    String partnerPhone = chatEntry.split(" ")[0].trim();
                                    if (partnerPhone.equals(foundUserPhone)) {
                                        alreadyInList = true;
                                    }

                                    String details = DatabaseManager.getPartnerDetails(partnerPhone);
                                    String[] parts = details.split("\\|\\|");

                                    String statusStr = Server.calculateUserStatus(partnerPhone);

                                    formattedChats.add(partnerPhone + "||" + parts[0] + "||" + parts[1] + "||" + statusStr + "||" + parts[2]);
                                }

                                if (!alreadyInList) {
                                    String[] parsed = res.split("\\|\\|");
                                    String fUsername = parsed[1].replace("@", "").trim();
                                    String fNickname = parsed[2].trim();
                                    String fAvatar = parsed[parsed.length - 1].trim();

                                    String status = Server.calculateUserStatus(foundUserPhone);

                                    String artificialEntry = foundUserPhone + "||" + fUsername + "||" + fNickname + "||" + status + "||" + fAvatar;
                                    formattedChats.add(0, artificialEntry);
                                }

                                out.println(new Message("Server", this.phone, String.join(",", formattedChats), "users_list").toXml());
                            }
                        } else {
                            out.println(new Message("Server", this.phone, "not_found", "search_error").toXml());
                        }
                    }
                    else if (msg.getType().equals("check_phone_request")) {
                        String phoneToCheck = msg.getText();
                        boolean exists = DatabaseManager.isPhoneExists(phoneToCheck);

                        Message reply = new Message();
                        reply.setFrom("Server");
                        reply.setTo(this.phone);
                        if (exists) {
                            reply.setType("check_phone_response");
                            reply.setText("phone_taken");
                        } else {
                            reply.setType("check_phone_response");
                            reply.setText("phone_free");
                        }
                        out.println(reply.toXml());
                    }
                    else if (msg.getType().equals("check_username_request")) {
                        String usernameToCheck = msg.getText();
                        boolean exists = DatabaseManager.isUsernameExists(usernameToCheck);

                        Message reply = new Message();
                        reply.setFrom("Server");
                        reply.setTo(this.phone);
                        if (exists) {
                            reply.setType("check_username_response");
                            reply.setText("username_taken");
                        } else {
                            reply.setType("check_username_response");
                            reply.setText("username_free");
                        }
                        out.println(reply.toXml());
                    }
                    else if (msg.getType().equals("suggest_request")) {
                        out.println(new Message("Server", this.phone, String.join(";;", DatabaseManager.suggestUsers(msg.getText(), this.phone)), "suggest_response").toXml());
                    }
                    else if (msg.getType().equals("request_users_list")) {
                        updateUserChatList(this.phone);
                    }
                    else if (msg.getType().equals("update_profile")) {
                        String[] p = msg.getText().split(" \\| ");
                        if (p.length >= 5) {
                            DatabaseManager.updateProfile(this.phone, p[1], p[2], p[3], p[4]);
                            sendGlobalUserListUpdate();
                        }
                    }
                    else if (msg.getType().equals("edit_message")) {
                        DatabaseManager.editMessage(msg.getId(), msg.getText());
                        String xmlUpdate = msg.toXml();
                        sendToUser(msg.getTo(), xmlUpdate);
                        sendToUser(msg.getFrom(), xmlUpdate);
                    }
                    else if (msg.getType().equals("delete_message")) {
                        String deleteMode = msg.getText();

                        if ("global".equalsIgnoreCase(deleteMode)) {
                            DatabaseManager.deleteMessageGlobally(msg.getId());
                            String xmlUpdate = msg.toXml();
                            sendToUser(msg.getTo(), xmlUpdate);
                            sendToUser(msg.getFrom(), xmlUpdate);
                        } else {
                            DatabaseManager.deleteMessageLocally(msg.getId(), this.phone);
                            sendToUser(this.phone, msg.toXml());
                        }
                    }
                }
            } catch (IOException e) {
            } finally {
                if (this.phone != null) {
                    DatabaseManager.updateLastSeen(this.phone);
                    synchronized (clients) {
                        if (clients.get(this.phone) == out) {
                            clients.remove(this.phone);
                            Server.removeClientActivePartner(this.phone);
                        }
                    }
                    sendGlobalUserListUpdate();
                    Server.triggerUiRefresh();
                }
                try { socket.close(); } catch (IOException ignored) {}
            }
        }

        private void sendToUser(String target, String xml) {
            synchronized (clients) {
                if (clients.containsKey(target)) clients.get(target).println(xml);
            }
        }

        private void sendGlobalUserListUpdate() {
            synchronized (clients) {
                for (String activePhone : clients.keySet()) {
                    updateUserChatList(activePhone);
                }
            }
        }

        private void updateUserChatList(String p) {
            synchronized (clients) {
                if (clients.containsKey(p)) {
                    List<String> rawChats = DatabaseManager.getActiveChats(p);
                    List<String> formattedChats = new ArrayList<>();

                    for (String chatEntry : rawChats) {
                        String partnerPhone = chatEntry.split(" ")[0].trim();
                        String details = DatabaseManager.getPartnerDetails(partnerPhone);
                        String[] parts = details.split("\\|\\|");
                        String statusStr = Server.calculateUserStatus(partnerPhone);

                        formattedChats.add(partnerPhone + "||" + parts[0] + "||" + parts[1] + "||" + statusStr + "||" + parts[2]);
                    }

                    clients.get(p).println(new Message("Server", p, String.join(",", formattedChats), "users_list").toXml());
                }
            }
        }
    }

    private static final Map<String, String> activeChatsMap = new HashMap<>();

    public static synchronized void setClientActivePartner(String clientPhone, String partnerPhone) {
        activeChatsMap.put(clientPhone, partnerPhone);
    }

    public static synchronized String getClientActivePartner(String clientPhone) {
        return activeChatsMap.getOrDefault(clientPhone, "");
    }

    public static synchronized void removeClientActivePartner(String clientPhone) {
        activeChatsMap.remove(clientPhone);
    }

    private static String calculateUserStatus(String phone) {
        synchronized (clients) {
            if (clients.containsKey(phone)) {
                return "online";
            }
        }

        String lastSeenStr = DatabaseManager.getLastSeen(phone);
        if (lastSeenStr == null || lastSeenStr.isEmpty()) {
            return "long ago";
        }

        try {
            java.time.format.DateTimeFormatter formatter =
                    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            java.time.LocalDateTime lastSeen = java.time.LocalDateTime.parse(lastSeenStr, formatter);
            java.time.LocalDateTime now = java.time.LocalDateTime.now();

            long daysBetween = java.time.temporal.ChronoUnit.DAYS.between(lastSeen, now);
            return (daysBetween >= 7) ? "long ago" : "recently";
        } catch (Exception e) {
            return "long ago";
        }
    }

    public static void setController(org.example.server.controller.ServerController controller) {
        serverController = controller;
    }

    public static synchronized List<String> getFormattedSessions(String searchQuery) {
        Set<String> allSessions = new HashSet<>();

        try {
            List<String> dbSessions = DatabaseManager.getAllChatSessionsFromDb();
            allSessions.addAll(dbSessions);
        } catch (Exception e) {
            System.out.println("Failed to load sessions from the database: " + e.getMessage());
        }

        allSessions.addAll(sessionLogs.keySet());

        for (String pair : activeChatsMap.keySet()) {
            String partner = activeChatsMap.get(pair);
            if (partner != null && !partner.isEmpty()) {
                String sessionKey = pair.compareTo(partner) < 0
                        ? pair + " <---> " + partner
                        : partner + " <---> " + pair;
                allSessions.add(sessionKey);
            }
        }

        List<String> filteredSessions = new ArrayList<>();

        for (String session : allSessions) {
            if (searchQuery == null || searchQuery.trim().isEmpty() || session.contains(searchQuery.trim())) {
                filteredSessions.add(session);
            }
        }

        Collections.sort(filteredSessions);
        return filteredSessions;
    }

    public static synchronized void logMessageToSession(String from, String to, String text, String type) {
        String sessionKey = from.compareTo(to) < 0 ? from + " <---> " + to : to + " <---> " + from;
        sessionLogs.putIfAbsent(sessionKey, new ArrayList<>());

        String displayNameFrom = DatabaseManager.getDisplayNameByPhone(from);
        if (displayNameFrom == null || displayNameFrom.isEmpty()) displayNameFrom = from;

        String logTime = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"));

        String displayText = text;
        if ("file_transfer".equals(type)) {
            displayText = "[Файл / Зображення]";
        }

        sessionLogs.get(sessionKey).add("[" + logTime + "] " + displayNameFrom + ": " + displayText);
        triggerUiRefresh();
    }
    public static synchronized String getSessionMessagesLog(String sessionKey) {
        if (sessionKey == null || sessionKey.isEmpty()) {
            return "Select a conversation to inspect";
        }

        if (sessionLogs.containsKey(sessionKey)) {
            return String.join("\n", sessionLogs.get(sessionKey));
        }

        String[] phones = sessionKey.split(" <---> ");
        if (phones.length == 2) {
            String user1 = phones[0].trim();
            String user2 = phones[1].trim();

            try {
                List<org.example.shared.Message> dbHistory = DatabaseManager.getChatHistoryBetweenUsers(user1, user2);

                if (dbHistory != null && !dbHistory.isEmpty()) {
                    List<String> formattedHistory = new ArrayList<>();
                    for (org.example.shared.Message msg : dbHistory) {
                        String name = DatabaseManager.getDisplayNameByPhone(msg.getFrom());
                        if (name == null || name.isEmpty()) name = msg.getFrom();

                        String messageText = msg.getText();
                        if ("file_transfer".equals(msg.getType()) ||
                                (messageText != null && messageText.length() > 300 && !messageText.contains(" "))) {
                            messageText = "[Файл / Зображення]";
                        }

                        formattedHistory.add("[" + msg.getTime() + "] " + name + ": " + messageText);
                    }

                    sessionLogs.put(sessionKey, formattedHistory);
                    return String.join("\n", formattedHistory);
                }
            } catch (Exception e) {
                return "Error loading history from database: " + e.getMessage();
            }
        }
        return "No messages captured in this session yet.";
    }

    public static void triggerUiRefresh() {
        if (serverController != null) {
            javafx.application.Platform.runLater(() -> serverController.refreshSessionsList());
        }
    }
}

