package org.example.server.controller;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
import org.example.server.Server;
import java.util.List;

public class ServerController {

    @FXML private HBox titleBar;
    @FXML private ListView<String> sessionsListView;
    @FXML private Label selectedSessionLabel;
    @FXML private TextArea sessionLogTextArea;
    @FXML private javafx.scene.control.TextField searchField;

    private double xOffset = 0;
    private double yOffset = 0;

    @FXML
    public void initialize() {
        Server.setController(this);

        titleBar.setOnMousePressed(event -> {
            xOffset = event.getSceneX();
            yOffset = event.getSceneY();
        });
        titleBar.setOnMouseDragged(event -> {
            Stage stage = (Stage) titleBar.getScene().getWindow();
            stage.setX(event.getScreenX() - xOffset);
            stage.setY(event.getScreenY() - yOffset);
        });

        searchField.textProperty().addListener((observable, oldValue, newValue) -> {
            refreshSessionsList();
        });

        sessionsListView.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                updateSessionDetailDisplay(newValue);
            } else {
                selectedSessionLabel.setText("Select a conversation to inspect");
                sessionLogTextArea.clear();
            }
        });

        refreshSessionsList();
    }

    public void refreshSessionsList() {
        Platform.runLater(() -> {
            String selected = sessionsListView.getSelectionModel().getSelectedItem();

            String query = (searchField != null) ? searchField.getText() : "";
            sessionsListView.getItems().clear();
            List<String> activeSessions = Server.getFormattedSessions(query);
            sessionsListView.getItems().addAll(activeSessions);
            if (selected != null && sessionsListView.getItems().contains(selected)) {
                sessionsListView.getSelectionModel().select(selected);
                updateSessionDetailDisplay(selected);
            }
        });
    }

    private void updateSessionDetailDisplay(String sessionKey) {
        selectedSessionLabel.setText("Inspection: " + sessionKey);
        String logContent = Server.getSessionMessagesLog(sessionKey);

        sessionLogTextArea.setText(logContent);

        Platform.runLater(() -> {
            sessionLogTextArea.selectPositionCaret(sessionLogTextArea.getLength());
            sessionLogTextArea.deselect();
        });
    }

    @FXML
    private void handleMinimizeWindow(javafx.event.ActionEvent event) {
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.setIconified(true);
    }

    @FXML
    private void handleCloseWindow(javafx.event.ActionEvent event) {
        Platform.exit();
        System.exit(0);
    }
}