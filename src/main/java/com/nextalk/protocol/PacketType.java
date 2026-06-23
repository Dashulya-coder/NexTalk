package com.nextalk.protocol;

public enum PacketType {

    // Client → Server requests
    REGISTER(0x01),
    LOGIN(0x02),
    LOGOUT(0x03),
    SEND_MSG(0x04),
    GET_HISTORY(0x05),
    SEARCH_USER(0x06),
    GET_CHATS(0x07),
    MSG_STATUS(0x08),
    DELETE_MSG(0x09),

    // Admin-only requests
    ADMIN_BLOCK_USER(0x0A),
    ADMIN_GET_USERS(0x0B),
    ADMIN_STATS(0x0C),

    // Server → Client pushes
    PUSH_MSG(0x10),
    PUSH_STATUS(0x11),
    PUSH_USER_STATUS(0x12),

    // Server responses
    OK(0xFE),
    ERROR(0xFF);

    private final int code;

    PacketType(int code) {
        this.code = code;
    }

    public byte getCode() {
        return (byte) code;
    }

    public static PacketType fromCode(byte code) {
        int unsigned = code & 0xFF;
        for (PacketType type : values()) {
            if (type.code == unsigned) return type;
        }
        throw new IllegalArgumentException("Unknown packet type: 0x" + Integer.toHexString(unsigned));
    }
}
