package com.nextalk.protocol;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;

public class PacketReader {

    private PacketReader() {}

    public static byte[] readPacket(DataInputStream in) throws IOException {
        byte[] header = new byte[PacketBuilder.HEADER_SIZE];
        in.readFully(header);

        int bodyLen = ByteBuffer.wrap(header, 10, 4).getInt();
        if (bodyLen < 0 || bodyLen > 10 * 1024 * 1024) {
            throw new IOException("Invalid body length: " + bodyLen);
        }

        byte[] rest = new byte[bodyLen + 2];
        in.readFully(rest);

        byte[] raw = new byte[PacketBuilder.HEADER_SIZE + bodyLen + 2];
        System.arraycopy(header, 0, raw, 0, PacketBuilder.HEADER_SIZE);
        System.arraycopy(rest, 0, raw, PacketBuilder.HEADER_SIZE, rest.length);
        return raw;
    }
}
