package com.nextalk.protocol;

import com.nextalk.crypto.AesService;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

public class PacketParser {

    private final AesService aes;

    public PacketParser(AesService aes) {
        this.aes = aes;
    }

    public Packet parse(byte[] raw) throws Exception {
        if (raw.length < PacketBuilder.HEADER_SIZE + 2) {
            throw new IllegalArgumentException("Packet too short: " + raw.length);
        }
        if (raw[0] != PacketBuilder.MAGIC) {
            throw new IllegalArgumentException("Invalid magic byte: 0x" + Integer.toHexString(raw[0] & 0xFF));
        }

        int expectedHeaderCrc = Crc16.calculate(raw, 0, PacketBuilder.HEADER_SIZE - 2);
        int actualHeaderCrc = ((raw[14] & 0xFF) << 8) | (raw[15] & 0xFF);
        if (expectedHeaderCrc != actualHeaderCrc) {
            throw new IllegalArgumentException("Header CRC mismatch");
        }

        ByteBuffer buf = ByteBuffer.wrap(raw);
        PacketType type = PacketType.fromCode(raw[1]);
        long sessionId = buf.getLong(2);
        int bodyLen = buf.getInt(10);

        if (raw.length != PacketBuilder.HEADER_SIZE + bodyLen + 2) {
            throw new IllegalArgumentException("Packet length mismatch");
        }

        int expectedBodyCrc = Crc16.calculate(raw, PacketBuilder.HEADER_SIZE, bodyLen);
        int actualBodyCrc = ((raw[PacketBuilder.HEADER_SIZE + bodyLen] & 0xFF) << 8)
                          |  (raw[PacketBuilder.HEADER_SIZE + bodyLen + 1] & 0xFF);
        if (expectedBodyCrc != actualBodyCrc) {
            throw new IllegalArgumentException("Body CRC mismatch");
        }

        byte[] encryptedBody = new byte[bodyLen];
        System.arraycopy(raw, PacketBuilder.HEADER_SIZE, encryptedBody, 0, bodyLen);

        byte[] plainBody = aes.decrypt(encryptedBody);
        String payload = new String(plainBody, StandardCharsets.UTF_8);

        return new Packet(type, sessionId, payload);
    }
}
