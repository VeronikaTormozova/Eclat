package org.example.client.model;

import javafx.application.Platform;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.layout.HBox;
import javafx.scene.image.Image;
import javafx.scene.paint.*;
import org.example.client.controller.ChatController;
import org.example.client.util.LanguageManager;
import org.example.shared.Message;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

public class ChatNetworkHandler {

    private final ChatController controller;

    public ChatNetworkHandler(ChatController controller) {
        this.controller = controller;
    }

    public void process(Message msg) {
        if (msg == null) return;

        switch (msg.getType()) {
            case "message":
            case "file_transfer":
                handleIncomingMessageOrFile(msg);
                break;

            case "users_list":
                handleUsersList(msg);
                break;

            case "suggest_response":
                handleSuggestResponse(msg);
                break;

            case "search_success":
                handleSearchSuccess(msg);
                break;

            case "status_update":
                handleStatusUpdate(msg);
                break;

            case "edit_message":
                handleEditMessage(msg);
                break;

            case "delete_message":
                handleDeleteMessage(msg);
                break;
        }
    }

    private void handleIncomingMessageOrFile(Message msg) {
        Platform.runLater(() -> {
            String chatKey = controller.getChatKey(msg);
            controller.getChatHistories().computeIfAbsent(chatKey, k -> new ArrayList<>()).add(msg);

            if (controller.getCurrentSelectedChat().equals(chatKey)) {
                HBox newBubble = controller.createMessageBubble(msg);
                controller.getChatMessageListView().getItems().add(newBubble);
            }
        });
    }

    private void handleUsersList(Message msg) {
        new Thread(() -> {
            if (msg.getText() == null || msg.getText().isEmpty()) return;

            final String[] currentlySelectedPhone = {null};

            Platform.runLater(() -> {
                HBox selectedCell = controller.getUsersListView().getSelectionModel().getSelectedItem();
                if (selectedCell != null && selectedCell.getUserData() != null) {
                    String oldRawData = (String) selectedCell.getUserData();
                    currentlySelectedPhone[0] = oldRawData.contains("||")
                            ? oldRawData.split("\\|\\|")[0].trim()
                            : oldRawData.split(" ")[0].trim();
                }
            });

            List<HBox> preparedCells = new ArrayList<>();
            String selectedTrimmedChat = null;

            for (String chat : msg.getText().split(",")) {
                String trimmedChat = chat.trim();
                if (trimmedChat.startsWith("all")) continue;

                HBox userCell = controller.createUserListCell(trimmedChat);
                preparedCells.add(userCell);

                String currentCellPhone = trimmedChat.contains("||")
                        ? trimmedChat.split("\\|\\|")[0].trim()
                        : trimmedChat.split(" ")[0].trim();

                if (currentlySelectedPhone[0] != null && currentlySelectedPhone[0].equals(currentCellPhone)) {
                    selectedTrimmedChat = trimmedChat;
                }
            }

            final String chatToUpdateTopBar = selectedTrimmedChat;
            Platform.runLater(() -> {
                controller.getUsersListView().getItems().clear();
                controller.getUsersListView().getItems().addAll(preparedCells);

                if (currentlySelectedPhone[0] != null) {
                    for (HBox cell : controller.getUsersListView().getItems()) {
                        String cellPhone = ((String) cell.getUserData()).contains("||")
                                ? ((String) cell.getUserData()).split("\\|\\|")[0].trim()
                                : ((String) cell.getUserData()).split(" ")[0].trim();

                        if (currentlySelectedPhone[0].equals(cellPhone)) {
                            controller.getUsersListView().getSelectionModel().select(cell);
                            if (chatToUpdateTopBar != null) {
                                controller.updateTopBarStatus(chatToUpdateTopBar);
                            }
                            break;
                        }
                    }
                }
                controller.getUsersListView().refresh();
            });
        }).start();
    }

    private void handleSuggestResponse(Message msg) {
        Platform.runLater(() -> {
            ResourceBundle bundle = LanguageManager.getBundle();
            controller.getSearchSuggestions().getItems().clear();

            controller.getSearchSuggestions().setStyle(
                    "-fx-background-color: #12011c; " +
                            "-fx-border-color: #230b36; " +
                            "-fx-border-width: 1px; " +
                            "-fx-padding: 0px; " +
                            "-fx-background-radius: 6px; " +
                            "-fx-border-radius: 6px; " +
                            "-fx-max-width: " + controller.getSearchField().getWidth() + "px; " +
                            "-fx-min-width: " + controller.getSearchField().getWidth() + "px;"
            );

            if (msg.getText() == null || msg.getText().isEmpty()) {
                controller.getSearchSuggestions().hide();
                return;
            }

            double menuWidth = controller.getSearchField().getWidth();

            for (String s : msg.getText().split(";;")) {
                String[] p = s.split("\\|\\|", -1);
                if (p.length < 3) continue;

                String phone = p[0].trim();
                String username = p[1].trim();
                String nickname = p[2].trim();
                String status = p.length > 3 ? p[3].trim() : bundle.getString("chat.status.offline");
                String avatarPath = p.length > 4 ? p[4].trim() : "default";

                HBox customCell = controller.createSearchSuggestionCell(phone, username, nickname);
                customCell.setMinWidth(menuWidth - 2);
                customCell.setPrefWidth(menuWidth - 2);
                customCell.setMaxWidth(menuWidth - 2);

                CustomMenuItem item = new CustomMenuItem(customCell, true);
                item.setStyle("-fx-padding: 0px; -fx-background-color: transparent;");

                item.setOnAction(e -> {
                    controller.getSearchField().clear();
                    String fullEntryData = phone + "||" + username + "||" + nickname + "||" + status + "||" + avatarPath;

                    boolean exists = false;
                    for (HBox listItem : controller.getUsersListView().getItems()) {
                        String cellRawData = (String) listItem.getUserData();
                        if (cellRawData != null && cellRawData.startsWith(phone)) {
                            exists = true;
                            controller.getUsersListView().getSelectionModel().select(listItem);
                            break;
                        }
                    }

                    if (!exists) {
                        HBox newChatCell = controller.createUserListCell(fullEntryData);
                        controller.getUsersListView().getItems().add(newChatCell);
                        controller.getUsersListView().getSelectionModel().select(newChatCell);
                    }

                    controller.setCurrentSelectedChat(phone);
                    if (controller.getNetworkManager() != null) {
                        Message changeChatMsg = new Message(controller.getUserPhone(), "Server", phone, "active_chat_change");
                        controller.getNetworkManager().sendMessage(changeChatMsg);
                    }

                    controller.updateChatWindowDisplay();
                });

                controller.getSearchSuggestions().getItems().add(item);
            }

            if (controller.getSearchSuggestions().getItems().isEmpty()) {
                controller.getSearchSuggestions().hide();
                return;
            }

            controller.getSearchSuggestions().show(controller.getSearchField(), javafx.geometry.Side.BOTTOM, 0, 0);
        });
    }

    private void handleSearchSuccess(Message msg) {
        Platform.runLater(() -> {
            ResourceBundle bundle = LanguageManager.getBundle();
            String rawData = msg.getText();
            if (rawData != null && rawData.contains("||")) {
                String[] parts = rawData.split("\\|\\|");
                String foundPhone = parts[0].trim();

                if (foundPhone.equals(controller.getCurrentSelectedChat())) {
                    String username = parts.length > 1 ? parts[1].trim() : "";
                    String nickname = parts.length > 2 ? parts[2].trim() : bundle.getString("chat.profile.defaultUser");
                    String birth = parts.length > 3 ? parts[3].trim() : "not specified";
                    String bio = parts.length > 4 ? parts[4].trim() : "";
                    String avatarPath = parts.length > 5 ? parts[5].trim() : "default";

                    controller.getPartnerNicknameLabel().setText(nickname);
                    controller.getPartnerUsernameLabel().setText(username.startsWith("@") ? username : "@" + username);
                    controller.getPartnerPhoneLabel().setText(foundPhone);

                    if (birth.isEmpty() || birth.equalsIgnoreCase("null") || birth.equalsIgnoreCase("not specified") || birth.equalsIgnoreCase("не вказано")) {
                        controller.getPartnerBirthLabel().setText(bundle.getString("signup.date.notSpecified"));
                    } else {
                        controller.getPartnerBirthLabel().setText(birth);
                    }

                    if (bio.isEmpty() || bio.equalsIgnoreCase("null")) {
                        controller.getPartnerBioLabel().setText(bundle.getString("chat.profile.noBio"));
                    } else {
                        controller.getPartnerBioLabel().setText(bio);
                    }

                    LinearGradient neonGradient = new LinearGradient(
                            0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                            new Stop(0, Color.web("#b18fc4")),
                            new Stop(1, Color.web("#09010f"))
                    );

                    if (controller.getPartnerAvatarRect() != null) {
                        try {
                            if (avatarPath != null && !avatarPath.isEmpty() &&
                                    !avatarPath.equalsIgnoreCase("default") &&
                                    !avatarPath.equalsIgnoreCase("none") &&
                                    !avatarPath.equalsIgnoreCase("null")) {

                                File file = new File(avatarPath);
                                if (file.exists()) {
                                    controller.getPartnerAvatarRect().setFill(new ImagePattern(new Image(file.toURI().toString())));
                                } else {
                                    controller.getPartnerAvatarRect().setFill(neonGradient);
                                }
                            } else {
                                controller.getPartnerAvatarRect().setFill(neonGradient);
                            }
                        } catch (Exception e) {
                            controller.getPartnerAvatarRect().setFill(neonGradient);
                        }
                    }

                    controller.getPartnerProfilePanel().setVisible(true);
                    controller.getPartnerProfilePanel().setManaged(true);

                    controller.updateTopBarStatus(rawData);
                }
            }
        });
    }

    private void handleStatusUpdate(Message msg) {
        String partner = msg.getFrom();
        String newStatus = msg.getStatus();

        Platform.runLater(() -> {
            List<Message> history = controller.getChatHistories().get(partner);
            if (history != null) {
                for (Message m : history) {
                    if (m.getFrom().equals(controller.getUserPhone())) {
                        if ("read".equalsIgnoreCase(newStatus)) {
                            m.setStatus("read");
                        } else if ("delivered".equalsIgnoreCase(newStatus)) {
                            if ("sent".equalsIgnoreCase(m.getStatus())) {
                                m.setStatus("delivered");
                            }
                        }
                    }
                }
            }
            if (controller.getCurrentSelectedChat() != null && controller.getCurrentSelectedChat().equals(partner)) {
                controller.updateChatWindowDisplay();
            }
        });
    }

    private void handleEditMessage(Message msg) {
        Platform.runLater(() -> {
            String chatKey = controller.getChatKey(msg);
            List<Message> history = controller.getChatHistories().get(chatKey);
            if (history != null) {
                for (Message m : history) {
                    if (m.getId() == msg.getId()) {
                        m.setText(msg.getText());
                        break;
                    }
                }
            }
            if (controller.getCurrentSelectedChat().equals(chatKey)) {
                controller.updateChatWindowDisplay();
            }
        });
    }

    private void handleDeleteMessage(Message msg) {
        Platform.runLater(() -> {
            String chatKey = controller.getChatKey(msg);
            List<Message> history = controller.getChatHistories().get(chatKey);
            if (history != null) {
                history.removeIf(m -> m.getId() == msg.getId());
            }
            if (controller.getCurrentSelectedChat().equals(chatKey)) {
                controller.updateChatWindowDisplay();
            }
        });
    }
}