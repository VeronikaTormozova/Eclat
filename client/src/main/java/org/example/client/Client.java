package org.example.client;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.geometry.Rectangle2D;
import org.example.client.util.LanguageManager;

public class Client extends Application {

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) throws Exception {
        FXMLLoader fxmlLoader = new FXMLLoader(Client.class.getResource("view/welcome-view.fxml"));
        fxmlLoader.setResources(LanguageManager.getBundle());

        double windowWidth = 700;
        double windowHeight = 700;

        Scene scene = new Scene(fxmlLoader.load(), 700, 700);
        primaryStage.initStyle(StageStyle.UNDECORATED);
        primaryStage.setTitle("Éclat");
        primaryStage.setScene(scene);

        Rectangle2D screenBounds = Screen.getPrimary().getVisualBounds();

        double startX = (screenBounds.getWidth() - windowWidth) / 2.0 + screenBounds.getMinX();
        double startY = (screenBounds.getHeight() - windowHeight) / 2.0 + screenBounds.getMinY() - 70;

        primaryStage.setX(startX);
        primaryStage.setY(startY);
        primaryStage.show();
    }
}