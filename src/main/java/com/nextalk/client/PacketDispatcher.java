package com.nextalk.client;

import com.nextalk.protocol.Packet;
import com.nextalk.protocol.PacketType;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class PacketDispatcher {

    public interface PushListener {
        void onPushMsg(Packet packet);
        void onPushStatus(Packet packet);
        void onPushUserStatus(Packet packet);
    }

    private final List<PushListener> listeners = new CopyOnWriteArrayList<>();

    public void addListener(PushListener listener) {
        listeners.add(listener);
    }

    public void removeListener(PushListener listener) {
        listeners.remove(listener);
    }

    public void dispatch(Packet packet) {
        PacketType type = packet.getType();
        for (PushListener listener : listeners) {
            try {
                if (type == PacketType.PUSH_MSG)         listener.onPushMsg(packet);
                else if (type == PacketType.PUSH_STATUS)  listener.onPushStatus(packet);
                else if (type == PacketType.PUSH_USER_STATUS) listener.onPushUserStatus(packet);
            } catch (Exception e) {
                System.err.println("[PacketDispatcher] listener error: " + e.getMessage());
            }
        }
    }
}
