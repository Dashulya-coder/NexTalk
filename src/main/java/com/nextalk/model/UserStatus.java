package com.nextalk.model;

public enum UserStatus {
    ACTIVE, BLOCKED;

    public static UserStatus fromString(String value) {
        return valueOf(value.toUpperCase());
    }
}
