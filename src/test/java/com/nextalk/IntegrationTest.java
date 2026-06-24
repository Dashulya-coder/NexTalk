package com.nextalk;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextalk.client.ChatClient;
import com.nextalk.client.PacketDispatcher;
import com.nextalk.db.DatabaseManager;
import com.nextalk.protocol.Packet;
import com.nextalk.protocol.PacketType;
import com.nextalk.server.ChatServer;
import org.junit.jupiter.api.*;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class IntegrationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withInitScript("schema.sql");

    private static ChatServer server;
    private static int testPort;
    private static DatabaseManager db;

    private static ChatClient alice;
    private static ChatClient bob;

    private static long aliceSession;
    private static long bobSession;
    private static int aliceId;
    private static int bobId;

    @BeforeAll
    static void startServer() throws Exception {
        try (ServerSocket ss = new ServerSocket(0)) {
            testPort = ss.getLocalPort();
        }
        db = new DatabaseManager(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword(), 5);
        server = new ChatServer(db, testPort);
        server.start();
        Thread.sleep(200);

        alice = new ChatClient("localhost", testPort);
        bob   = new ChatClient("localhost", testPort);
        alice.connect();
        bob.connect();
    }

    @AfterAll
    static void stopAll() {
        if (alice != null) alice.disconnect();
        if (bob   != null) bob.disconnect();
        if (server != null) server.stop();
        if (db != null) db.close();
    }

    @Test @Order(1)
    void registerAlice() throws Exception {
        String payload = MAPPER.writeValueAsString(Map.of(
                "nickname", "alice", "email", "alice@test.com", "password", "pass123"));
        Packet resp = alice.sendAndReceive(new Packet(PacketType.REGISTER, Packet.NO_SESSION, payload));
        assertTrue(alice.isOk(resp), "Register Alice failed: " + resp.getPayload());
        Map<String, Object> body = MAPPER.readValue(resp.getPayload(), MAP_TYPE);
        assertNotNull(body.get("userId"));
    }

    @Test @Order(2)
    void registerBob() throws Exception {
        String payload = MAPPER.writeValueAsString(Map.of(
                "nickname", "bob", "email", "bob@test.com", "password", "pass456"));
        Packet resp = bob.sendAndReceive(new Packet(PacketType.REGISTER, Packet.NO_SESSION, payload));
        assertTrue(bob.isOk(resp), "Register Bob failed: " + resp.getPayload());
    }

    @Test @Order(3)
    void loginAlice() throws Exception {
        String payload = MAPPER.writeValueAsString(Map.of("nickname", "alice", "password", "pass123"));
        Packet resp = alice.sendAndReceive(new Packet(PacketType.LOGIN, Packet.NO_SESSION, payload));
        assertTrue(alice.isOk(resp), "Login Alice failed: " + resp.getPayload());
        Map<String, Object> body = MAPPER.readValue(resp.getPayload(), MAP_TYPE);
        aliceSession = ((Number) body.get("sessionId")).longValue();
        aliceId      = ((Number) body.get("userId")).intValue();
        alice.setSessionId(aliceSession);
        assertEquals("alice", body.get("nickname"));
    }

    @Test @Order(4)
    void loginBob() throws Exception {
        String payload = MAPPER.writeValueAsString(Map.of("nickname", "bob", "password", "pass456"));
        Packet resp = bob.sendAndReceive(new Packet(PacketType.LOGIN, Packet.NO_SESSION, payload));
        assertTrue(bob.isOk(resp), "Login Bob failed: " + resp.getPayload());
        Map<String, Object> body = MAPPER.readValue(resp.getPayload(), MAP_TYPE);
        bobSession = ((Number) body.get("sessionId")).longValue();
        bobId      = ((Number) body.get("userId")).intValue();
        bob.setSessionId(bobSession);
    }

    @Test @Order(5)
    void searchUser() throws Exception {
        String payload = MAPPER.writeValueAsString(Map.of("query", "bob"));
        Packet resp = alice.sendAndReceive(new Packet(PacketType.SEARCH_USER, aliceSession, payload));
        assertTrue(alice.isOk(resp));
        Map<String, Object> body = MAPPER.readValue(resp.getPayload(), MAP_TYPE);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> users = (List<Map<String, Object>>) body.get("users");
        assertFalse(users.isEmpty());
        assertEquals("bob", users.get(0).get("nickname"));
    }

    @Test @Order(6)
    void sendMessageAndReceivePush() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> received = new AtomicReference<>();

        bob.getPushDispatcher().addListener(new PacketDispatcher.PushListener() {
            @Override
            public void onPushMsg(Packet packet) {
                try {
                    Map<String, Object> body = MAPPER.readValue(packet.getPayload(), MAP_TYPE);
                    byte[] content = Base64.getDecoder().decode((String) body.get("content"));
                    received.set(new String(content, StandardCharsets.UTF_8));
                    latch.countDown();
                } catch (Exception e) {
                    fail("Push parse failed: " + e.getMessage());
                }
            }
            @Override public void onPushStatus(Packet p) {}
            @Override public void onPushUserStatus(Packet p) {}
        });

        String text    = "Привіт, Бобе!";
        String encoded = Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
        String payload = MAPPER.writeValueAsString(Map.of("recipientId", bobId, "content", encoded));
        Packet resp = alice.sendAndReceive(new Packet(PacketType.SEND_MSG, aliceSession, payload));
        assertTrue(alice.isOk(resp), "SendMsg failed: " + resp.getPayload());

        assertTrue(latch.await(5, TimeUnit.SECONDS), "Bob did not receive push message");
        assertEquals(text, received.get());
    }

    @Test @Order(7)
    void getChats() throws Exception {
        Packet resp = alice.sendAndReceive(new Packet(PacketType.GET_CHATS, aliceSession, "{}"));
        assertTrue(alice.isOk(resp));
        Map<String, Object> body = MAPPER.readValue(resp.getPayload(), MAP_TYPE);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> chats = (List<Map<String, Object>>) body.get("chats");
        assertFalse(chats.isEmpty());
        assertEquals("bob", chats.get(0).get("partnerNickname"));
    }

    @Test @Order(8)
    void getHistory() throws Exception {
        Packet chatsResp = alice.sendAndReceive(new Packet(PacketType.GET_CHATS, aliceSession, "{}"));
        Map<String, Object> chatsBody = MAPPER.readValue(chatsResp.getPayload(), MAP_TYPE);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> chats = (List<Map<String, Object>>) chatsBody.get("chats");
        int chatId = ((Number) chats.get(0).get("chatId")).intValue();

        String payload = MAPPER.writeValueAsString(Map.of("chatId", chatId, "limit", 50));
        Packet resp = alice.sendAndReceive(new Packet(PacketType.GET_HISTORY, aliceSession, payload));
        assertTrue(alice.isOk(resp));
        Map<String, Object> body = MAPPER.readValue(resp.getPayload(), MAP_TYPE);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> messages = (List<Map<String, Object>>) body.get("messages");
        assertFalse(messages.isEmpty());

        byte[] content = Base64.getDecoder().decode((String) messages.get(0).get("content"));
        assertEquals("Привіт, Бобе!", new String(content, StandardCharsets.UTF_8));
    }

    @Test @Order(9)
    void wrongPasswordReturnsError() throws Exception {
        ChatClient stranger = new ChatClient("localhost", testPort);
        stranger.connect();
        String payload = MAPPER.writeValueAsString(Map.of("nickname", "alice", "password", "wrong"));
        Packet resp = stranger.sendAndReceive(new Packet(PacketType.LOGIN, Packet.NO_SESSION, payload));
        assertFalse(stranger.isOk(resp));
        assertEquals(PacketType.ERROR, resp.getType());
        stranger.disconnect();
    }

    @Test @Order(10)
    void logoutAlice() throws Exception {
        Packet resp = alice.sendAndReceive(new Packet(PacketType.LOGOUT, aliceSession, "{}"));
        assertTrue(alice.isOk(resp));
    }
}
