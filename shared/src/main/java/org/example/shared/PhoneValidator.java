package org.example.shared;

import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.Phonenumber.PhoneNumber;

public class PhoneValidator {
    private static final PhoneNumberUtil phoneUtil = PhoneNumberUtil.getInstance();

    public static boolean isValidNumber(String rawPhoneNumber, String defaultCountry) {
        if (rawPhoneNumber == null || rawPhoneNumber.trim().isEmpty()) {
            return false;
        }
        try {
            PhoneNumber number = phoneUtil.parse(rawPhoneNumber, defaultCountry.toUpperCase());
            return phoneUtil.isValidNumber(number);
        } catch (NumberParseException e) {
            return false;
        }
    }

    public static String formatToE164(String rawPhoneNumber, String defaultCountry) {
        if (rawPhoneNumber == null || rawPhoneNumber.trim().isEmpty()) {
            return "";
        }
        try {
            PhoneNumber number = phoneUtil.parse(rawPhoneNumber, defaultCountry.toUpperCase());
            if (phoneUtil.isValidNumber(number)) {
                return phoneUtil.format(number, PhoneNumberUtil.PhoneNumberFormat.E164);
            }
        } catch (NumberParseException ignored) {}
        return rawPhoneNumber;
    }
}