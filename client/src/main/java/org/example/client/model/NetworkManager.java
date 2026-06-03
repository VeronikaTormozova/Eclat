package org.example.client.model;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.example.client.util.LanguageManager;
import org.example.shared.Message;
import java.io.*;
import java.net.Socket;
import java.util.ResourceBundle;

public class NetworkManager implements Runnable {
    private static NetworkManager instance;

    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private boolean running = false;

    private NetworkListener currentListener;

    private NetworkManager() {}

    public static synchronized NetworkManager getInstance() {
        if (instance == null) {
            instance = new NetworkManager();
        }
        return instance;
    }

    public boolean connect(String ip, int port) {
        try {
            disconnect();

            this.socket = new Socket(ip, port);
            this.out = new PrintWriter(socket.getOutputStream(), true);
            this.in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            this.running = true;

            new Thread(this).start();
            return true;
        } catch (Exception e) {
            ResourceBundle bundle = LanguageManager.getBundle();
            System.err.println(bundle.getString("error.connection.failed") + e.getMessage());
            return false;
        }
    }

    public void disconnect() {
        try {
            running = false;
            if (in != null) in.close();
            if (out != null) out.close();
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (Exception e) {
            System.err.println("Error closing socket: " + e.getMessage());
        }
    }

    @Override
    public void run() {
        try {
            String xmlLine;
            while (running && (xmlLine = in.readLine()) != null) {
                Message msg = Message.fromXml(xmlLine);
                if (msg != null && currentListener != null) {
                    Platform.runLater(() -> currentListener.onMessageReceived(msg));
                }
            }
        } catch (IOException e) {
            if (running) {
                Platform.runLater(this::showCustomNetworkErrorAlert);
            }
        }
    }

    private void showCustomNetworkErrorAlert() {
        ResourceBundle bundle = LanguageManager.getBundle();

        Stage alertStage = new Stage();
        alertStage.initStyle(StageStyle.TRANSPARENT);
        alertStage.initModality(Modality.APPLICATION_MODAL);

        Label iconLabel = new Label(bundle.getString("error.label"));
        iconLabel.setStyle("-fx-text-fill: #FF0000; -fx-font-family: 'Courier New'; -fx-font-size:40 ; -fx-padding: 0 0 5 0;");

        Label titleLabel = new Label(bundle.getString("error.network.title"));
        titleLabel.setStyle("-fx-text-fill: #b18fc4; -fx-font-family: 'Courier New'; -fx-font-size: 17px;");

        Label msgLabel = new Label(bundle.getString("error.network.content"));
        msgLabel.setWrapText(true);
        msgLabel.setMaxWidth(300);
        msgLabel.setStyle("-fx-text-fill: #f7e6f7; -fx-font-family: 'Courier New'; -fx-font-size: 17px; -fx-alignment: center; -fx-text-alignment: center;");

        Button closeBtn = new Button("OK");
        closeBtn.setStyle(
                "-fx-background-color: #b18fc4; -fx-text-fill: #12011c; -fx-font-family: 'Courier New'; " +
                        " -fx-font-size: 17px; -fx-background-radius: 6px; -fx-cursor: hand; -fx-padding: 6 25 6 25;"
        );
        closeBtn.setOnAction(e -> alertStage.close());
        closeBtn.setOnMouseEntered(m -> closeBtn.setStyle(closeBtn.getStyle() + "-fx-background-color: #cdafe0;"));
        closeBtn.setOnMouseExited(m -> closeBtn.setStyle(closeBtn.getStyle() + "-fx-background-color: #b18fc4;"));

        VBox contentBox = new VBox(12, iconLabel, titleLabel, msgLabel, closeBtn);
        contentBox.setAlignment(Pos.CENTER);
        contentBox.setPadding(new Insets(20));
        contentBox.setStyle(
                "-fx-background-color: #09010f; -fx-border-color: #b18fc4; -fx-border-width: 2px; -fx-border-radius: 10px; -fx-background-radius: 10px;"
        );

        final double[] xOffset = new double[1];
        final double[] yOffset = new double[1];
        contentBox.setOnMousePressed(event -> {
            xOffset[0] = event.getSceneX();
            yOffset[0] = event.getSceneY();
        });
        contentBox.setOnMouseDragged(event -> {
            alertStage.setX(event.getScreenX() - xOffset[0]);
            alertStage.setY(event.getScreenY() - yOffset[0]);
        });

        Scene scene = new Scene(contentBox);
        scene.setFill(javafx.scene.paint.Color.TRANSPARENT);
        alertStage.setScene(scene);
        alertStage.centerOnScreen();
        alertStage.showAndWait();
    }

    public void setCurrentListener(NetworkListener listener) {
        this.currentListener = listener;
    }

    public void sendMessage(Message msg) {
        if (out != null && msg != null) {
            out.println(msg.toXml());
        }
    }
}