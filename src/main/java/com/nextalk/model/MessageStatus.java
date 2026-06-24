package com.nextalk.model;

public enum MessageStatus {
    SENT, DELIVERED, READ;

    public static MessageStatus fromString(String value) {
        return valueOf(value.toUpperCase());
    }
}
