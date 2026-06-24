package com.nextalk.model;

import java.sql.Timestamp;

public class User {

    private Integer id;
    private String nickname;
    private String email;
    private String passwordHash;
    private UserRole role;
    private UserStatus status;
    private Timestamp createdAt;

    public User(String nickname, String email, String passwordHash) {
        this.nickname = nickname;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = UserRole.USER;
        this.status = UserStatus.ACTIVE;
    }

    public Integer getId()            { return id; }
    public void setId(Integer id)     { this.id = id; }

    public String getNickname()                 { return nickname; }
    public String getEmail()                    { return email; }
    public String getPasswordHash()             { return passwordHash; }

    public UserRole getRole()                   { return role; }
    public void setRole(UserRole role)          { this.role = role; }

    public UserStatus getStatus()               { return status; }
    public void setStatus(UserStatus status)    { this.status = status; }

    public Timestamp getCreatedAt()             { return createdAt; }
    public void setCreatedAt(Timestamp t)       { this.createdAt = t; }

    public boolean isBlocked() { return status == UserStatus.BLOCKED; }
    public boolean isAdmin()   { return role == UserRole.ADMIN; }

    @Override
    public String toString() {
        return "User{id=" + id + ", nickname='" + nickname + "', role=" + role + ", status=" + status + "}";
    }
}
