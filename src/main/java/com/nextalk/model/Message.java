package com.nextalk.model;

import java.sql.Timestamp;

public class Message {

    private Integer id;
    private int chatId;
    private int senderId;
    private byte[] content;
    private MessageStatus status;
    private Timestamp sentAt;
    private Timestamp deliveredAt;
    private Timestamp readAt;

    public Message(int chatId, int senderId, byte[] content) {
        this.chatId = chatId;
        this.senderId = senderId;
        this.content = content;
        this.status = MessageStatus.SENT;
    }

    public Integer getId()              { return id; }
    public void setId(Integer id)       { this.id = id; }

    public int getChatId()              { return chatId; }
    public int getSenderId()            { return senderId; }

    public byte[] getContent()          { return content; }

    public MessageStatus getStatus()            { return status; }
    public void setStatus(MessageStatus s)      { this.status = s; }

    public Timestamp getSentAt()                { return sentAt; }
    public void setSentAt(Timestamp t)          { this.sentAt = t; }

    public Timestamp getDeliveredAt()           { return deliveredAt; }
    public void setDeliveredAt(Timestamp t)     { this.deliveredAt = t; }

    public Timestamp getReadAt()                { return readAt; }
    public void setReadAt(Timestamp t)          { this.readAt = t; }

    @Override
    public String toString() {
        return "Message{id=" + id + ", chatId=" + chatId + ", sender=" + senderId + ", status=" + status + "}";
    }
}
