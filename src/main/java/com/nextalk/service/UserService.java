package com.nextalk.service;

import com.nextalk.db.MessageRepository;
import com.nextalk.db.UserRepository;
import com.nextalk.model.User;
import com.nextalk.model.UserStatus;
import com.nextalk.server.SessionManager;

import java.util.List;
import java.util.Map;

public class UserService {

    private final UserRepository userRepo;
    private final MessageRepository msgRepo;
    private final SessionManager sessions;

    public UserService(UserRepository userRepo, MessageRepository msgRepo, SessionManager sessions) {
        this.userRepo = userRepo;
        this.msgRepo = msgRepo;
        this.sessions = sessions;
    }

    public List<User> searchByNickname(String query) {
        return userRepo.findAll().stream()
                .filter(u -> u.getNickname().toLowerCase().contains(query.toLowerCase()))
                .toList();
    }

    public List<User> getAllUsers() {
        return userRepo.findAll();
    }

    public void blockUser(int userId) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ServiceException("User not found"));
        if (user.isAdmin()) throw new ServiceException("Cannot block an admin");
        userRepo.updateStatus(userId, UserStatus.BLOCKED);
        sessions.removeByUserId(userId);
    }

    public void unblockUser(int userId) {
        userRepo.findById(userId).orElseThrow(() -> new ServiceException("User not found"));
        userRepo.updateStatus(userId, UserStatus.ACTIVE);
    }

    public Map<String, Object> getStats() {
        return Map.of(
                "totalUsers", userRepo.countAll(),
                "onlineUsers", sessions.countOnline(),
                "totalMessages", msgRepo.countAll()
        );
    }
}
