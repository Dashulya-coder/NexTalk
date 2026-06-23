package com.nextalk.protocol;

import com.nextalk.crypto.AesService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;

import static org.junit.jupiter.api.Assertions.*;

class ProtocolTest {

    private PacketBuilder builder;
    private PacketParser parser;

    @BeforeEach
    void setUp() {
        byte[] key = new byte[32];
        for (int i = 0; i < 32; i++) key[i] = (byte) (i + 1);
        AesService aes = new AesService(key);
        builder = new PacketBuilder(aes);
        parser  = new PacketParser(aes);
    }

    @Test
    void buildAndParse_roundTrip() throws Exception {
        Packet original = new Packet(PacketType.SEND_MSG, 42L, "{\"text\":\"Hello!\"}");
        byte[] raw = builder.build(original);
        Packet parsed = parser.parse(raw);

        assertEquals(PacketType.SEND_MSG, parsed.getType());
        assertEquals(42L, parsed.getSessionId());
        assertEquals("{\"text\":\"Hello!\"}", parsed.getPayload());
    }

    @Test
    void buildAndParse_emptyPayload() throws Exception {
        Packet original = new Packet(PacketType.LOGOUT, 99L, "{}");
        byte[] raw = builder.build(original);
        Packet parsed = parser.parse(raw);

        assertEquals(PacketType.LOGOUT, parsed.getType());
        assertEquals(99L, parsed.getSessionId());
        assertEquals("{}", parsed.getPayload());
    }

    @Test
    void buildAndParse_noSession() throws Exception {
        Packet original = new Packet(PacketType.LOGIN, Packet.NO_SESSION,
                "{\"nickname\":\"alice\",\"password\":\"secret\"}");
        byte[] raw = builder.build(original);
        Packet parsed = parser.parse(raw);

        assertEquals(PacketType.LOGIN, parsed.getType());
        assertEquals(0L, parsed.getSessionId());
    }

    @Test
    void parse_invalidMagic_throwsException() throws Exception {
        Packet p = new Packet(PacketType.OK, 1L, "{}");
        byte[] raw = builder.build(p);
        raw[0] = 0x00; // corrupt magic
        assertThrows(IllegalArgumentException.class, () -> parser.parse(raw));
    }

    @Test
    void parse_corruptHeaderCrc_throwsException() throws Exception {
        Packet p = new Packet(PacketType.OK, 1L, "{}");
        byte[] raw = builder.build(p);
        raw[14] ^= 0xFF; // flip header CRC
        assertThrows(IllegalArgumentException.class, () -> parser.parse(raw));
    }

    @Test
    void parse_corruptBodyCrc_throwsException() throws Exception {
        Packet p = new Packet(PacketType.OK, 1L, "{}");
        byte[] raw = builder.build(p);
        raw[raw.length - 1] ^= 0xFF; // flip last byte of body CRC
        assertThrows(IllegalArgumentException.class, () -> parser.parse(raw));
    }

    @Test
    void packetReader_readsExactBytes() throws Exception {
        Packet p = new Packet(PacketType.SEND_MSG, 7L, "{\"text\":\"test\"}");
        byte[] raw = builder.build(p);

        // simulates a stream with two back-to-back packets
        byte[] doubled = new byte[raw.length * 2];
        System.arraycopy(raw, 0, doubled, 0, raw.length);
        System.arraycopy(raw, 0, doubled, raw.length, raw.length);

        DataInputStream in = new DataInputStream(new ByteArrayInputStream(doubled));
        byte[] first  = PacketReader.readPacket(in);
        byte[] second = PacketReader.readPacket(in);

        Packet p1 = parser.parse(first);
        Packet p2 = parser.parse(second);
        assertEquals("{\"text\":\"test\"}", p1.getPayload());
        assertEquals("{\"text\":\"test\"}", p2.getPayload());
    }

    @Test
    void allPacketTypes_canBeCodedAndDecoded() {
        for (PacketType type : PacketType.values()) {
            byte code = type.getCode();
            PacketType decoded = PacketType.fromCode(code);
            assertEquals(type, decoded);
        }
    }
}
