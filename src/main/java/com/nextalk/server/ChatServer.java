package com.nextalk.server;

import com.nextalk.crypto.AesService;
import com.nextalk.db.*;
import com.nextalk.protocol.PacketBuilder;
import com.nextalk.protocol.PacketParser;
import com.nextalk.service.AuthService;
import com.nextalk.service.MessageService;
import com.nextalk.service.UserService;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class ChatServer {

    public static final int PORT = 8080;
    public static final byte[] AES_KEY =
            "NexTalkServer-AES256Key-32bytes!".getBytes(StandardCharsets.UTF_8);

    private final int port;
    private final PacketBuilder builder;
    private final PacketParser parser;
    private final SessionManager sessions;
    private final RequestDispatcher dispatcher;

    private volatile boolean running = false;
    private ServerSocket serverSocket;
    private ExecutorService clientPool;
    private Thread acceptThread;

    public ChatServer(DatabaseManager db) {
        this(db, PORT);
    }

    public ChatServer(DatabaseManager db, int port) {
        this.port = port;
        AesService aes = new AesService(AES_KEY);
        this.builder   = new PacketBuilder(aes);
        this.parser    = new PacketParser(aes);
        this.sessions  = new SessionManager();

        UserRepository    userRepo = new UserRepository(db);
        MessageRepository msgRepo  = new MessageRepository(db);
        ChatRepository    chatRepo = new ChatRepository(db);

        AuthService    authService    = new AuthService(userRepo, sessions);
        MessageService messageService = new MessageService(msgRepo, chatRepo, userRepo, sessions, builder);
        UserService    userService    = new UserService(userRepo, msgRepo, sessions);

        this.dispatcher = new RequestDispatcher(authService, messageService, userService, sessions);
    }

    public void start() throws IOException {
        serverSocket = new ServerSocket();
        serverSocket.setReuseAddress(true);
        serverSocket.bind(new InetSocketAddress(port));
        clientPool   = Executors.newCachedThreadPool();
        running      = true;
        acceptThread = new Thread(this::acceptLoop, "accept-thread");
        acceptThread.setDaemon(true);
        acceptThread.start();
        System.out.println("[Server] listening on port " + port);
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket client = serverSocket.accept();
                ClientHandler handler = new ClientHandler(client, builder, parser, dispatcher, sessions);
                clientPool.submit(handler);
            } catch (IOException e) {
                if (running) System.err.println("[Server] accept error: " + e.getMessage());
            }
        }
    }

    public void stop() {
        running = false;
        try { if (serverSocket != null) serverSocket.close(); } catch (IOException ignored) {}
        if (clientPool != null) {
            clientPool.shutdownNow();
            try { clientPool.awaitTermination(2, TimeUnit.SECONDS); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        System.out.println("[Server] stopped");
    }

    public static void main(String[] args) throws Exception {
        DatabaseManager db = DatabaseManager.fromProperties();
        ChatServer server = new ChatServer(db);
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        Thread.currentThread().join();
    }
}
