package org.example.client.controller;

import javafx.event.ActionEvent;
import javafx.scene.control.Button;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.paint.ImagePattern;
import javafx.scene.image.Image;
import javafx.scene.shape.Rectangle;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import org.example.client.model.ChatNetworkHandler;
import org.example.client.model.NetworkListener;
import org.example.client.util.CommonFunctions;
import org.example.client.util.LanguageManager;
import org.example.client.model.NetworkManager;
import org.example.client.util.ImageEditorHelper;
import org.example.shared.Message;
import javafx.geometry.Insets;
import java.awt.*;
import java.io.*;
import java.net.Socket;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.List;
import javafx.scene.Scene;
import javafx.stage.StageStyle;

public class ChatController implements NetworkListener {
    @FXML private TextField searchField;
    @FXML private ListView<HBox> chatMessageListView;
    @FXML private Label currentChatNameLabel;
    @FXML private Label currentChatStatusLabel;
    @FXML private TextField messageField;
    @FXML private ListView<HBox> usersListView;
    @FXML private TextField profileNameField;
    @FXML private TextArea profileBioField;
    @FXML private DatePicker profileBirthDatePicker;
    @FXML private Circle myAvatarCircle;
    @FXML private Label myDisplayNameLabel;
    @FXML private Label myUsernameLabel;
    @FXML private VBox profileEditPanel;
    @FXML private Rectangle myMenuAvatarRect;
    @FXML private HBox titleBar;
    @FXML private Button maximizeBtn;
    @FXML private HBox profileTitleBar;
    @FXML private HBox chatHeader;
    @FXML private VBox partnerProfilePanel;
    @FXML private Rectangle partnerAvatarRect;
    @FXML private Label partnerNicknameLabel;
    @FXML private Label partnerUsernameLabel;
    @FXML private Label partnerPhoneLabel;
    @FXML private Label partnerBirthLabel;
    @FXML private Label partnerBioLabel;
    @FXML private HBox partnerProfileTitleBar;

    private String userPhone;
    private String username;
    private String nickname;
    private String currentAvatarPath = "default";
    private NetworkManager networkManager;
    private Map<String, List<Message>> chatHistories = new HashMap<>();
    private String currentSelectedChat = "";
    private ContextMenu searchSuggestions = new ContextMenu();
    private String tempAvatarPath = null;
    private String bio;
    private String birthDateStr;


    @FXML
    public void initialize() {
        this.networkManager = NetworkManager.getInstance();
        ResourceBundle bundle = LanguageManager.getBundle();

        searchField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal.length() >= 1) {
                Message suggestMsg = new Message(userPhone, "Server", newVal, "suggest_request");
                if (networkManager != null) {
                    networkManager.sendMessage(suggestMsg);
                }
            } else {
                if (searchSuggestions != null) {
                    searchSuggestions.hide();
                }
            }
        });

        usersListView.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                String oldSelected = currentSelectedChat;
                String rawData = (String) ((HBox) newValue).getUserData();
                currentSelectedChat = rawData.contains("||") ? rawData.split("\\|\\|")[0].trim() : rawData.split(" ")[0].trim();

                updateTopBarStatus(rawData);

                if (!currentSelectedChat.equals(oldSelected) && networkManager != null) {
                    Message changeChatMsg = new Message(userPhone, "Server", currentSelectedChat, "active_chat_change");
                    networkManager.sendMessage(changeChatMsg);
                }
                updateChatWindowDisplay();
            }
        });

        profileBioField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && newVal.length() > 96) {
                profileBioField.setText(newVal.substring(0, 96));
            }
        });

        String scrollbarStyle =
                ".list-view .scroll-bar:vertical { -fx-background-color: transparent; -fx-width: 7px; }" +
                        ".list-view .scroll-bar:vertical .track { -fx-background-color: transparent; }" +
                        ".list-view .scroll-bar:vertical .thumb { -fx-background-color: #230b36; -fx-background-radius: 10px; -fx-border-color: #b18fc4; -fx-border-width: 0.5px; }" +
                        ".list-view .scroll-bar .increment-button, .list-view .scroll-bar .decrement-button { -fx-background-color: transparent; -fx-padding: 0; }";

        CommonFunctions.configureSmoothListView(chatMessageListView, scrollbarStyle);
        CommonFunctions.configureSmoothListView(usersListView, scrollbarStyle);
        CommonFunctions.setupDatePicker(profileBirthDatePicker, true);

        if (chatHeader != null) {
            chatHeader.setStyle(chatHeader.getStyle() + "; -fx-cursor: hand;");
            chatHeader.setOnMouseClicked(event -> {
                if (currentSelectedChat != null && !currentSelectedChat.isEmpty()) {
                    Message searchReq = new Message(userPhone, "Server", currentSelectedChat, "search_request");
                    if (networkManager != null) networkManager.sendMessage(searchReq);
                }
            });
        }

        Platform.runLater(() -> {
            if (searchField != null) {
                searchSuggestions.minWidthProperty().bind(searchField.widthProperty());
                searchSuggestions.prefWidthProperty().bind(searchField.widthProperty());
                searchSuggestions.maxWidthProperty().bind(searchField.widthProperty());
                searchSuggestions.setStyle("-fx-background-color: #12011c; -fx-border-color: #310b4f; -fx-border-width: 1.5; -fx-border-radius: 6; -fx-background-radius: 6; -fx-padding: 0;");
            }
        });
    }

    public boolean initData(Socket socket, BufferedReader in, PrintWriter out, String initialDbData, String phone) {
        this.userPhone = phone;
        ResourceBundle bundle = LanguageManager.getBundle();

        System.out.println("=== ДАНІ ПРОФІЛЮ ВІД СЕРВЕРА ===");
        System.out.println("Повний рядок: " + initialDbData);

        try {
            String[] dbFields = initialDbData.split("\\|\\|", -1);
            if (dbFields.length < 5) {
                System.err.println(bundle.getString("chat.error.invalidUserData"));
                return false;
            }

            this.username = dbFields[0];
            this.nickname = dbFields[1];
            String birthDate = dbFields[2];
            this.bio = dbFields[3];
            this.currentAvatarPath = dbFields[4];
            this.birthDateStr = birthDate;

            Platform.runLater(() -> {
                if (myDisplayNameLabel != null) myDisplayNameLabel.setText(this.nickname);
                if (myUsernameLabel != null) myUsernameLabel.setText(this.username);
                if (profileNameField != null) profileNameField.setText(this.nickname);
                if (profileBioField != null) profileBioField.setText(this.bio);

                try {
                    if (birthDate.equalsIgnoreCase("not specified") ||birthDate.equalsIgnoreCase("не вказано") || birthDate.isEmpty()) {
                        if (profileBirthDatePicker != null) {
                            profileBirthDatePicker.setValue(null);
                            profileBirthDatePicker.setPromptText(bundle.getString("signup.date.notSpecified"));}
                    } else {
                        if (profileBirthDatePicker != null) {
                            profileBirthDatePicker.setValue(LocalDate.parse(birthDate));
                        }
                    }
                } catch (DateTimeParseException e) {
                    System.err.println(bundle.getString("chat.error.parseBirthDate") + birthDate);
                }
                setupAvatarCircle(currentAvatarPath);
            });

            this.networkManager.setCurrentListener(this);

            Platform.runLater(() -> {
                if (titleBar != null && titleBar.getScene() != null) {
                    CommonFunctions.setupDatePicker(profileBirthDatePicker, true);
                    CommonFunctions.makeDraggable(titleBar);
                    CommonFunctions.makeDraggable(profileTitleBar);
                    CommonFunctions.makeDraggable(partnerProfileTitleBar);

                    for (javafx.scene.Node node : profileTitleBar.getChildren()) {
                        if (node instanceof Button && "✕".equals(((Button) node).getText())) {
                            ((Button) node).setOnAction(ae -> handleCancelProfileEdit());
                            break;
                        }
                    }

                    Stage currentStage = (Stage) titleBar.getScene().getWindow();
                    if (currentStage != null) {
                        currentStage.setResizable(false);
                        currentStage.setMinWidth(850);
                        currentStage.setMinHeight(650);
                        currentStage.setMaxWidth(850);
                        currentStage.setMaxHeight(650);
                    }
                }
                if (this.networkManager != null) {
                    Message requestListMsg = new Message(userPhone, "Server", "give_me_list", "request_users_list");
                    networkManager.sendMessage(requestListMsg);
                }
            });
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }




    private final ChatNetworkHandler networkHandler = new ChatNetworkHandler(this);

    @Override
    public void onMessageReceived(Message msg) {
        networkHandler.process(msg);
    }




    @FXML
    private void handleSendMessage() {
        String text = messageField.getText().trim();

        if (text.isEmpty() || currentSelectedChat.isEmpty()) return;

        Message msg = new Message(userPhone, currentSelectedChat, text, "message");
        messageField.clear();

        if (networkManager != null) {
            networkManager.sendMessage(msg);
        }
    }

    @FXML
    private void handleAttachFile() {
        if (currentSelectedChat == null || currentSelectedChat.isEmpty()) return;

        ResourceBundle bundle = LanguageManager.getBundle();
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle(bundle.getString("chat.file.chooseTitle"));
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(bundle.getString("chat.file.allFiles"), "*.*"));

        Stage stage = (Stage) titleBar.getScene().getWindow();
        File selectedFile = fileChooser.showOpenDialog(stage);
        if (selectedFile == null) return;

        String fileName = selectedFile.getName().toLowerCase();
        if (fileName.endsWith(".mp4") || fileName.endsWith(".avi") || fileName.endsWith(".mov") ||
                fileName.endsWith(".mkv") || fileName.endsWith(".3gp") || fileName.endsWith(".flv")) {
            CommonFunctions.showCustomErrorAlert(bundle.getString("chat.error.videoForbidden"));
            return;
        }

        if (selectedFile.length() > 5 * 1024 * 1024) {
            CommonFunctions.showCustomErrorAlert(bundle.getString("chat.error.sizeLimit"));
            return;
        }

        new Thread(() -> {
            try {
                String mimeType = Files.probeContentType(selectedFile.toPath());
                if (mimeType == null) mimeType = "application/octet-stream";

                if (mimeType.startsWith("video/")) {
                    Platform.runLater(() -> CommonFunctions.showCustomErrorAlert(bundle.getString("chat.error.videoForbidden")));
                    return;
                }

                byte[] fileContent = ImageEditorHelper.fileToBytes(selectedFile);

                if (fileContent == null || fileContent.length == 0) return;

                String base64String = Base64.getEncoder().encodeToString(fileContent);
                String payload = "[FILE_META:" + selectedFile.getName() + "||" + mimeType + "]" + base64String;

                Message fileMsg = new Message(userPhone, currentSelectedChat, payload, "file_transfer");
                if (networkManager != null) {
                    networkManager.sendMessage(fileMsg);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    @FXML
    private void handleClosePartnerProfile() {
        partnerProfilePanel.setVisible(false);
        partnerProfilePanel.setManaged(false);

        if (currentSelectedChat != null) {
            updateChatWindowDisplay();
        }

        new Thread(() -> {
            if (networkManager != null) {
                Message requestListMsg = new Message(userPhone, "Server", "give_me_list", "request_users_list");
                networkManager.sendMessage(requestListMsg);
            }
        }).start();
    }

    private void saveFileToDisk(String defaultName, String base64Data) {
        ResourceBundle bundle = LanguageManager.getBundle();
        javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
        fileChooser.setTitle(bundle.getString("chat.file.saveTitle"));
        fileChooser.setInitialFileName(defaultName);

        Stage stage = (Stage) titleBar.getScene().getWindow();
        File savePath = fileChooser.showSaveDialog(stage);

        if (savePath != null) {
            try {
                byte[] decodedBytes = Base64.getDecoder().decode(base64Data);
                Files.write(savePath.toPath(), decodedBytes);
                new Alert(Alert.AlertType.INFORMATION, bundle.getString("chat.file.saveSuccess")).showAndWait();
            } catch (Exception e) {
                new Alert(Alert.AlertType.ERROR, bundle.getString("chat.file.saveError") + e.getMessage()).showAndWait();
            }
        }
    }




    public HBox createMessageBubble(Message msg) {
        ResourceBundle bundle = LanguageManager.getBundle();
        boolean isMyMessage = msg.getFrom().equals(userPhone);
        Node contentNode;

        String base64Data = msg.getText();
        String fileName = "file";
        String mimeType = "application/octet-stream";

        if ("file_transfer".equalsIgnoreCase(msg.getType())) {
            String rawText = msg.getText();
            if (rawText != null && rawText.startsWith("[FILE_META:")) {
                int endMetaIndex = rawText.indexOf("]");
                if (endMetaIndex > 0) {
                    String meta = rawText.substring(11, endMetaIndex);
                    base64Data = rawText.substring(endMetaIndex + 1);
                    if (meta.contains("||")) {
                        fileName = meta.split("\\|\\|")[0];
                        mimeType = meta.split("\\|\\|")[1];
                    }
                }
            }

            final String finalFileName = fileName;
            final String finalBase64Data = base64Data;

            if (mimeType.startsWith("image/")) {
                try {
                    byte[] imageBytes = Base64.getDecoder().decode(finalBase64Data);
                    Image img = new Image(new ByteArrayInputStream(imageBytes));
                    ImageView imageView = new ImageView(img);
                    imageView.setFitWidth(250);
                    imageView.setPreserveRatio(true);
                    imageView.setSmooth(true);
                    imageView.setCursor(Cursor.HAND);
                    imageView.setOnMouseClicked(e -> {
                        if (e.getButton() == javafx.scene.input.MouseButton.PRIMARY) openFullImagePreview(img);
                    });
                    contentNode = imageView;
                } catch (Exception ex) {
                    contentNode = new Label(bundle.getString("chat.bubble.imageError"));
                }
            } else {
                Button downloadBtn = new Button("📁 " + fileName);
                downloadBtn.setWrapText(true);
                downloadBtn.setMaxWidth(250);
                downloadBtn.setStyle("-fx-background-color: #2b113c; -fx-text-fill: #ffffff; -fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 10; -fx-font-family: 'Courier New'; -fx-font-size: 12px; -fx-alignment: center-left;");
                contentNode = downloadBtn;
            }
        } else {
            Label textLabel = new Label(msg.getText());
            textLabel.setWrapText(true);
            textLabel.setMaxWidth(400);
            textLabel.styleProperty().bind(Bindings.concat(
                    "-fx-font-family: 'Courier New'; -fx-font-size: 14px; -fx-padding: 8 12 8 12; -fx-background-radius: 12; ",
                    isMyMessage
                            ? "-fx-background-color: #b18fc4; -fx-text-fill: #12011c;"
                            : "-fx-background-color: #12011c; -fx-text-fill: #f7e6f7; -fx-border-color: #310b4f; -fx-border-radius: 12; -fx-border-width: 1;"
            ));
            contentNode = textLabel;
        }

        final Node finalContentNode = contentNode;
        final String finalDataToCopy = base64Data;
        final String targetFileName = fileName;

        ContextMenu contextMenu = new ContextMenu();
        contextMenu.setStyle("-fx-background-color: #12011c; -fx-border-color: #230b36; -fx-border-width: 1px; -fx-border-radius: 6px; -fx-background-radius: 6px; -fx-padding: 5px;");

        if ("file_transfer".equalsIgnoreCase(msg.getType())) {
            MenuItem downloadItem = new MenuItem(bundle.getString("chat.menu.download"));
            downloadItem.setStyle("-fx-text-fill: #b18fc4; -fx-font-family: 'Courier New'; -fx-font-weight: bold; -fx-font-size: 13px;");
            downloadItem.setOnAction(e -> saveFileToDisk(targetFileName, finalDataToCopy));
            contextMenu.getItems().add(downloadItem);
        }

        if (!"file_transfer".equalsIgnoreCase(msg.getType())) {
            MenuItem copyItem = new MenuItem(bundle.getString("chat.menu.copy"));
            copyItem.setStyle("-fx-text-fill: #f7e6f7; -fx-font-family: 'Courier New'; -fx-font-size: 13px;");
            copyItem.setOnAction(e -> {
                Clipboard clipboard = Clipboard.getSystemClipboard();
                ClipboardContent content = new ClipboardContent();
                content.putString(finalDataToCopy);
                clipboard.setContent(content);
            });
            contextMenu.getItems().add(copyItem);
        }

        if (isMyMessage && !"file_transfer".equalsIgnoreCase(msg.getType())) {
            MenuItem editItem = new MenuItem(bundle.getString("chat.menu.edit"));
            editItem.setStyle("-fx-text-fill: #f7e6f7; -fx-font-family: 'Courier New'; -fx-font-size: 13px;");
            editItem.setOnAction(e -> {
                TextInputDialog dialog = new TextInputDialog(msg.getText());
                dialog.setTitle(bundle.getString("chat.edit.title"));
                dialog.setHeaderText(bundle.getString("chat.edit.header"));
                Stage dialogStage = (Stage) dialog.getDialogPane().getScene().getWindow();
                dialogStage.initStyle(StageStyle.UNDECORATED);
                DialogPane dialogPane = dialog.getDialogPane();
                dialogPane.setGraphic(null);
                dialogPane.setStyle("-fx-background-color: #09010f; -fx-border-color: #b18fc4; -fx-border-width: 2px; -fx-border-radius: 8px; -fx-background-radius: 8px; -fx-padding: 15px;");
                dialogPane.lookup(".header-panel").setStyle("-fx-background-color: transparent; -fx-padding: 0 0 10 0;");
                if (dialogPane.lookup(".header-panel .label") != null) {
                    dialogPane.lookup(".header-panel .label").setStyle("-fx-text-fill: #b18fc4; -fx-font-family: 'Courier New'; -fx-font-size: 16px; -fx-font-weight: bold;");
                }

                dialog.getEditor().setStyle("-fx-background-color: #1a0826; -fx-text-fill: #f7e6f7; -fx-border-color: #230b36; -fx-border-radius: 6px; -fx-background-radius: 6px; -fx-font-family: 'Courier New'; -fx-font-size: 14px; -fx-padding: 8px;");
                ((Button) dialogPane.lookupButton(ButtonType.OK)).setText(bundle.getString("chat.edit.save"));
                ((Button) dialogPane.lookupButton(ButtonType.OK)).setStyle("-fx-background-color: #b18fc4; -fx-text-fill: #12011c; -fx-background-radius: 6px; -fx-cursor: hand; -fx-font-family: 'Courier New'; -fx-font-weight: bold; -fx-padding: 6 14 6 14;");
                ((Button) dialogPane.lookupButton(ButtonType.CANCEL)).setText(bundle.getString("chat.edit.cancel"));
                ((Button) dialogPane.lookupButton(ButtonType.CANCEL)).setStyle("-fx-background-color: transparent; -fx-text-fill: #685075; -fx-cursor: hand; -fx-font-family: 'Courier New'; -fx-padding: 6 14 6 14;");

                final double[] xOffset = new double[1];
                final double[] yOffset = new double[1];
                dialogPane.setOnMousePressed(ev -> {
                    xOffset[0] = ev.getSceneX();
                    yOffset[0] = ev.getSceneY();
                });
                dialogPane.setOnMouseDragged(ev -> {
                    dialogStage.setX(ev.getScreenX() - xOffset[0]);
                    dialogStage.setY(ev.getScreenY() - yOffset[0]);
                });

                dialog.showAndWait().ifPresent(newText -> {
                    if (!newText.trim().isEmpty() && !newText.equals(msg.getText())) {
                        Message editRequest = new Message(userPhone, currentSelectedChat, newText.trim(), "edit_message");
                        editRequest.setId(msg.getId());
                        networkManager.sendMessage(editRequest);
                    }
                });
            });
            contextMenu.getItems().add(editItem);
        }

        if (isMyMessage) {
            Menu deleteMenu = new Menu(bundle.getString("chat.menu.delete"));
            deleteMenu.setStyle("-fx-text-fill: #f7e6f7; -fx-font-family: 'Courier New'; -fx-font-size: 13px;");

            MenuItem deleteForMe = new MenuItem(bundle.getString("chat.menu.deleteForMe"));
            deleteForMe.setStyle("-fx-text-fill: #f7e6f7; -fx-font-family: 'Courier New'; -fx-font-size: 13px;");
            deleteForMe.setOnAction(e -> {
                Message deleteReq = new Message(userPhone, currentSelectedChat, "local", "delete_message");
                deleteReq.setId(msg.getId());
                networkManager.sendMessage(deleteReq);
            });

            MenuItem deleteForAll = new MenuItem(bundle.getString("chat.menu.deleteForAll"));
            deleteForAll.setStyle("-fx-text-fill: #f7e6f7; -fx-font-family: 'Courier New'; -fx-font-size: 13px;");
            deleteForAll.setOnAction(e -> {
                Message deleteReq = new Message(userPhone, currentSelectedChat, "global", "delete_message");
                deleteReq.setId(msg.getId());
                networkManager.sendMessage(deleteReq);
            });

            deleteMenu.getItems().addAll(deleteForMe, deleteForAll);
            contextMenu.getItems().add(deleteMenu);
        }

        if ("file_transfer".equalsIgnoreCase(msg.getType()) && !mimeType.startsWith("image/")) {
            contentNode.setOnMouseClicked(e -> contextMenu.show(finalContentNode, e.getScreenX(), e.getScreenY()));
        } else {
            if (contentNode instanceof Control) {
                ((Control) contentNode).setContextMenu(contextMenu);
            } else {
                contentNode.setOnContextMenuRequested(e -> contextMenu.show(finalContentNode, e.getScreenX(), e.getScreenY()));
            }
        }

        String timeText = (msg.getTime() != null && msg.getTime().contains(" ")) ? msg.getTime().split(" ")[1] : (msg.getTime() != null ? msg.getTime() : "00:00");
        Label timeLabel = new Label(timeText);
        timeLabel.setStyle("-fx-font-family: 'Courier New'; -fx-font-size: 10px; -fx-text-fill: #888888; -fx-padding: 2 5 0 5;");

        HBox statusAndTimeBox = new HBox(5);
        statusAndTimeBox.setAlignment(Pos.CENTER_RIGHT);
        statusAndTimeBox.getChildren().add(timeLabel);

        if (isMyMessage) {
            Label statusLabel = new Label();
            if ("read".equalsIgnoreCase(msg.getStatus())) {
                statusLabel.setText("✓✓");
                statusLabel.setStyle("-fx-font-family: 'System'; -fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #34B7F1;");
            } else if ("delivered".equalsIgnoreCase(msg.getStatus())) {
                statusLabel.setText("✓✓");
                statusLabel.setStyle("-fx-font-family: 'System'; -fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #888888;");
            } else {
                statusLabel.setText("✓");
                statusLabel.setStyle("-fx-font-family: 'System'; -fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #888888;");
            }
            HBox.setMargin(statusLabel, new Insets(0, 0, 0, 4));
            statusAndTimeBox.getChildren().add(statusLabel);
        }

        VBox bubbleBox = new VBox(2);
        bubbleBox.setPadding(new Insets(0, 0, 2, 0));
        bubbleBox.getChildren().addAll(contentNode, statusAndTimeBox);

        if (isMyMessage) {
            bubbleBox.setAlignment(Pos.BOTTOM_RIGHT);
        } else {
            bubbleBox.setAlignment(Pos.BOTTOM_LEFT);
        }

        HBox rowContainer = new HBox();
        rowContainer.setStyle("-fx-background-color: transparent;");
        rowContainer.getChildren().add(bubbleBox);
        if (isMyMessage) {
            rowContainer.setAlignment(Pos.CENTER_RIGHT);
            HBox.setMargin(bubbleBox, new Insets(2, 0, 2, 50));
        } else {
            rowContainer.setAlignment(Pos.CENTER_LEFT);
            HBox.setMargin(bubbleBox, new Insets(2, 50, 2, 0));
        }

        return rowContainer;
    }

    private void openFullImagePreview(Image image) {
        Stage previewStage = new Stage();
        previewStage.initStyle(StageStyle.TRANSPARENT);
        previewStage.initModality(Modality.APPLICATION_MODAL);

        ImageView imageView = new ImageView(image);
        imageView.setPreserveRatio(true);
        imageView.setSmooth(true);

        double maxDisplayWidth = javafx.stage.Screen.getPrimary().getVisualBounds().getWidth() * 0.75;
        double maxDisplayHeight = javafx.stage.Screen.getPrimary().getVisualBounds().getHeight() * 0.75;
        if (image.getWidth() > maxDisplayWidth || image.getHeight() > maxDisplayHeight) {
            imageView.setFitWidth(maxDisplayWidth);
            imageView.setFitHeight(maxDisplayHeight);
        }

        StackPane rootPane = new StackPane(imageView);
        rootPane.setPadding(new Insets(20));
        rootPane.setStyle("-fx-background-color: rgba(9, 1, 15, 0.95); -fx-border-color: #b18fc4; -fx-border-width: 2px; -fx-border-radius: 10px; -fx-background-radius: 10px;");
        rootPane.setCursor(Cursor.HAND);
        rootPane.setOnMouseClicked(e -> {
            if (e.getButton() == javafx.scene.input.MouseButton.PRIMARY) previewStage.close();
        });

        Scene scene = new Scene(rootPane);
        scene.setFill(javafx.scene.paint.Color.TRANSPARENT);
        previewStage.setScene(scene);
        previewStage.centerOnScreen();
        previewStage.show();
    }

    private HBox createDateSeparator(String dateStr) {
        ResourceBundle bundle = LanguageManager.getBundle();
        String formattedDate = dateStr;

        try {
            LocalDate msgDate = LocalDate.parse(dateStr, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            LocalDate today = LocalDate.now();
            LocalDate yesterday = today.minusDays(1);
            if (msgDate.equals(today)) {
                formattedDate = bundle.getString("chat.date.today");
            } else if (msgDate.equals(yesterday)) {
                formattedDate = bundle.getString("chat.date.yesterday");
            } else {
                formattedDate = msgDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy", new Locale("uk")));
            }
        } catch (Exception e) {}

        Label dateLabel = new Label(formattedDate);
        dateLabel.setStyle("-fx-font-family: 'Courier New'; -fx-font-size: 12px; -fx-text-fill: #b18fc4; -fx-background-color: #12011c; -fx-padding: 4 12 4 12; -fx-background-radius: 10; -fx-border-color: #310b4f; -fx-border-radius: 10; -fx-border-width: 1;");

        HBox separatorContainer = new HBox(dateLabel);
        separatorContainer.setAlignment(Pos.CENTER);
        separatorContainer.setPadding(new Insets(10, 0, 10, 0));
        return separatorContainer;
    }

    public HBox createUserListCell(String rawUserData) {
        ResourceBundle bundle = LanguageManager.getBundle();
        String phone, username, nickname, status, avatarPath;

        if (rawUserData.contains("||")) {
            String[] parts = rawUserData.split("\\|\\|", -1);
            phone = parts[0].trim();
            username = parts.length > 1 ? parts[1].trim() : "user";
            nickname = parts.length > 2 ? parts[2].trim() : bundle.getString("chat.profile.defaultUser");
            status = parts.length > 3 ? parts[3].trim() : bundle.getString("chat.status.offline");
            avatarPath = parts.length > 4 ? parts[4].trim() : "default";
        } else {
            phone = rawUserData.split(" ")[0].trim();
            username = "user";
            nickname = rawUserData.contains("(") ? rawUserData.substring(rawUserData.indexOf("(") + 1, rawUserData.indexOf(")")) : bundle.getString("chat.profile.defaultUser");
            status = rawUserData.contains("online") ? bundle.getString("chat.status.online") : bundle.getString("chat.status.offline");
            avatarPath = "default";
        }

        HBox cell = new HBox(12);
        cell.setAlignment(Pos.CENTER_LEFT);
        cell.setPadding(new Insets(8, 12, 8, 12));
        cell.setStyle("-fx-background-color: transparent; -fx-cursor: hand;");
        cell.setUserData(rawUserData);

        Circle avatarCircle = new Circle(20);
        avatarCircle.setStroke(javafx.scene.paint.Color.web("#b18fc4"));
        avatarCircle.setStrokeWidth(1.5);

        javafx.scene.paint.LinearGradient neonGradient = new javafx.scene.paint.LinearGradient(
                0, 0, 1, 1, true, javafx.scene.paint.CycleMethod.NO_CYCLE,
                new javafx.scene.paint.Stop(0, javafx.scene.paint.Color.web("#b18fc4")),
                new javafx.scene.paint.Stop(1, javafx.scene.paint.Color.web("#09010f"))
        );
        avatarCircle.setFill(neonGradient);

        try {
            if (avatarPath != null && !avatarPath.equals("default") && !avatarPath.isEmpty() && !avatarPath.equalsIgnoreCase("none")) {
                File file = new File(avatarPath);
                if (file.exists()) {
                    avatarCircle.setFill(new ImagePattern(new Image(file.toURI().toString())));
                } else {
                    avatarCircle.setFill(neonGradient);
                }
            } else {
                avatarCircle.setFill(neonGradient);
            }
        } catch (Exception e) {
            avatarCircle.setFill(neonGradient);
        }

        Circle statusCircle = new Circle(5);
        if (rawUserData.toLowerCase().contains("online") || status.equalsIgnoreCase("в мережі") || status.equalsIgnoreCase("online")) {
            statusCircle.setFill(javafx.scene.paint.Color.web("#2ecc71"));
        } else {
            statusCircle.setFill(javafx.scene.paint.Color.web("transparent"));
        }

        StackPane avatarStack = new StackPane();
        avatarStack.getChildren().addAll(avatarCircle, statusCircle);
        StackPane.setAlignment(statusCircle, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(statusCircle, new Insets(0, 2, 2, 0));

        VBox textContainer = new VBox(2);
        textContainer.setAlignment(Pos.CENTER_LEFT);

        Label nicknameLabel = new Label(nickname);
        nicknameLabel.setTextFill(javafx.scene.paint.Color.web("#f7e6f7"));
        nicknameLabel.setStyle("-fx-font-family: 'Courier New'; -fx-font-weight: bold; -fx-font-size: 14px;");

        String cleanUsername = username.startsWith("@") ? username : "@" + username;
        Label usernameLabel = new Label(cleanUsername);
        usernameLabel.setTextFill(javafx.scene.paint.Color.web("#b18fc4"));
        usernameLabel.setStyle("-fx-font-family: 'Courier New'; -fx-font-size: 11px;");

        Label phoneLabel = new Label(phone);
        phoneLabel.setTextFill(javafx.scene.paint.Color.web("#685075"));
        phoneLabel.setStyle("-fx-font-family: 'Courier New'; -fx-font-size: 10px;");

        textContainer.getChildren().addAll(nicknameLabel, usernameLabel, phoneLabel);

        cell.getChildren().addAll(avatarStack, textContainer);
        return cell;
    }

    public HBox createSearchSuggestionCell(String phone, String username, String nickname) {
        HBox cell = new HBox(12);
        cell.setAlignment(Pos.CENTER_LEFT);
        cell.setPadding(new Insets(8, 12, 8, 12));

        cell.setStyle("-fx-background-color: transparent; -fx-cursor: hand;");
        cell.setOnMouseEntered(e -> cell.setStyle("-fx-background-color: #230b36; -fx-cursor: hand;"));
        cell.setOnMouseExited(e -> cell.setStyle("-fx-background-color: transparent;"));

        VBox textContainer = new VBox(2);
        textContainer.setAlignment(Pos.CENTER_LEFT);

        Label nicknameLabel = new Label(nickname);
        nicknameLabel.setTextFill(javafx.scene.paint.Color.web("#f7e6f7"));
        nicknameLabel.setStyle("-fx-font-family: 'Courier New'; -fx-font-weight: bold; -fx-font-size: 14px;");

        String displayUsername = username.startsWith("@") ? username : "@" + username;
        Label usernameLabel = new Label(displayUsername);
        usernameLabel.setTextFill(javafx.scene.paint.Color.web("#b18fc4"));
        usernameLabel.setStyle("-fx-font-family: 'Courier New'; -fx-font-size: 11px;");

        Label phoneLabel = new Label(phone);
        phoneLabel.setTextFill(javafx.scene.paint.Color.web("#685075"));
        phoneLabel.setStyle("-fx-font-family: 'Courier New'; -fx-font-size: 10px;");

        textContainer.getChildren().addAll(nicknameLabel, usernameLabel, phoneLabel);
        cell.getChildren().add(textContainer);

        return cell;
    }

    public void updateTopBarStatus(String rawData) {
        ResourceBundle bundle = LanguageManager.getBundle();
        if (rawData == null || rawData.isEmpty()) {
            currentChatNameLabel.setText(bundle.getString("chat.top.chat"));
            currentChatStatusLabel.setText("");
            return;
        }

        String nickname = bundle.getString("chat.profile.defaultUser");
        String status = bundle.getString("chat.status.offline");
        String avatarPath = "default";

        javafx.scene.paint.LinearGradient neonGradient = new javafx.scene.paint.LinearGradient(
                0, 0, 1, 1, true, javafx.scene.paint.CycleMethod.NO_CYCLE,
                new javafx.scene.paint.Stop(0, javafx.scene.paint.Color.web("#b18fc4")),
                new javafx.scene.paint.Stop(1, javafx.scene.paint.Color.web("#09010f"))
        );

        if (rawData.contains("||")) {
            String[] parts = rawData.split("\\|\\|");
            nickname = parts.length > 2 ? parts[2].trim() : bundle.getString("chat.profile.defaultUser");
            if (parts.length > 3) {
                String rawStatus = parts[3].trim();
                if (rawStatus.equalsIgnoreCase("online")) {
                    status = bundle.getString("chat.status.online");
                } else if (rawStatus.contains("recently") || rawStatus.equalsIgnoreCase("recently")) {
                    status = bundle.getString("chat.status.recently");
                } else if (rawStatus.contains("long ago") || rawStatus.equalsIgnoreCase("long ago")) {
                    status = bundle.getString("chat.status.longAgo");
                } else {
                    status = bundle.getString("chat.status.offline");
                }
            }
            avatarPath = parts.length > 4 ? parts[4].trim() : "default";
        }
        else {
            if (rawData.contains("(")) {
                nickname = rawData.substring(rawData.indexOf("(") + 1, rawData.indexOf(")"));
            } else if (rawData.contains(" — ")) {
                nickname = rawData.split(" — ")[0].trim();
            } else {
                nickname = rawData.split(" ")[0].trim();
            }

            if (rawData.toLowerCase().contains("online")) {
                status = bundle.getString("chat.status.online");
            } else if (rawData.toLowerCase().contains("recently")) {
                status = bundle.getString("chat.status.recently");
            } else if (rawData.toLowerCase().contains("long ago")) {
                status = bundle.getString("chat.status.longAgo");
            } else {
                status = bundle.getString("chat.status.offline");
            }
        }

        currentChatNameLabel.setText(nickname);
        currentChatStatusLabel.setText(status);

        if (status.equals(bundle.getString("chat.status.online"))) {
            currentChatStatusLabel.setTextFill(javafx.scene.paint.Color.web("#2ecc71"));
        } else if (status.equals(bundle.getString("chat.status.recently"))) {
            currentChatStatusLabel.setTextFill(javafx.scene.paint.Color.web("#b18fc4"));
        } else {
            currentChatStatusLabel.setTextFill(javafx.scene.paint.Color.web("#685075"));
        }

        if (partnerAvatarRect != null || currentChatNameLabel.getParent() != null) {
            javafx.scene.shape.Rectangle targetRect = null;

            if (chatHeader != null) {
                for (Node node : chatHeader.getChildren()) {
                    if (node instanceof javafx.scene.shape.Rectangle) {
                        targetRect = (javafx.scene.shape.Rectangle) node;
                        break;
                    }
                }
            }

            if (targetRect != null) {
                try {
                    if (avatarPath == null || avatarPath.isEmpty() || avatarPath.equalsIgnoreCase("default") ||
                            avatarPath.equalsIgnoreCase("none") || avatarPath.equalsIgnoreCase("null")) {
                        targetRect.setFill(neonGradient);
                    } else {
                        File file = new File(avatarPath);
                        if (file.exists()) {
                            targetRect.setFill(new ImagePattern(new Image(file.toURI().toString())));
                        } else {
                            targetRect.setFill(neonGradient);
                        }
                    }
                } catch (Exception e) {
                    System.err.println("Error rendering avatar: " + e.getMessage());
                    targetRect.setFill(neonGradient);
                }
            }
        }
    }

    public void updateChatWindowDisplay() {
        chatMessageListView.getItems().clear();
        if (currentSelectedChat.isEmpty()) return;

        List<Message> history = chatHistories.get(currentSelectedChat);
        if (history == null) return;

        String lastDate = "";

        for (Message msg : history) {
            String msgDate = "";
            if (msg.getTime() != null && msg.getTime().contains(" ")) {
                msgDate = msg.getTime().split(" ")[0];
            } else {
                msgDate = LocalDate.now().toString();
            }
            if (!msgDate.equals(lastDate)) {
                HBox dateRow = createDateSeparator(msgDate);
                chatMessageListView.getItems().add(dateRow);
                lastDate = msgDate;
            }
            HBox rowContainer = createMessageBubble(msg);
            chatMessageListView.getItems().add(rowContainer);
        }

        Platform.runLater(() -> {
            if (!chatMessageListView.getItems().isEmpty()) {
                chatMessageListView.scrollTo(chatMessageListView.getItems().size() - 1);
            }
        });
    }




    @FXML
    private void handleToggleProfilePanel() {
        profileEditPanel.setVisible(!profileEditPanel.isVisible());
        profileEditPanel.setManaged(profileEditPanel.isVisible());
    }

    @FXML
    private void handleCancelProfileEdit() {
        this.tempAvatarPath = null;
        setupAvatarCircle(this.currentAvatarPath);

        if (profileNameField != null) profileNameField.setText(this.nickname);
        if (profileBioField != null) profileBioField.setText(this.bio);

        if (profileBirthDatePicker != null) {
            if (this.birthDateStr == null || this.birthDateStr.equalsIgnoreCase("not specified") || this.birthDateStr.equalsIgnoreCase("не вказано") || this.birthDateStr.isEmpty()) {
                profileBirthDatePicker.setValue(null);
            } else {
                try {
                    profileBirthDatePicker.setValue(LocalDate.parse(this.birthDateStr));
                } catch (Exception e) {
                    profileBirthDatePicker.setValue(null);
                }
            }
        }

        handleToggleProfilePanel();
    }

    @FXML
    private void handleUpdateProfile() {
        ResourceBundle bundle = LanguageManager.getBundle();
        String newName = profileNameField.getText().trim();
        String bio = profileBioField.getText().trim();
        String birthDate = (profileBirthDatePicker.getValue() != null)
                ? profileBirthDatePicker.getValue().toString()
                : bundle.getString("profile.birth.notSpecified");

        if (newName.isEmpty()) {
            newName = myUsernameLabel.getText();
        }

        if (newName.contains("|") || bio.contains("|") || newName.contains(";") || bio.contains(";")) {
            CommonFunctions.showCustomErrorAlert(bundle.getString("signup.error.invalidCharacters"));
            return;
        }

        this.nickname = newName;
        this.bio = bio;
        this.birthDateStr = birthDate;
        if (myDisplayNameLabel != null) myDisplayNameLabel.setText(newName);
        profileNameField.setText(newName);

        if (bio.isEmpty()) bio = " ";

        if (this.tempAvatarPath != null) {
            this.currentAvatarPath = this.tempAvatarPath;
            this.tempAvatarPath = null;
        }

        String payload = myUsernameLabel.getText() + " | " + newName + " | " + birthDate + " | " + bio + " | " + currentAvatarPath;
        Message profileMsg = new Message(this.userPhone, "Server", payload, "update_profile");
        networkManager.sendMessage(profileMsg);

        setupAvatarCircle(this.currentAvatarPath);

        handleToggleProfilePanel();
    }

    @FXML
    private void handleEditAvatar() {
        ResourceBundle bundle = LanguageManager.getBundle();

        javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
        fileChooser.setTitle(bundle.getString("profile.avatar.chooseTitle"));
        fileChooser.getExtensionFilters().addAll(
                new javafx.stage.FileChooser.ExtensionFilter(bundle.getString("profile.avatar.filterDescription"), "*.png", "*.jpg", "*.jpeg")
        );
        Stage stage = (Stage) titleBar.getScene().getWindow();
        File file = fileChooser.showOpenDialog(stage);
        if (file != null) {
            openCropWindowForProfile(file, stage);
        }
    }

    @FXML
    private void handleDeleteAvatar() {
        this.tempAvatarPath = "default";
        try {
            javafx.scene.paint.LinearGradient neonGradient = new javafx.scene.paint.LinearGradient(
                    0, 0, 1, 1, true, javafx.scene.paint.CycleMethod.NO_CYCLE,
                    new javafx.scene.paint.Stop(0, javafx.scene.paint.Color.web("#b18fc4")),
                    new javafx.scene.paint.Stop(1, javafx.scene.paint.Color.web("#09010f"))
            );
            if (myMenuAvatarRect != null) {
                myMenuAvatarRect.setFill(neonGradient);
            }
        } catch (Exception e) {
            System.err.println("Avatar square temporary reset error: " + e.getMessage());
        }
    }

    private void openCropWindowForProfile(File srcFile, Stage ownerStage) {
        ImageEditorHelper.openCropWindow(srcFile, ownerStage, (croppedFile, croppedImage) -> {
            this.tempAvatarPath = croppedFile.getAbsolutePath();
            if (myMenuAvatarRect != null) {
                myMenuAvatarRect.setFill(new javafx.scene.paint.ImagePattern(croppedImage));
            }
        });
    }

    private void setupAvatarCircle(String avatarPath) {
        try {
            Image img;
            if (avatarPath == null || avatarPath.equals("default") || avatarPath.isEmpty()) {
                javafx.scene.paint.LinearGradient neonGradient = new javafx.scene.paint.LinearGradient(
                        0, 0, 1, 1, true, javafx.scene.paint.CycleMethod.NO_CYCLE,
                        new javafx.scene.paint.Stop(0, javafx.scene.paint.Color.web("#b18fc4")),
                        new javafx.scene.paint.Stop(1, javafx.scene.paint.Color.web("#09010f"))
                );
                if (myAvatarCircle != null) myAvatarCircle.setFill(neonGradient);
                if (myMenuAvatarRect != null) myMenuAvatarRect.setFill(neonGradient);
                return;
            } else {
                File file = new File(avatarPath);
                if (file.exists()) {
                    img = new Image(file.toURI().toString());
                } else {
                    img = null;
                }

                if (img != null) {
                    ImagePattern pattern = new ImagePattern(img);
                    if (myAvatarCircle != null) myAvatarCircle.setFill(pattern);
                    if (myMenuAvatarRect != null) myMenuAvatarRect.setFill(pattern);
                }
            }
        } catch (Exception e) {
            System.err.println("Avatar upload error: " + e.getMessage());
        }
    }




    @FXML
    private void handleMinimizeWindow(ActionEvent event) { CommonFunctions.minimize(event); }

    @FXML
    private void handleCloseWindow() { CommonFunctions.close(); }

    @FXML
    private void handleMaximizeWindow() {
        Stage s = (Stage)titleBar.getScene().getWindow();
        if (s.isMaximized()) { s.setMaximized(false); maximizeBtn.setText("🗖"); }
        else { s.setMaximized(true); maximizeBtn.setText("🗗"); }
    }


    public String getChatKey(Message msg) {
        return msg.getTo().equals("all") ? "all" : (msg.getFrom().equals(this.userPhone) ? msg.getTo() : msg.getFrom());
    }
    public String getUserPhone() { return userPhone; }
    public String getCurrentSelectedChat() { return currentSelectedChat; }
    public void setCurrentSelectedChat(String currentSelectedChat) { this.currentSelectedChat = currentSelectedChat; }
    public Map<String, List<Message>> getChatHistories() { return chatHistories; }
    public NetworkManager getNetworkManager() { return networkManager; }
    public ListView<HBox> getChatMessageListView() { return chatMessageListView; }
    public ListView<HBox> getUsersListView() { return usersListView; }
    public TextField getSearchField() { return searchField; }
    public javafx.scene.control.ContextMenu getSearchSuggestions() { return searchSuggestions; }
    public Label getPartnerNicknameLabel() { return partnerNicknameLabel; }
    public Label getPartnerUsernameLabel() { return partnerUsernameLabel; }
    public Label getPartnerPhoneLabel() { return partnerPhoneLabel; }
    public Label getPartnerBirthLabel() { return partnerBirthLabel; }
    public Label getPartnerBioLabel() { return partnerBioLabel; }
    public javafx.scene.shape.Rectangle getPartnerAvatarRect() { return partnerAvatarRect; }
    public VBox getPartnerProfilePanel() { return partnerProfilePanel; }
}

