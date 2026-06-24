package com.nextalk.server;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;

public class SessionManager {

    private final ConcurrentHashMap<Long, ClientHandler> bySession = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, ClientHandler> byUser   = new ConcurrentHashMap<>();

    public void register(long sessionId, int userId, ClientHandler handler) {
        bySession.put(sessionId, handler);
        byUser.put(userId, handler);
    }

    public void remove(long sessionId) {
        ClientHandler handler = bySession.remove(sessionId);
        if (handler != null) byUser.remove(handler.getUserId());
    }

    public void removeByUserId(int userId) {
        ClientHandler handler = byUser.remove(userId);
        if (handler != null) {
            bySession.remove(handler.getSessionId());
            handler.forceClose();
        }
    }

    public ClientHandler getBySession(long sessionId) {
        return bySession.get(sessionId);
    }

    public boolean isOnline(int userId) {
        return byUser.containsKey(userId);
    }

    public void deliver(int userId, byte[] rawPacket) {
        ClientHandler handler = byUser.get(userId);
        if (handler != null) {
            try {
                handler.send(rawPacket);
            } catch (IOException e) {
                byUser.remove(userId);
            }
        }
    }

    public int countOnline() {
        return byUser.size();
    }
}
