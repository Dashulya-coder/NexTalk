package com.nextalk.model;

import java.sql.Timestamp;

public class Chat {

    private Integer id;
    private int user1Id;
    private int user2Id;
    private Timestamp createdAt;

    public Chat(int userA, int userB) {
        this.user1Id = Math.min(userA, userB);
        this.user2Id = Math.max(userA, userB);
    }

    public Integer getId()          { return id; }
    public void setId(Integer id)   { this.id = id; }

    public int getUser1Id()         { return user1Id; }
    public int getUser2Id()         { return user2Id; }

    public Timestamp getCreatedAt()         { return createdAt; }
    public void setCreatedAt(Timestamp t)   { this.createdAt = t; }

    public int getOtherUserId(int myUserId) {
        return myUserId == user1Id ? user2Id : user1Id;
    }

    @Override
    public String toString() {
        return "Chat{id=" + id + ", user1=" + user1Id + ", user2=" + user2Id + "}";
    }
}
