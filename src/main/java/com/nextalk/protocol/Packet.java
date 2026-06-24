package com.nextalk.protocol;


public class Packet {

    public static final long NO_SESSION = 0L;

    private final PacketType type;
    private final long sessionId;
    private final String payload;

    public Packet(PacketType type, long sessionId, String payload) {
        this.type = type;
        this.sessionId = sessionId;
        this.payload = payload;
    }

    public PacketType getType()   { return type; }
    public long getSessionId()    { return sessionId; }
    public String getPayload()    { return payload; }

    @Override
    public String toString() {
        return "Packet{type=" + type + ", session=" + sessionId + ", payload=" + payload + "}";
    }
}
