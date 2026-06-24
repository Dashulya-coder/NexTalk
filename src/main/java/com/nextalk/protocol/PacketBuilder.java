package com.nextalk.protocol;

import com.nextalk.crypto.AesService;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;


public class PacketBuilder {

    static final byte MAGIC = 0x4E;
    static final int HEADER_SIZE = 16;

    private final AesService aes;

    public PacketBuilder(AesService aes) {
        this.aes = aes;
    }

    public byte[] build(Packet packet) throws Exception {
        byte[] plainBody = packet.getPayload().getBytes(StandardCharsets.UTF_8);
        byte[] encryptedBody = aes.encrypt(plainBody);
        int bodyLen = encryptedBody.length;

        byte[] raw = new byte[HEADER_SIZE + bodyLen + 2];
        ByteBuffer buf = ByteBuffer.wrap(raw);

        buf.put(0, MAGIC);
        buf.put(1, packet.getType().getCode());
        buf.putLong(2, packet.getSessionId());
        buf.putInt(10, bodyLen);

        int headerCrc = Crc16.calculate(raw, 0, HEADER_SIZE - 2);
        raw[14] = (byte) ((headerCrc >> 8) & 0xFF);
        raw[15] = (byte) (headerCrc & 0xFF);

        System.arraycopy(encryptedBody, 0, raw, HEADER_SIZE, bodyLen);

        int bodyCrc = Crc16.calculate(raw, HEADER_SIZE, bodyLen);
        raw[HEADER_SIZE + bodyLen]     = (byte) ((bodyCrc >> 8) & 0xFF);
        raw[HEADER_SIZE + bodyLen + 1] = (byte) (bodyCrc & 0xFF);

        return raw;
    }
}
