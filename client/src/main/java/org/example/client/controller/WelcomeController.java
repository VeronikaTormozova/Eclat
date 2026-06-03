package org.example.client.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
import org.example.client.util.CommonFunctions;
import org.example.client.util.LanguageManager;

import java.util.ResourceBundle;

public class WelcomeController {

    @FXML private HBox titleBar;

    @FXML
    public void initialize() {
        CommonFunctions.makeDraggable(titleBar);
    }

    @FXML
    private void handleToggleLanguage() {
        LanguageManager.toggleLanguage();
        switchScene("/org/example/client/view/welcome-view.fxml", "welcome.title", 700, 700);
    }

    @FXML
    private void handleMinimizeWindow(ActionEvent event) { CommonFunctions.minimize(event); }

    @FXML
    private void handleCloseWindow() { CommonFunctions.close(); }


    @FXML
    public void handleOpenLogin() {
        switchScene("/org/example/client/view/login-view.fxml", "login.title", 700, 700);
    }

    @FXML
    public void handleOpenSignUp() {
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