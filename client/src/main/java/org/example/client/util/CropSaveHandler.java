package org.example.client.util;

import javafx.scene.image.Image;
import java.io.File;

@FunctionalInterface
public interface CropSaveHandler {
    void onSave(File croppedFile, Image croppedImage);
}