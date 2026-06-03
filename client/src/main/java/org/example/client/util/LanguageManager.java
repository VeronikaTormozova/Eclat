package org.example.client.util;

import java.util.Locale;
import java.util.ResourceBundle;

public class LanguageManager {
    private static Locale currentLocale = new Locale("uk");

    public static Locale getCurrentLocale() {
        return currentLocale;
    }

    public static void toggleLanguage() {
        if (currentLocale.getLanguage().equals("uk")) {
            currentLocale = new Locale("en");
        } else {
            currentLocale = new Locale("uk");
        }
    }

    public static ResourceBundle getBundle() {
        return ResourceBundle.getBundle("org.example.client.strings", currentLocale);
    }
}