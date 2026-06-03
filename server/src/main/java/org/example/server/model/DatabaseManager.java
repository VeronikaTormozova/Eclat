package org.example.server.model;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;


public class DatabaseManager {
    private static final String URL = "jdbc:sqlite:chat_history.db";

    public static void initDatabase() {
        try {
            Class.forName("org.sqlite.JDBC");
            try (Connection conn = DriverManager.getConnection(URL);
                 Statement stmt = conn.createStatement()) {

                String createUsersTable = "CREATE TABLE IF NOT EXISTS users (" +
                        "phone TEXT PRIMARY KEY, " +
                        "username TEXT UNIQUE, " +
                        "nickname TEXT, " +
                        "password TEXT, " +
                        "birth_date TEXT, " +
                        "bio TEXT, " +
                        "avatar_path TEXT, " +
                        "last_seen TEXT DEFAULT ''" +
                        ");";
                stmt.execute(createUsersTable);

                String createHistoryTable = "CREATE TABLE IF NOT EXISTS history (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        "sender TEXT, " +
                        "receiver TEXT, " +
                        "message TEXT, " +
                        "time DATETIME DEFAULT CURRENT_TIMESTAMP, " +
                        "status TEXT, " +
                        "deleted_by TEXT DEFAULT '', " +
                        "is_deleted_globally INTEGER DEFAULT 0, " +
                        "msg_type TEXT DEFAULT 'message'" +
                        ");";
                stmt.execute(createHistoryTable);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void updateLastSeen(String phone) {
        String sql = "UPDATE users SET last_seen = ? WHERE phone = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            java.time.LocalDateTime now = java.time.LocalDateTime.now();
            String currentDateTime = now.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));

            pstmt.setString(1, currentDateTime);
            pstmt.setString(2, phone);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static String getLastSeen(String phone) {
        String sql = "SELECT last_seen FROM users WHERE phone = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, phone);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    String ls = rs.getString("last_seen");
                    return (ls == null) ? "" : ls;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return "";
    }

    public static boolean isUsernameExists(String username) {
        String sql = "SELECT 1 FROM users WHERE username = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, username);
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            return false;
        }
    }

    public static boolean isPhoneExists(String phone) {
        String sql = "SELECT 1 FROM users WHERE phone = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, phone);
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            return false;
        }
    }

    public static String registerUser(String phone, String username, String displayName, String password, String birthDate, String avatarPath) {
        String sql = "INSERT INTO users(phone, username, nickname, password, birth_date, bio, avatar_path) VALUES(?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, phone);
            pstmt.setString(2, username);
            pstmt.setString(3, displayName);
            pstmt.setString(4, password);
            pstmt.setString(5, birthDate);
            pstmt.setString(6, "");
            pstmt.setString(7, avatarPath);
            pstmt.executeUpdate();
            return username + "||" + displayName + "||" + birthDate + "|| ||" + avatarPath;
        } catch (SQLException e) {
            return null;
        }
    }

    public static String loginUser(String phone, String password) {
        String sql = "SELECT username, nickname, password, birth_date, bio, avatar_path FROM users WHERE phone = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, phone);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next() && rs.getString("password").equals(password)) {
                    return rs.getString("username") + "||" + rs.getString("nickname") + "||" +
                            rs.getString("birth_date") + "||" + rs.getString("bio") + "||" + rs.getString("avatar_path");
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public static void updateProfile(String phone, String newNickname, String birthDate, String bio, String avatarPath) {
        String sql = "UPDATE users SET nickname = ?, birth_date = ?, bio = ?, avatar_path = ? WHERE phone = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, newNickname);
            pstmt.setString(2, birthDate);
            pstmt.setString(3, bio);
            pstmt.setString(4, avatarPath);
            pstmt.setString(5, phone);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static String searchUser(String query, String myPhone) {
        String sql = "SELECT phone, username, nickname, birth_date, bio, avatar_path FROM users " +
                "WHERE (username = ? OR phone = ?) AND phone != ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, query.startsWith("@") ? query : "@" + query);
            pstmt.setString(2, query);
            pstmt.setString(3, myPhone);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("phone") + "||" + rs.getString("username") + "||" + rs.getString("nickname") +
                            "||" + rs.getString("birth_date") + "||" + rs.getString("bio") + "||" + rs.getString("avatar_path");
                }
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return null;
    }

    public static List<String> suggestUsers(String query, String myPhone) {
        List<String> results = new ArrayList<>();
        String sql = "SELECT phone, username, nickname FROM users WHERE (username LIKE ? OR phone LIKE ?) AND phone != ? LIMIT 10";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            String q = "%" + query + "%";
            pstmt.setString(1, q);
            pstmt.setString(2, q);
            pstmt.setString(3, myPhone);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    results.add(rs.getString("phone") + "||" + rs.getString("username") + "||" + rs.getString("nickname"));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return results;
    }

    public static List<String> getActiveChats(String phone) {
        List<String> activeUsers = new ArrayList<>();
        String sql = "SELECT DISTINCT CASE WHEN sender = ? THEN receiver ELSE sender END as chat_partner " +
                "FROM history WHERE (sender = ? OR receiver = ?) AND receiver != 'all'";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, phone);
            pstmt.setString(2, phone);
            pstmt.setString(3, phone);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    String partnerPhone = rs.getString("chat_partner");
                    activeUsers.add(partnerPhone + " (" + getDisplayNameByPhone(partnerPhone) + ")");
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return activeUsers;
    }

    public static String getDisplayNameByPhone(String phone) {
        String sql = "SELECT nickname FROM users WHERE phone = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, phone);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) return rs.getString("nickname");
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return phone;
    }

    public static String getPartnerDetails(String partnerPhone) {
        String sql = "SELECT username, nickname, avatar_path FROM users WHERE phone = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, partnerPhone);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    String username = rs.getString("username").replace("@", "");
                    String nickname = rs.getString("nickname");
                    String avatarPath = rs.getString("avatar_path");
                    return username + "||" + nickname + "||" + avatarPath;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return "user||nick||default";
    }

    public static synchronized int saveMessage(String sender, String receiver, String message, String time, String status, String msgType) {
        String sql = "INSERT INTO history(sender, receiver, message, time, status, msg_type) VALUES(?, ?, ?, ?, ?, ?)";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setString(1, sender);
            pstmt.setString(2, receiver);
            pstmt.setString(3, message);
            pstmt.setString(4, time);
            pstmt.setString(5, status);
            pstmt.setString(6, msgType);
            pstmt.executeUpdate();
            try (ResultSet generatedKeys = pstmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getInt(1);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    public static List<org.example.shared.Message> getUserHistory(String phone) {
        List<org.example.shared.Message> history = new ArrayList<>();

        String sql = "SELECT id, sender, receiver, message, status, time, msg_type FROM history " +
                "WHERE (sender = ? OR receiver = ? OR receiver = 'all') " +
                "AND is_deleted_globally = 0 " +
                "AND (deleted_by IS NULL OR deleted_by NOT LIKE ?) ORDER BY id ASC";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, phone);
            pstmt.setString(2, phone);
            pstmt.setString(3, "%" + phone + "%");
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    org.example.shared.Message msg = new org.example.shared.Message();
                    msg.setId(rs.getInt("id"));
                    msg.setFrom(rs.getString("sender"));
                    msg.setTo(rs.getString("receiver"));
                    msg.setText(rs.getString("message"));
                    String databaseType = rs.getString("msg_type");
                    msg.setType(databaseType != null ? databaseType : "message");
                    msg.setPassword("");
                    msg.setTime(rs.getString("time"));
                    msg.setStatus(rs.getString("status") != null ? rs.getString("status") : "sent");
                    history.add(msg);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return history;
    }

    public static synchronized void editMessage(int msgId, String newText) {
        String sql = "UPDATE history SET message = ? WHERE id = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, newText);
            pstmt.setInt(2, msgId);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static synchronized void deleteMessageGlobally(int msgId) {
        String sql = "UPDATE history SET is_deleted_globally = 1 WHERE id = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, msgId);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static synchronized void deleteMessageLocally(int msgId, String userPhone) {
        String selectSql = "SELECT deleted_by FROM history WHERE id = ?";
        String currentDeletedBy = "";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(selectSql)) {
            pstmt.setInt(1, msgId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next() && rs.getString("deleted_by") != null) {
                    currentDeletedBy = rs.getString("deleted_by");
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        String updatedDeletedBy = currentDeletedBy.isEmpty() ? userPhone : currentDeletedBy + "," + userPhone;

        String updateSql = "UPDATE history SET deleted_by = ? WHERE id = ?";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(updateSql)) {
            pstmt.setString(1, updatedDeletedBy);
            pstmt.setInt(2, msgId);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static synchronized void markMessagesAsDelivered(String receiverPhone) {
        String sql = "UPDATE history SET status = 'delivered' WHERE receiver = ? AND status = 'delivered'";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, receiverPhone);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static boolean hasUndeliveredMessages(String senderPhone, String receiverPhone) {
        String sql = "SELECT 1 FROM history WHERE sender = ? AND receiver = ? AND status = 'sent' LIMIT 1";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, senderPhone);
            pstmt.setString(2, receiverPhone);
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            return false;
        }
    }

    public static synchronized void markMessagesAsRead(String readerPhone, String senderPhone) {
        String sql = "UPDATE history SET status = 'read' WHERE sender = ? AND receiver = ? AND status != 'read'";
        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, senderPhone);
            pstmt.setString(2, readerPhone);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static List<String> getAllChatSessionsFromDb() {
        List<String> sessions = new ArrayList<>();
        String query = "SELECT DISTINCT sender, receiver FROM history WHERE receiver != 'all'";

        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(query);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                String from = rs.getString("sender");
                String to = rs.getString("receiver");

                if (from == null || to == null) continue;

                String sessionKey = from.compareTo(to) < 0
                        ? from + " <---> " + to
                        : to + " <---> " + from;

                if (!sessions.contains(sessionKey)) {
                    sessions.add(sessionKey);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return sessions;
    }

    public static List<org.example.shared.Message> getChatHistoryBetweenUsers(String user1, String user2) {
        List<org.example.shared.Message> history = new ArrayList<>();
        String sql = "SELECT id, sender, receiver, message, status, time, msg_type FROM history " +
                "WHERE ((sender = ? AND receiver = ?) OR (sender = ? AND receiver = ?)) " +
                "AND is_deleted_globally = 0 ORDER BY id ASC";

        try (Connection conn = DriverManager.getConnection(URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, user1);
            pstmt.setString(2, user2);
            pstmt.setString(3, user2);
            pstmt.setString(4, user1);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    org.example.shared.Message msg = new org.example.shared.Message();
                    msg.setId(rs.getInt("id"));
                    msg.setFrom(rs.getString("sender"));
                    msg.setTo(rs.getString("receiver"));
                    msg.setText(rs.getString("message"));
                    msg.setTime(rs.getString("time"));
                    msg.setStatus(rs.getString("status"));
                    history.add(msg);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return history;
    }
}

