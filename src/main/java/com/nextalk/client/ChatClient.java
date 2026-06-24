package com.nextalk.client;

import com.nextalk.crypto.AesService;
import com.nextalk.protocol.Packet;
import com.nextalk.protocol.PacketBuilder;
import com.nextalk.protocol.PacketParser;
import com.nextalk.protocol.PacketType;

import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class ChatClient {

    public static final String DEFAULT_HOST = "localhost";
    public static final int DEFAULT_PORT = 8080;
    public static final byte[] AES_KEY =
            "NexTalkServer-AES256Key-32bytes!".getBytes(StandardCharsets.UTF_8);
    private static final int RESPONSE_TIMEOUT_SEC = 10;

    private final String host;
    private final int port;
    private final PacketBuilder builder;
    private final PacketParser parser;
    private final PacketDispatcher pushDispatcher;
    private final BlockingQueue<Packet> responseQueue = new LinkedBlockingQueue<>(1);

    private volatile Socket socket;
    private volatile DataOutputStream out;
    private volatile boolean connected = false;
    private volatile long sessionId = Packet.NO_SESSION;

    private volatile Runnable onDisconnectListener;
    private ReconnectManager reconnectManager;
    private Thread listenerThread;

    public ChatClient() {
        this(DEFAULT_HOST, DEFAULT_PORT);
    }

    public ChatClient(String host, int port) {
        this.host = host;
        this.port = port;
        AesService aes = new AesService(AES_KEY);
        this.builder = new PacketBuilder(aes);
        this.parser  = new PacketParser(aes);
        this.pushDispatcher = new PacketDispatcher();
    }

    public synchronized void connect() throws IOException {
        if (connected) return;
        socket = new Socket(host, port);
        out = new DataOutputStream(socket.getOutputStream());
        connected = true;
        listenerThread = new Thread(
                new IncomingListener(socket, parser, responseQueue, pushDispatcher, this),
                "incoming-listener");
        listenerThread.setDaemon(true);
        listenerThread.start();

        if (reconnectManager == null) {
            reconnectManager = new ReconnectManager(this);
            reconnectManager.start();
        }
    }

    public synchronized Packet sendAndReceive(Packet packet) throws IOException, InterruptedException {
        responseQueue.clear();
        byte[] raw;
        try { raw = builder.build(packet); } catch (Exception e) { throw new IOException("Packet build failed", e); }
        out.write(raw);
        out.flush();
        Packet response = responseQueue.poll(RESPONSE_TIMEOUT_SEC, TimeUnit.SECONDS);
        if (response == null) throw new IOException("Server response timeout");
        return response;
    }

    public synchronized void send(Packet packet) throws IOException {
        byte[] raw;
        try { raw = builder.build(packet); } catch (Exception e) { throw new IOException("Packet build failed", e); }
        out.write(raw);
        out.flush();
    }

    public void disconnect() {
        connected = false;
        sessionId = Packet.NO_SESSION;
        if (reconnectManager != null) {
            reconnectManager.stop();
            reconnectManager = null;
        }
        try { if (socket != null) socket.close(); } catch (IOException ignored) {}
    }

    void onDisconnect() {
        connected = false;
        Runnable listener = onDisconnectListener;
        if (listener != null) listener.run();
    }

    public void setOnDisconnect(Runnable listener) {
        this.onDisconnectListener = listener;
    }

    public boolean isConnected()              { return connected; }
    public long getSessionId()                { return sessionId; }
    public void setSessionId(long id)         { this.sessionId = id; }
    public PacketDispatcher getPushDispatcher() { return pushDispatcher; }

    public boolean isOk(Packet response) {
        return response != null && response.getType() == PacketType.OK;
    }
}
