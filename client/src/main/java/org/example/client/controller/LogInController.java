package org.example.client.controller;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
import org.example.client.util.Country;
import org.example.client.util.LanguageManager;
import org.example.client.util.CommonFunctions;
import org.example.client.model.NetworkManager;
import org.example.client.model.NetworkListener;
import org.example.shared.PhoneValidator;
import org.example.shared.Message;

import java.io.IOException;
import java.util.ResourceBundle;

public class LogInController implements NetworkListener {

    @FXML private HBox titleBar;
    @FXML private TextField ipField;
    @FXML private ComboBox<Country> countryComboBox;
    @FXML private TextField phoneField;
    @FXML private TextField passwordTextField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;
    @FXML private Button suggestSignUpBtn;

    @FXML
    public void initialize() {
        passwordField.textProperty().bindBidirectional(passwordTextField.textProperty());

        CommonFunctions.setupCountryAndPhoneSystem(countryComboBox, phoneField);

        CommonFunctions.makeDraggable(titleBar);
    }

    @FXML
    private void handleLogin() {
        errorLabel.setText("");
        if (suggestSignUpBtn != null) {
            suggestSignUpBtn.setVisible(false);
            suggestSignUpBtn.setManaged(false);
        }

        ResourceBundle bundle = LanguageManager.getBundle();

        String ip = ipField.getText().trim();
        String rawPhoneInput = phoneField.getText().trim();
        String password = passwordField.getText().trim();
        Country selectedCountry = countryComboBox.getSelectionModel().getSelectedItem();

        if (ip.isEmpty() || rawPhoneInput.isEmpty() || password.isEmpty() || selectedCountry == null) {
            errorLabel.setText(bundle.getString("error.emptyFields"));
            return;
        }

        String fullPhoneNumber = "+" + selectedCountry.getPhoneCode() + rawPhoneInput;

        if (!PhoneValidator.isValidNumber(fullPhoneNumber, selectedCountry.getCode())) {
            errorLabel.setText(bundle.getString("error.invalidPhone"));
            phoneField.setStyle("-fx-background-color: #ffcccc; -fx-background-radius: 5; -fx-font-family: 'Courier New'; -fx-font-size: 18px;");
            return;
        } else {
            phoneField.setStyle("-fx-background-color: #e8e6e8; -fx-background-radius: 5; -fx-font-family: 'Courier New'; -fx-font-size: 18px;");
        }

        String cleanPhone = PhoneValidator.formatToE164(fullPhoneNumber, selectedCountry.getCode());

        boolean isConnected = NetworkManager.getInstance().connect(ip, 8080);
        if (!isConnected) {
            errorLabel.setText(bundle.getString("login.error.serverOffline"));
            return;
        }

        NetworkManager.getInstance().setCurrentListener(this);

        Message loginReq = new Message(cleanPhone, "Server", cleanPhone, "login_request", password);
        NetworkManager.getInstance().sendMessage(loginReq);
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
            String serverErrorMarker = response.getText();

            if ("wrong_password".equals(serverErrorMarker)) {
                errorLabel.setText(bundle.getString("login.error.wrongPassword"));
            } else if ("user_not_found".equals(serverErrorMarker)) {
                errorLabel.setText(bundle.getString("login.error.userNotFound"));

                if (suggestSignUpBtn != null) {
                    suggestSignUpBtn.setText(bundle.getString("login.error.suggestSignUp"));
                    suggestSignUpBtn.setVisible(true);
                    suggestSignUpBtn.setManaged(true);
                }
            } else if ("user_already_online".equals(serverErrorMarker)) {
                errorLabel.setText(bundle.getString("login.error.alreadyOnline"));
            } else {
                errorLabel.setText(serverErrorMarker);
            }
            NetworkManager.getInstance().disconnect();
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
    private void handleBackToWelcome() {
        switchScene("/org/example/client/view/welcome-view.fxml", "welcome.title", 700, 700);
    }

    @FXML
    private void handleSuggestSignUp() {
        switchScene("/org/example/client/view/signup-view.fxml", "signup.title", 700, 870);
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