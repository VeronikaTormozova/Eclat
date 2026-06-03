package org.example.client.util;

import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Files;

public class ImageEditorHelper {

    private static class CropDelta {
        double x, y, w, h;
    }

    public static void centerCropBoxInsideImage(Rectangle cropBox, ImageView imageView) {
        Platform.runLater(() -> {
            double imgX = imageView.getBoundsInParent().getMinX();
            double imgY = imageView.getBoundsInParent().getMinY();
            double imgW = imageView.getBoundsInParent().getWidth();
            double imgH = imageView.getBoundsInParent().getHeight();

            double side = Math.min(imgW, imgH) * 0.6;
            if (side < 40) side = 40;

            cropBox.setWidth(side);
            cropBox.setHeight(side);
            cropBox.setX(imgX + (imgW - side) / 2);
            cropBox.setY(imgY + (imgH - side) / 2);
        });
    }

    public static Image rotateImagePhysics(Image src, double angle) {
        int w = (int) src.getWidth();
        int height = (int) src.getHeight();
        int newW = (angle == 90 || angle == -90 || angle == 270 || angle == -270) ? height : w;
        int newH = (angle == 90 || angle == -90 || angle == 270 || angle == -270) ? w : height;
        WritableImage dest = new WritableImage(newW, newH);
        PixelReader reader = src.getPixelReader();
        PixelWriter writer = dest.getPixelWriter();

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < w; x++) {
                int argb = reader.getArgb(x, y);
                if (angle == 90 || angle == -270) writer.setArgb(height - 1 - y, x, argb);
                else if (angle == 180 || angle == -180) writer.setArgb(w - 1 - x, height - 1 - y, argb);
                else if (angle == 270 || angle == -90) writer.setArgb(y, w - 1 - x, argb);
                else writer.setArgb(x, y, argb);
            }
        }
        return dest;
    }
/*
    public static byte[] normalizeImageOrientation(File imageFile) {
        try {
            BufferedImage src = ImageIO.read(imageFile);

            if (src == null) {
                return Files.readAllBytes(imageFile.toPath());
            }

            int orientation = getExifOrientation(imageFile);
            int angle = 0;
            boolean swapDimensions = false;

            switch (orientation) {
                case 3:
                    angle = 180;
                    break;
                case 6:
                    angle = 90;
                    swapDimensions = true;
                    break;
                case 8:
                    angle = 270;
                    swapDimensions = true;
                    break;
                default:
                    angle = 0;
            }

            if (angle == 0) {
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                String format = imageFile.getName().toLowerCase().endsWith(".png") ? "png" : "jpg";
                ImageIO.write(src, format, baos);
                return baos.toByteArray();
            }

            int newWidth = swapDimensions ? src.getHeight() : src.getWidth();
            int newHeight = swapDimensions ? src.getWidth() : src.getHeight();

            BufferedImage dest = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = dest.createGraphics();

            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            AffineTransform at = new AffineTransform();
            at.translate(newWidth / 2.0, newHeight / 2.0);
            at.rotate(Math.toRadians(angle));
            at.translate(-src.getWidth() / 2.0, -src.getHeight() / 2.0);

            g.drawRenderedImage(src, at);
            g.dispose();

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            String format = imageFile.getName().toLowerCase().endsWith(".png") ? "png" : "jpg";
            ImageIO.write(dest, format, baos);

            return baos.toByteArray();

        } catch (Exception e) {
            e.printStackTrace();
            try {
                return Files.readAllBytes(imageFile.toPath());
            } catch (Exception ex) {
                return null;
            }
        }
    }

    public static int getExifOrientation(File file) {
        try (InputStream is = new FileInputStream(file)) {
            byte[] bytes = new byte[8];
            if (is.read(bytes) != 8) return 1;
            if ((bytes[0] & 0xFF) != 0xFF || (bytes[1] & 0xFF) != 0xD8) return 1;

            while (true) {
                int marker = is.read();
                if (marker == -1 || marker != 0xFF) return 1;
                int markerType = is.read();
                if (markerType == -1 || markerType == 0xD9 || markerType == 0xDA) return 1;

                int p1 = is.read();
                int p2 = is.read();
                if (p1 == -1 || p2 == -1) return 1;
                int length = (p1 << 8) | p2;

                if (markerType == 0xE1) {
                    byte[] exifData = new byte[length - 2];
                    if (is.read(exifData) != length - 2) return 1;

                    if (exifData.length < 6 || exifData[0] != 'E' || exifData[1] != 'x' || exifData[2] != 'i' || exifData[3] != 'f') return 1;

                    boolean isLittleEndian = exifData[6] == 'I';
                    int tiffOffset = 6;

                    int ifdOffset = getTIFFBytes(exifData, tiffOffset + 4, 4, isLittleEndian) + tiffOffset;
                    if (ifdOffset >= exifData.length) return 1;

                    int entryCount = getTIFFBytes(exifData, ifdOffset, 2, isLittleEndian);
                    for (int i = 0; i < entryCount; i++) {
                        int entryOffset = ifdOffset + 2 + i * 12;
                        if (entryOffset + 12 > exifData.length) return 1;

                        int tag = getTIFFBytes(exifData, entryOffset, 2, isLittleEndian);
                        if (tag == 0x0112) {
                            return getTIFFBytes(exifData, entryOffset + 8, 2, isLittleEndian);
                        }
                    }
                    return 1;
                } else {
                    long skipped = is.skip(length - 2);
                    if (skipped <= 0) return 1;
                }
            }
        } catch (Exception e) {
            return 1;
        }
    }

    private static int getTIFFBytes(byte[] bytes, int offset, int length, boolean isLittleEndian) {
        int value = 0;
        if (isLittleEndian) {
            for (int i = length - 1; i >= 0; i--) {
                value = (value << 8) | (bytes[offset + i] & 0xFF);
            }
        } else {
            for (int i = 0; i < length; i++) {
                value = (value << 8) | (bytes[offset + i] & 0xFF);
            }
        }
        return value;
    }
*/

public static byte[] fileToBytes(File file) {
    try {
        return Files.readAllBytes(file.toPath());
    } catch (Exception e) {
        e.printStackTrace();
        return null;
    }
}


    public static void openCropWindow(File srcFile, Stage ownerStage, CropSaveHandler onSaveCallback) {
        try {
            final Image[] workingImage = { new Image(srcFile.toURI().toString()) };
            Stage cropStage = new Stage();

            cropStage.initStyle(StageStyle.UNDECORATED);
            cropStage.initModality(Modality.WINDOW_MODAL);
            cropStage.initOwner(ownerStage);

            HBox customTitleBar = new HBox();
            customTitleBar.setStyle("-fx-background-color: #12011c; -fx-padding: 0 5 0 15; -fx-alignment: CENTER_LEFT;");
            customTitleBar.setPrefHeight(35);

            Label titleLabel = new Label("Редактор аватара профілю");
            titleLabel.setStyle("-fx-text-fill: #b18fc4; -fx-font-family: 'Courier New'; -fx-font-size: 18px;");

            Region titleSpacer = new Region();
            HBox.setHgrow(titleSpacer, Priority.ALWAYS);

            Button closeBtn = new Button("✕");
            closeBtn.setStyle("-fx-background-color: transparent; -fx-text-fill: #b18fc4; -fx-font-family: 'Courier New'; -fx-font-weight: bold; -fx-font-size: 14px; -fx-cursor: hand;");
            closeBtn.setOnAction(ae -> cropStage.close());

            customTitleBar.getChildren().addAll(titleLabel, titleSpacer, closeBtn);

            final double[] windowOffset = new double[2];
            customTitleBar.setOnMousePressed(me -> {
                windowOffset[0] = me.getSceneX();
                windowOffset[1] = me.getSceneY();
            });
            customTitleBar.setOnMouseDragged(me -> {
                cropStage.setX(me.getScreenX() - windowOffset[0]);
                cropStage.setY(me.getScreenY() - windowOffset[1]);
            });

            ImageView imageView = new ImageView(workingImage[0]);
            imageView.setPreserveRatio(true);
            imageView.setFitWidth(500);
            imageView.setFitHeight(450);

            StackPane imageContainer = new StackPane(imageView);
            imageContainer.setPrefSize(550.0, 500.0);
            imageContainer.setMinSize(550.0, 500.0);
            imageContainer.setMaxSize(550.0, 500.0);
            imageContainer.setStyle("-fx-background-color: #111111; -fx-border-color: #333333; -fx-border-radius: 5;");

            Pane overlayPane = new Pane();
            overlayPane.setPrefSize(550.0, 500.0);
            overlayPane.setMinSize(550.0, 500.0);
            overlayPane.setMaxSize(550.0, 500.0);

            Rectangle cropBox = new Rectangle(185, 160, 180, 180);
            cropBox.setFill(Color.TRANSPARENT);
            cropBox.setStroke(Color.web("#b18fc4"));
            cropBox.setStrokeWidth(3);

            Rectangle resizeHandle = new Rectangle(12, 12);
            resizeHandle.setFill(Color.WHITE);
            resizeHandle.setStroke(Color.web("#b18fc4"));
            resizeHandle.setStrokeWidth(1);
            resizeHandle.setStyle("-fx-cursor: se-resize;");

            resizeHandle.xProperty().bind(cropBox.xProperty().add(cropBox.widthProperty()).subtract(6));
            resizeHandle.yProperty().bind(cropBox.yProperty().add(cropBox.heightProperty()).subtract(6));

            overlayPane.getChildren().addAll(cropBox, resizeHandle);
            StackPane mainCanvas = new StackPane(imageContainer, overlayPane);

            final CropDelta dragDelta = new CropDelta();
            cropBox.setStyle("-fx-cursor: move;");

            cropBox.setOnMousePressed(me -> {
                dragDelta.x = cropBox.getX() - me.getSceneX();
                dragDelta.y = cropBox.getY() - me.getSceneY();
            });
            cropBox.setOnMouseDragged(me -> {
                double newX = me.getSceneX() + dragDelta.x;
                double newY = me.getSceneY() + dragDelta.y;

                double imgX = imageView.getBoundsInParent().getMinX();
                double imgY = imageView.getBoundsInParent().getMinY();
                double imgW = imageView.getBoundsInParent().getWidth();
                double imgH = imageView.getBoundsInParent().getHeight();

                if (newX < imgX) newX = imgX;
                if (newX + cropBox.getWidth() > imgX + imgW) newX = imgX + imgW - cropBox.getWidth();
                if (newY < imgY) newY = imgY;
                if (newY + cropBox.getHeight() > imgY + imgH) newY = imgY + imgH - cropBox.getHeight();

                cropBox.setX(newX);
                cropBox.setY(newY);
            });

            resizeHandle.setOnMousePressed(me -> {
                dragDelta.x = me.getSceneX();
                dragDelta.y = me.getSceneY();
                dragDelta.w = cropBox.getWidth();
                dragDelta.h = cropBox.getHeight();
            });
            resizeHandle.setOnMouseDragged(me -> {
                double deltaX = me.getSceneX() - dragDelta.x;
                double newSize = dragDelta.w + deltaX;

                double imgX = imageView.getBoundsInParent().getMinX();
                double imgY = imageView.getBoundsInParent().getMinY();
                double imgW = imageView.getBoundsInParent().getWidth();
                double imgH = imageView.getBoundsInParent().getHeight();

                double maxW = imgX + imgW - cropBox.getX();
                double maxH = imgY + imgH - cropBox.getY();
                double maxSize = Math.min(maxW, maxH);

                if (newSize < 40) newSize = 40;
                if (newSize > maxSize) newSize = maxSize;

                cropBox.setWidth(newSize);
                cropBox.setHeight(newSize);
            });

            Button rotateLeftBtn = new Button("↺ 90°");
            Button rotateRightBtn = new Button("↻ 90°");
            Button saveBtn = new Button("Зберегти");

            String btnStyle = "-fx-background-color: transparent; -fx-text-fill: #b18fc4; -fx-border-color: #b18fc4; -fx-border-radius: 5; -fx-font-family: 'Courier New'; -fx-cursor: hand;";
            rotateLeftBtn.setStyle(btnStyle);
            rotateRightBtn.setStyle(btnStyle);
            saveBtn.setStyle("-fx-background-color: transparent; -fx-text-fill: #f7e6f7; -fx-border-color: #f7e6f7; -fx-border-radius: 8; -fx-background-radius: 8; -fx-cursor: hand; -fx-font-family: 'Courier New'; -fx-font-size: 16px; -fx-padding: 5 15 5 15;");

            rotateLeftBtn.setOnAction(ae -> {
                workingImage[0] = rotateImagePhysics(workingImage[0], -90);
                imageView.setImage(workingImage[0]);
                centerCropBoxInsideImage(cropBox, imageView);
            });

            rotateRightBtn.setOnAction(ae -> {
                workingImage[0] = rotateImagePhysics(workingImage[0], 90);
                imageView.setImage(workingImage[0]);
                centerCropBoxInsideImage(cropBox, imageView);
            });

            saveBtn.setOnAction(ae -> {
                try {
                    double imgBoundsX = imageView.getBoundsInParent().getMinX();
                    double imgBoundsY = imageView.getBoundsInParent().getMinY();
                    double imgVisualW = imageView.getBoundsInParent().getWidth();
                    double relativeX = cropBox.getX() - imgBoundsX;
                    double relativeY = cropBox.getY() - imgBoundsY;
                    double scale = workingImage[0].getWidth() / imgVisualW;

                    int cropX = (int) (relativeX * scale);
                    int cropY = (int) (relativeY * scale);
                    int cropSide = (int) (cropBox.getWidth() * scale);

                    cropX = Math.max(0, Math.min(cropX, (int) workingImage[0].getWidth() - 1));
                    cropY = Math.max(0, Math.min(cropY, (int) workingImage[0].getHeight() - 1));
                    if (cropX + cropSide > workingImage[0].getWidth()) cropSide = (int) workingImage[0].getWidth() - cropX;
                    if (cropY + cropSide > workingImage[0].getHeight()) cropSide = (int) workingImage[0].getHeight() - cropY;

                    PixelReader reader = workingImage[0].getPixelReader();
                    WritableImage croppedImg = new WritableImage(reader, cropX, cropY, cropSide, cropSide);

                    File croppedFile = new File(System.getProperty("java.io.tmpdir"), "avatar_" + System.currentTimeMillis() + ".png");
                    javax.imageio.ImageIO.write(javafx.embed.swing.SwingFXUtils.fromFXImage(croppedImg, null), "png", croppedFile);

                    if (onSaveCallback != null) {
                        onSaveCallback.onSave(croppedFile, croppedImg);
                    }

                    cropStage.close();
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            });

            HBox controls = new HBox(15, rotateLeftBtn, saveBtn, rotateRightBtn);
            controls.setAlignment(Pos.CENTER);

            VBox contentLayout = new VBox(15, mainCanvas, controls);
            contentLayout.setAlignment(Pos.CENTER);
            contentLayout.setStyle("-fx-background-color: #000; -fx-padding: 20;");

            VBox rootLayout = new VBox(0, customTitleBar, contentLayout);
            rootLayout.setStyle("-fx-background-color: #000000; -fx-border-color: #230b36; -fx-border-width: 1.5;");

            javafx.scene.effect.InnerShadow innerShadow = new javafx.scene.effect.InnerShadow();
            innerShadow.setBlurType(javafx.scene.effect.BlurType.GAUSSIAN);
            innerShadow.setHeight(41.3);
            innerShadow.setWidth(42.1);
            innerShadow.setRadius(20.35);
            innerShadow.setColor(Color.web("#b29db6", 0.35));
            rootLayout.setEffect(innerShadow);

            Scene scene = new Scene(rootLayout, 600, 640);
            cropStage.setScene(scene);
            cropStage.setResizable(false);

            cropStage.setOnShown(e -> centerCropBoxInsideImage(cropBox, imageView));
            cropStage.showAndWait();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}