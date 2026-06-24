package com.nextalk.server;

import com.nextalk.protocol.Packet;
import com.nextalk.protocol.PacketBuilder;
import com.nextalk.protocol.PacketParser;
import com.nextalk.protocol.PacketReader;

import java.io.*;
import java.net.Socket;

public class ClientHandler implements Runnable {

    private final Socket socket;
    private final PacketBuilder builder;
    private final PacketParser parser;
    private final RequestDispatcher dispatcher;
    private final SessionManager sessions;

    private volatile long sessionId = Packet.NO_SESSION;
    private volatile int userId = 0;
    private volatile boolean admin = false;
    private volatile DataOutputStream out;

    public ClientHandler(Socket socket, PacketBuilder builder, PacketParser parser,
                         RequestDispatcher dispatcher, SessionManager sessions) {
        this.socket = socket;
        this.builder = builder;
        this.parser = parser;
        this.dispatcher = dispatcher;
        this.sessions = sessions;
    }

    @Override
    public void run() {
        String addr = socket.getRemoteSocketAddress().toString();
        System.out.println("[Server] connected: " + addr);
        try (socket) {
            DataInputStream in = new DataInputStream(socket.getInputStream());
            this.out = new DataOutputStream(socket.getOutputStream());
            while (true) {
                byte[] raw = PacketReader.readPacket(in);
                Packet request = parser.parse(raw);
                Packet response = dispatcher.dispatch(request, this);
                send(builder.build(response));
            }
        } catch (EOFException e) {
            System.out.println("[Server] disconnected: " + addr);
        } catch (IOException e) {
            System.out.println("[Server] connection lost " + addr + ": " + e.getMessage());
        } catch (Exception e) {
            System.err.println("[Server] error " + addr + ": " + e.getMessage());
        } finally {
            this.out = null;
            if (sessionId != Packet.NO_SESSION) sessions.remove(sessionId);
        }
    }

    public synchronized void send(byte[] raw) throws IOException {
        DataOutputStream o = this.out;
        if (o != null) {
            o.write(raw);
            o.flush();
        }
    }

    public void forceClose() {
        try { socket.close(); } catch (IOException ignored) {}
    }

    public void setSession(long sessionId, int userId, boolean admin) {
        this.sessionId = sessionId;
        this.userId = userId;
        this.admin = admin;
    }

    public void clearSession() {
        this.sessionId = Packet.NO_SESSION;
        this.userId = 0;
        this.admin = false;
    }

    public long getSessionId() { return sessionId; }
    public int getUserId()     { return userId; }
    public boolean isAdmin()   { return admin; }
}
