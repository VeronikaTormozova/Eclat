package org.example.client.util;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ResourceBundle;
import java.util.Set;

public class CommonFunctions {
    private static double xOffset = 0;
    private static double yOffset = 0;

    public static void makeDraggable(Node titleBar) {
        if (titleBar == null) return;
        titleBar.setOnMousePressed(event -> {
            xOffset = event.getSceneX();
            yOffset = event.getSceneY();
        });

        titleBar.setOnMouseDragged(event -> {
            Stage stage = (Stage) titleBar.getScene().getWindow();
            stage.setX(event.getScreenX() - xOffset);
            stage.setY(event.getScreenY() - yOffset);
        });
    }

    public static void minimize(ActionEvent event) {
        if (event.getSource() instanceof Button) {
            Stage stage = (Stage) ((Button) event.getSource()).getScene().getWindow();
            stage.setIconified(true);
        }
    }

    public static void close() {
        System.exit(0);
    }

    public static void handleTogglePassword(TextField passwordField, TextField passwordTextField) {
        if (passwordField.isVisible()) {
            passwordField.setVisible(false);
            passwordField.setManaged(false);
            passwordTextField.setVisible(true);
            passwordTextField.setManaged(true);
        } else {
            passwordTextField.setVisible(false);
            passwordTextField.setManaged(false);
            passwordField.setVisible(true);
            passwordField.setManaged(true);
        }
    }

    public static void setupCountryAndPhoneSystem(ComboBox<Country> countryComboBox, TextField phoneField){
        if (countryComboBox == null || phoneField == null) return;

        com.google.i18n.phonenumbers.PhoneNumberUtil util = com.google.i18n.phonenumbers.PhoneNumberUtil.getInstance();
        javafx.collections.ObservableList<Country> countries = javafx.collections.FXCollections.observableArrayList();

            for (String region : util.getSupportedRegions()) {
            int countryCode = util.getCountryCodeForRegion(region);
            String displayName = new java.util.Locale("", region).getDisplayCountry();
            countries.add(new Country(region, displayName, countryCode));
        }

            countries.sort((c1, c2) -> c1.getCode().equals("UA") ? -1 : c2.getCode().equals("UA") ? 1 : Integer.compare(c1.getPhoneCode(), c2.getPhoneCode()));

            countryComboBox.setItems(countries);

            if (!countries.isEmpty()) {
            countryComboBox.getSelectionModel().select(0);
        }

             phoneField.textProperty().addListener((observable, oldValue, newValue) -> {
            if (!newValue.matches("\\d*")) {
                phoneField.setText(newValue.replaceAll("[^\\d]", ""));
            }
        });
    }

    public static void setupDatePicker(DatePicker datePicker, boolean applyCustomCss) {
        if (datePicker == null) return;

        datePicker.setEditable(false);
        datePicker.getEditor().setStyle("-fx-cursor: hand;");
        datePicker.getEditor().setOnMouseClicked(event -> {
            if (!datePicker.isShowing()) {
                datePicker.show();
            }
        });

        DateTimeFormatter userDefFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy");
        datePicker.setConverter(new javafx.util.StringConverter<LocalDate>() {
            @Override public String toString(LocalDate object) { return object != null ? userDefFormatter.format(object) : ""; }
            @Override public LocalDate fromString(String string) { return null; }
        });

        Platform.runLater(() -> {
            try {
                javafx.scene.Parent parent = datePicker.getParent();
                if (parent instanceof Pane) {
                    Pane container = (Pane) parent;

                    if (container.lookup("#clearDateBtn") == null) {
                        Button clearDateBtn = new Button("✕");
                        clearDateBtn.setId("clearDateBtn");
                        clearDateBtn.setStyle("-fx-background-color: transparent; -fx-text-fill: #b18fc4; -fx-font-family: 'Courier New'; -fx-font-weight: bold; -fx-font-size: 14px; -fx-cursor: hand; -fx-padding: 0 5 0 5;");

                        clearDateBtn.setOnAction(ae -> datePicker.setValue(null));

                        if (container instanceof HBox) {
                            HBox hbox = (HBox) container;
                            int index = hbox.getChildren().indexOf(datePicker);
                            hbox.getChildren().add(index + 1, clearDateBtn);
                            hbox.setAlignment(Pos.CENTER_LEFT);
                        } else {
                            container.getChildren().add(clearDateBtn);
                        }
                    }
                }
            } catch (Exception ex) {
                System.err.println("Calendar clear button init failed: " + ex.getMessage());
            }

            if (applyCustomCss && datePicker.getScene() != null) {
                Scene scene = datePicker.getScene();
                String datePickerCss =
                        ".date-picker > .arrow-button { -fx-padding: 0 !important; -fx-width: 0 !important; -fx-max-width: 0 !important; -fx-min-width: 0 !important; -fx-background-color: transparent !important; } " +
                                ".date-picker > .arrow-button > .arrow { -fx-shape: '' !important; -fx-padding: 0 !important; } " +
                                ".date-picker-popup { -fx-background-color: #09010f !important; -fx-border-color: #310b4f !important; -fx-border-width: 1px !important; } " +
                                ".date-picker-popup > .month-year-pane { -fx-background-color: #12011c !important; } " +
                                ".date-picker-popup > .month-year-pane * { -fx-text-fill: #ffffff !important; } " +
                                ".date-picker-popup > .month-year-pane .label { -fx-text-fill: #ffffff !important; -fx-font-family: 'Courier New' !important; -fx-font-weight: bold !important; } " +
                                ".date-picker-popup > .month-year-pane .button { -fx-background-color: transparent !important; -fx-text-fill: #b18fc4 !important; } " +
                                ".date-picker-popup > .calendar-grid { -fx-background-color: #09010f !important; } " +
                                ".date-picker-popup .date-cell { -fx-background-color: #12011c !important; -fx-text-fill: #cdc4d4 !important; -fx-font-family: 'Courier New' !important; } " +
                                ".date-picker-popup .date-cell:hover { -fx-background-color: #310b4f !important; -fx-text-fill: #f7e6f7 !important; } " +
                                ".date-picker-popup .date-cell:selected { -fx-background-color: #b18fc4 !important; -fx-text-fill: #12011c !important; } " +
                                ".date-picker-popup .today { -fx-border-color: #b18fc4 !important; -fx-border-width: 1px !important; } " +
                                ".date-picker-popup .week-number-cell { -fx-text-fill: #b18fc4 !important; } " +
                                ".context-menu { -fx-background-color: #12011c !important; -fx-border-color: #310b4f !important; -fx-max-height: 200px !important; } " +
                                ".context-menu .menu-item .label { -fx-text-fill: #f7e6f7 !important; -fx-font-family: 'Courier New' !important; } " +
                                ".context-menu .menu-item:focused { -fx-background-color: #310b4f !important; }";

                String dataUrl = "data:text/css," + datePickerCss;
                if (!scene.getStylesheets().contains(dataUrl)) {
                    scene.getStylesheets().add(dataUrl);
                }
            }
        });

        datePicker.showingProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal) {
                Platform.runLater(() -> {
                    for (javafx.stage.Window window : javafx.stage.Window.getWindows()) {
                        if (window.getScene() != null && window.getScene().getRoot() != null) {
                            javafx.scene.Node monthYearPane = window.getScene().getRoot().lookup(".month-year-pane");

                            if (monthYearPane != null) {
                                Set<Node> labels = monthYearPane.lookupAll(".label");

                                for (javafx.scene.Node node : labels) {
                                    if (node instanceof Label) {
                                        Label lbl = (Label) node;

                                        if (lbl.getText() != null && lbl.getText().trim().matches("\\d{4}")) {
                                            lbl.setStyle("-fx-text-fill: #ffffff !important; -fx-cursor: hand; -fx-font-weight: bold;");

                                            lbl.setOnMouseClicked(e -> {
                                                ContextMenu yearMenu = new ContextMenu();
                                                yearMenu.setStyle("-fx-background-color: #12011c; -fx-border-color: #b18fc4;");

                                                int currentYear = LocalDate.now().getYear();
                                                for (int y = currentYear; y >= 1930; y--) {
                                                    int selectedYear = y;
                                                    MenuItem item = new MenuItem(String.valueOf(y));
                                                    item.setStyle("-fx-text-fill: #f7e6f7; -fx-font-family: 'Courier New';");
                                                    item.setOnAction(ae -> {
                                                        LocalDate currentVal = datePicker.getValue();
                                                        if (currentVal == null) currentVal = LocalDate.now();

                                                        datePicker.setValue(LocalDate.of(
                                                                selectedYear,
                                                                currentVal.getMonthValue(),
                                                                currentVal.getDayOfMonth()
                                                        ));
                                                    });
                                                    yearMenu.getItems().add(item);
                                                }
                                                yearMenu.show(lbl, e.getScreenX(), e.getScreenY());
                                            });
                                        } else {
                                            lbl.setStyle("-fx-text-fill: #ffffff !important;");
                                            lbl.setOnMouseClicked(null);
                                        }
                                    }
                                }
                                break;
                            }
                        }
                    }
                });
            }
        });
    }

    public static void configureSmoothListView(ListView<HBox> listView, String scrollbarStyle) {
        if (listView == null) return;

        String transparentCss =
                ".list-view .list-cell:filled:selected { -fx-background-color: transparent !important; } " +
                        ".list-view .list-cell:filled:hover { -fx-background-color: transparent !important; } " +
                        ".list-view .list-cell { -fx-background-color: transparent !important; }";
        listView.getStylesheets().add("data:text/css," + transparentCss);

        listView.setOnScroll(scrollEvent -> {
            ScrollBar scrollBar = (ScrollBar) listView.lookup(".scroll-bar:vertical");
            if (scrollBar != null && scrollBar.isVisible()) {
                scrollEvent.consume();
                double deltaY = scrollEvent.getDeltaY();
                double speedModifier = 0.02;

                double currentVal = scrollBar.getValue();
                double newVal = currentVal - (deltaY * speedModifier);

                if (newVal < scrollBar.getMin()) newVal = scrollBar.getMin();
                if (newVal > scrollBar.getMax()) newVal = scrollBar.getMax();

                scrollBar.setValue(newVal);
            }
        });

        Platform.runLater(() -> {
            if (listView.getScene() != null && scrollbarStyle != null) {
                listView.getScene().getStylesheets().add(
                        "data:text/css," + scrollbarStyle.replaceAll(" ", "%20")
                );
            }
        });
    }

    public static void showCustomErrorAlert(String message) {
        ResourceBundle bundle = LanguageManager.getBundle();
        Stage alertStage = new Stage();
        alertStage.initStyle(StageStyle.TRANSPARENT);
        alertStage.initModality(Modality.APPLICATION_MODAL);

        Label msgLabel = new Label(message);
        msgLabel.setWrapText(true);
        msgLabel.setMaxWidth(320);
        msgLabel.setStyle("-fx-text-fill: #f7e6f7; -fx-font-family: 'Courier New'; -fx-font-size: 14px; -fx-alignment: center;");

        Label iconLabel = new Label(bundle.getString("chat.alert.errorTitle"));
        iconLabel.setStyle("-fx-font-size: 35px; -fx-font-family: 'Courier New'; -fx-padding: 0 0 10 0; -fx-text-fill: #ffffff;");

        Button closeBtn = new Button(bundle.getString("chat.alert.closeBtn"));
        closeBtn.setStyle(
                "-fx-background-color: #b18fc4; -fx-text-fill: #12011c; -fx-font-family: 'Courier New'; " +
                        "-fx-font-weight: bold; -fx-font-size: 13px; -fx-background-radius: 6px; -fx-cursor: hand; -fx-padding: 8 20 8 20;"
        );
        closeBtn.setOnAction(e -> alertStage.close());
        closeBtn.setOnMouseEntered(m -> closeBtn.setStyle(closeBtn.getStyle() + "-fx-background-color: #cdafe0;"));
        closeBtn.setOnMouseExited(m -> closeBtn.setStyle(closeBtn.getStyle() + "-fx-background-color: #b18fc4;"));

        VBox contentBox = new VBox(12, iconLabel, msgLabel, closeBtn);
        contentBox.setAlignment(Pos.CENTER);
        contentBox.setPadding(new Insets(25));
        contentBox.setStyle(
                "-fx-background-color: #09010f; -fx-border-color: #b18fc4; -fx-border-width: 2px; -fx-border-radius: 10px; -fx-background-radius: 10px;"
        );

        makeDraggable(contentBox);

        Scene scene = new Scene(contentBox);
        scene.setFill(javafx.scene.paint.Color.TRANSPARENT);
        alertStage.setScene(scene);
        alertStage.centerOnScreen();
        alertStage.showAndWait();
    }

}