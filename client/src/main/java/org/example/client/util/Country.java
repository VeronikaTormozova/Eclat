package org.example.client.util;

public class Country {
    private final String code;
    private final String name;
    private final int phoneCode;

    public Country(String code, String name, int phoneCode) {
        this.code = code;
        this.name = name;
        this.phoneCode = phoneCode;
    }

    public String getCode() { return code; }
    public int getPhoneCode() { return phoneCode; }

}