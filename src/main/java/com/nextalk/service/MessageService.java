package com.nextalk.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextalk.db.ChatRepository;
import com.nextalk.db.MessageRepository;
import com.nextalk.db.UserRepository;
import com.nextalk.model.*;
import com.nextalk.protocol.Packet;
import com.nextalk.protocol.PacketBuilder;
import com.nextalk.protocol.PacketType;
import com.nextalk.server.SessionManager;

import java.util.*;

public class MessageService {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final MessageRepository msgRepo;
    private final ChatRepository chatRepo;
    private final UserRepository userRepo;
    private final SessionManager sessions;
    private final PacketBuilder builder;

    public MessageService(MessageRepository msgRepo, ChatRepository chatRepo,
                          UserRepository userRepo, SessionManager sessions,
                          PacketBuilder builder) {
        this.msgRepo = msgRepo;
        this.chatRepo = chatRepo;
        this.userRepo = userRepo;
        this.sessions = sessions;
        this.builder = builder;
    }

    public int send(int senderId, int recipientId, byte[] content) {
        Chat chat = chatRepo.findOrCreate(senderId, recipientId);
        Message msg = new Message(chat.getId(), senderId, content);
        msgRepo.create(msg);

        if (sessions.isOnline(recipientId)) {
            pushMsg(msg, chat.getId(), recipientId);
        }

        return msg.getId();
    }

    private void pushMsg(Message msg, int chatId, int recipientId) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("messageId", msg.getId());
            body.put("chatId", chatId);
            body.put("senderId", msg.getSenderId());
            body.put("content", Base64.getEncoder().encodeToString(msg.getContent()));
            body.put("sentAt", msg.getSentAt().toString());
            Packet push = new Packet(PacketType.PUSH_MSG, Packet.NO_SESSION, MAPPER.writeValueAsString(body));
            sessions.deliver(recipientId, builder.build(push));
            msgRepo.updateStatus(msg.getId(), MessageStatus.DELIVERED);
            pushStatus(msg.getId(), msg.getSenderId(), MessageStatus.DELIVERED);
        } catch (Exception e) {
            System.err.println("[MessageService] push failed: " + e.getMessage());
        }
    }

    private void pushStatus(int messageId, int senderId, MessageStatus status) {
        try {
            Map<String, Object> body = Map.of("messageId", messageId, "status", status.name());
            Packet push = new Packet(PacketType.PUSH_STATUS, Packet.NO_SESSION, MAPPER.writeValueAsString(body));
            sessions.deliver(senderId, builder.build(push));
        } catch (Exception e) {
            System.err.println("[MessageService] status push failed: " + e.getMessage());
        }
    }

    public List<Map<String, Object>> getHistory(int chatId, int requesterId, int limit) {
        List<Message> msgs = msgRepo.findByChatId(chatId, limit);

        int readCount = msgRepo.markRead(chatId, requesterId);
        if (readCount > 0) {
            for (Message msg : msgs) {
                if (msg.getSenderId() != requesterId) {
                    pushStatus(msg.getId(), msg.getSenderId(), MessageStatus.READ);
                }
            }
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (Message msg : msgs) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", msg.getId());
            entry.put("senderId", msg.getSenderId());
            entry.put("content", Base64.getEncoder().encodeToString(msg.getContent()));
            entry.put("status", msg.getStatus().name());
            entry.put("sentAt", msg.getSentAt().toString());
            result.add(entry);
        }
        return result;
    }

    public List<Map<String, Object>> getChats(int userId) {
        List<Chat> chats = chatRepo.findByUserId(userId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Chat chat : chats) {
            int partnerId = chat.getOtherUserId(userId);
            User partner = userRepo.findById(partnerId).orElse(null);
            if (partner == null) continue;
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("chatId", chat.getId());
            entry.put("partnerId", partnerId);
            entry.put("partnerNickname", partner.getNickname());
            entry.put("online", sessions.isOnline(partnerId));
            entry.put("unread", msgRepo.countUnread(chat.getId(), userId));
            result.add(entry);
        }
        return result;
    }

    public void deleteMessage(int messageId, int requesterId, boolean isAdmin) {
        boolean deleted = isAdmin
                ? msgRepo.deleteById(messageId)
                : msgRepo.deleteByIdAndSender(messageId, requesterId);
        if (!deleted) {
            throw new ServiceException(isAdmin ? "Message not found" : "Not authorized to delete this message");
        }
    }

    public void updateStatus(int messageId, MessageStatus status) {
        msgRepo.updateStatus(messageId, status);
    }
}
