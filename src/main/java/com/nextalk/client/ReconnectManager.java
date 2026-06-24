package com.nextalk.client;

import java.io.IOException;

public class ReconnectManager {

    private static final int MAX_ATTEMPTS = 5;
    private static final long BASE_DELAY_MS = 1000;

    private final ChatClient client;
    private volatile boolean active = false;
    private Thread reconnectThread;

    public ReconnectManager(ChatClient client) {
        this.client = client;
    }

    public void start() {
        active = true;
        reconnectThread = new Thread(this::watchLoop, "reconnect-manager");
        reconnectThread.setDaemon(true);
        reconnectThread.start();
    }

    public void stop() {
        active = false;
        if (reconnectThread != null) reconnectThread.interrupt();
    }

    private void watchLoop() {
        while (active) {
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            if (active && !client.isConnected()) {
                attemptReconnect();
            }
        }
    }

    private void attemptReconnect() {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            System.out.println("[Reconnect] attempt " + attempt + "/" + MAX_ATTEMPTS);
            try {
                client.connect();
                System.out.println("[Reconnect] connected");
                return;
            } catch (IOException e) {
                long delay = BASE_DELAY_MS * (1L << (attempt - 1));
                System.err.println("[Reconnect] failed, retrying in " + delay + "ms");
                try { Thread.sleep(delay); } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
        System.err.println("[Reconnect] gave up after " + MAX_ATTEMPTS + " attempts");
    }
}
