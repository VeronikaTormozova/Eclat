package org.example.client.controller;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.*;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.example.client.util.Country;
import org.example.client.util.LanguageManager;
import org.example.client.model.NetworkManager;
import org.example.client.model.NetworkListener;
import org.example.client.util.ImageEditorHelper;
import org.example.client.util.CommonFunctions;
import org.example.shared.Message;
import org.example.shared.PhoneValidator;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ResourceBundle;

public class SignUpController implements NetworkListener {

    @FXML private ComboBox<Country> countryComboBox;
    @FXML private HBox titleBar;
    @FXML private PasswordField passwordField;
    @FXML private TextField passwordTextField;
    @FXML private TextField ipField;
    @FXML private TextField usernameField;
    @FXML private TextField displayNameField;
    @FXML private TextField phoneField;
    @FXML private DatePicker birthDatePicker;
    @FXML private Label errorLabel;
    @FXML private Hyperlink loginLink;
    @FXML private Button registerBtn;
    @FXML private ImageView avatarImageView;
    @FXML private javafx.scene.shape.Circle avatarCircleHolder;

    private File selectedAvatarFile = null;

    @FXML
    public void initialize() {
        passwordField.textProperty().bindBidirectional(passwordTextField.textProperty());

        CommonFunctions.setupCountryAndPhoneSystem(countryComboBox, phoneField);

        CommonFunctions.makeDraggable(titleBar);

        CommonFunctions.setupDatePicker(birthDatePicker, true);

        javafx.scene.shape.Circle clip = new javafx.scene.shape.Circle(55, 55, 55);
        avatarImageView.setClip(clip);
    }


    @FXML
    private void handleDeleteAvatar() {
        this.selectedAvatarFile = null;
        try {
            if (avatarImageView != null) {
                avatarImageView.setImage(null);
            }
            javafx.scene.paint.LinearGradient neonGradient = new javafx.scene.paint.LinearGradient(
                    0, 0, 1, 1, true, javafx.scene.paint.CycleMethod.NO_CYCLE,
                    new javafx.scene.paint.Stop(0, javafx.scene.paint.Color.web("#b18fc4")),
                    new javafx.scene.paint.Stop(1, javafx.scene.paint.Color.web("#09010f"))
            );
            if (avatarCircleHolder != null) {
                avatarCircleHolder.setFill(neonGradient);
            }
        } catch (Exception e) {
            System.err.println("Failed to reset avatar placeholder: " + e.getMessage());
        }
    }

    @FXML
    private void handleSelectAvatar() {
        ResourceBundle bundle = LanguageManager.getBundle();
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle(bundle.containsKey("avatar.fileChooserTitle") ? bundle.getString("avatar.fileChooserTitle") : "Select Photo");
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.gif")
        );

        Stage stage = (Stage) registerBtn.getScene().getWindow();
        File file = fileChooser.showOpenDialog(stage);

        if (file != null) {
            ImageEditorHelper.openCropWindow(file, stage, (croppedFile, croppedImage) -> {
                this.selectedAvatarFile = croppedFile;
                if (avatarImageView != null) {
                    avatarImageView.setImage(croppedImage);
                }
            });
        }
    }

    @FXML
    private void handleSignUp() {
        loginLink.setVisible(false);
        loginLink.setManaged(false);
        errorLabel.setText("");

        ResourceBundle bundle = LanguageManager.getBundle();

        String ip = ipField.getText().trim();
        String username = usernameField.getText().trim();
        String rawPhoneInput = phoneField.getText().trim();
        String password = passwordField.getText().trim();

        if (ip.isEmpty() || username.isEmpty() || rawPhoneInput.isEmpty() || password.isEmpty()) {
            errorLabel.setText(bundle.getString("error.emptyFields"));
            return;
        }

        String displayNameInput = displayNameField.getText().trim();
        if (username.contains("|") || displayNameInput.contains("|") || password.contains("|") ||
                username.contains(";") || displayNameInput.contains(";") || password.contains(";")) {
            errorLabel.setText(bundle.getString("signup.error.invalidCharacters"));
            return;
        }

        String cleanUsername = username.startsWith("@") ? username.substring(1) : username;
        if (!cleanUsername.matches("^[a-zA-Z0-9_]{3,20}$")) {
            errorLabel.setText(bundle.getString("signup.error.invalidUsername"));
            return;
        }
        username = "@" + cleanUsername;

        if (password.length() < 8) {
            errorLabel.setText(bundle.getString("signup.error.shortPassword"));
            return;
        }

        String birthDate = bundle.getString("signup.date.notSpecified");
        if (birthDatePicker.getValue() != null) {
            LocalDate selectedDate = birthDatePicker.getValue();
            if (selectedDate.isAfter(LocalDate.now())) {
                errorLabel.setText(bundle.getString("signup.error.futureBirthDate"));
                return;
            }
            if (selectedDate.isBefore(LocalDate.now().minusYears(150))) {
                errorLabel.setText(bundle.getString("signup.error.unrealBirthDate"));
                return;
            }
            birthDate = selectedDate.toString();
        }

        Country selectedCountry = countryComboBox.getSelectionModel().getSelectedItem();
        String digitsOnly = rawPhoneInput.replaceAll("[^\\d]", "");
        String fullPhoneNumber = "+" + selectedCountry.getPhoneCode() + digitsOnly;

        if (!PhoneValidator.isValidNumber(fullPhoneNumber, selectedCountry.getCode())) {
            errorLabel.setText(bundle.getString("signup.error.invalidPhone"));
            phoneField.setStyle("-fx-background-color: #ffcccc; -fx-background-radius: 5; -fx-font-family: 'Courier New'; -fx-font-size: 16px;");
            return;
        } else {
            phoneField.setStyle("-fx-background-color: #e8e6e8; -fx-background-radius: 5; -fx-font-family: 'Courier New'; -fx-font-size: 16px;");
        }

        String cleanPhone = PhoneValidator.formatToE164(fullPhoneNumber, selectedCountry.getCode());
        String displayName = (!displayNameInput.isEmpty()) ? displayNameInput : username;

        String avatarPath = (selectedAvatarFile != null) ? selectedAvatarFile.getAbsolutePath() : "default";
        String payload = username + " | " + displayName + " | " + birthDate + " | " + avatarPath;

        boolean isConnected = NetworkManager.getInstance().connect(ip, 8080);
        if (!isConnected) {
            errorLabel.setText(bundle.getString("signup.error.serverOff"));
            return;
        }

        NetworkManager.getInstance().setCurrentListener(this);

        Message regReq = new Message(cleanPhone, "Server", payload, "register_request", password);
        NetworkManager.getInstance().sendMessage(regReq);
    }

    @Override
    public void onMessageReceived(Message response) {
        ResourceBundle bundle = LanguageManager.getBundle();

        if (response.getType().equals("auth_success")) {
            String dbData = response.getText();
            String userPhone = response.getTo();

            Platform.runLater(() -> {
                try {
                    FXMLLoader loader = new FXMLLoader(getClass().getResource("/org/example/client/view/chat-view.fxml"));
                    loader.setResources(bundle);
                    Parent root = loader.load();
                    org.example.client.controller.ChatController chatController = loader.getController();
                    boolean initSuccess = chatController.initData(null, null, null, dbData, userPhone);

                    if (initSuccess) {
                        Stage stage = (Stage) titleBar.getScene().getWindow();
                        Scene scene = new Scene(root, 850, 650);
                        stage.setTitle(bundle.getString("chat.title"));
                        stage.setScene(scene);
                        stage.centerOnScreen();
                        stage.show();
                    } else {
                        errorLabel.setText("Помилка ініціалізації даних чату");
                    }
                } catch (IOException e) {
                    e.printStackTrace();
                    errorLabel.setText("Не вдалося завантажити вікно чату: " + e.getMessage());
                }
            });
        }
        else if (response.getType().equals("auth_error")) {
            String serverError = response.getText();
            if (serverError.equals("phone_already_exists")) {
                errorLabel.setText(bundle.getString("signup.error.phoneExists"));
                loginLink.setVisible(true);
                loginLink.setManaged(true);
            } else if (serverError.equals("username_taken")) {
                errorLabel.setText(bundle.getString("signup.error.usernameTaken"));
            } else {
                errorLabel.setText(serverError);
            }
            NetworkManager.getInstance().disconnect();
        }
    }

    private void updatePhonePromptText(Country selectedCountry) {
        if (selectedCountry == null) return;
        com.google.i18n.phonenumbers.PhoneNumberUtil util = com.google.i18n.phonenumbers.PhoneNumberUtil.getInstance();
        com.google.i18n.phonenumbers.Phonenumber.PhoneNumber exampleNumber =
                util.getExampleNumberForType(selectedCountry.getCode(), com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType.MOBILE);

        if (exampleNumber != null) {
            String formattedExample = util.format(exampleNumber, com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat.NATIONAL);
            phoneField.setPromptText(formattedExample);
        } else {
            phoneField.setPromptText("XX XXX XX XX");
        }
    }

    @FXML
    private void handleMinimizeWindow(ActionEvent event) { CommonFunctions.minimize(event); }

    @FXML
    private void handleCloseWindow() { CommonFunctions.close(); }

    @FXML
    private void handleTogglePassword() {
        CommonFunctions.handleTogglePassword(passwordField, passwordTextField);
    }

    @FXML
    private void handleGoToLogin() {
        switchScene("/org/example/client/view/login-view.fxml", "login.title", 700, 700);
    }

    @FXML
    private void handleBackToWelcome() {
        switchScene("/org/example/client/view/welcome-view.fxml", "welcome.title", 700, 700);
    }

    private void switchScene(String fxmlPath, String title, double width, double height) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
            ResourceBundle bundle = LanguageManager.getBundle();
            loader.setResources(bundle);
            Parent root = loader.load();
            Stage stage = (Stage) titleBar.getScene().getWindow();
            Scene scene = new Scene(root, width, height);
            String translatedTitle = bundle.getString(title);
            stage.setTitle(translatedTitle);
            stage.setScene(scene);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}