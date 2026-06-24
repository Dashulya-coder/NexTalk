package com.nextalk.client;

import com.nextalk.protocol.Packet;
import com.nextalk.protocol.PacketParser;
import com.nextalk.protocol.PacketReader;
import com.nextalk.protocol.PacketType;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.Socket;
import java.util.Set;
import java.util.concurrent.BlockingQueue;

public class IncomingListener implements Runnable {

    private static final Set<PacketType> PUSH_TYPES = Set.of(
            PacketType.PUSH_MSG,
            PacketType.PUSH_STATUS,
            PacketType.PUSH_USER_STATUS
    );

    private final Socket socket;
    private final PacketParser parser;
    private final BlockingQueue<Packet> responseQueue;
    private final PacketDispatcher pushDispatcher;
    private final ChatClient client;

    IncomingListener(Socket socket, PacketParser parser, BlockingQueue<Packet> responseQueue,
                     PacketDispatcher pushDispatcher, ChatClient client) {
        this.socket = socket;
        this.parser = parser;
        this.responseQueue = responseQueue;
        this.pushDispatcher = pushDispatcher;
        this.client = client;
    }

    @Override
    public void run() {
        try {
            DataInputStream in = new DataInputStream(socket.getInputStream());
            while (!socket.isClosed()) {
                byte[] raw = PacketReader.readPacket(in);
                Packet packet;
                try { packet = parser.parse(raw); }
                catch (Exception e) { System.err.println("[Client] parse error: " + e.getMessage()); continue; }
                if (PUSH_TYPES.contains(packet.getType())) {
                    pushDispatcher.dispatch(packet);
                } else {
                    responseQueue.put(packet);
                }
            }
        } catch (EOFException e) {
            System.out.println("[Client] server disconnected");
        } catch (IOException e) {
            if (!socket.isClosed()) {
                System.err.println("[Client] read error: " + e.getMessage());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            client.onDisconnect();
        }
    }
}
