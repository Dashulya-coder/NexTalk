package com.nextalk.model;

public enum UserRole {
    USER, ADMIN;

    public static UserRole fromString(String value) {
        return valueOf(value.toUpperCase());
    }
}
