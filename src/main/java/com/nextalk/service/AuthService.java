package com.nextalk.service;

import com.nextalk.crypto.HashService;
import com.nextalk.db.UserRepository;
import com.nextalk.model.User;
import com.nextalk.model.UserRole;
import com.nextalk.server.ClientHandler;
import com.nextalk.server.SessionManager;

import java.security.SecureRandom;

public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepo;
    private final SessionManager sessions;

    public AuthService(UserRepository userRepo, SessionManager sessions) {
        this.userRepo = userRepo;
        this.sessions = sessions;
    }

    public User register(String nickname, String email, String password) {
        if (userRepo.findByNickname(nickname).isPresent()) {
            throw new ServiceException("Nickname already taken");
        }
        if (userRepo.findByEmail(email).isPresent()) {
            throw new ServiceException("Email already registered");
        }
        return userRepo.create(new User(nickname, email, HashService.hashPassword(password)));
    }

    public LoginResult login(String nickname, String password, ClientHandler handler) {
        User user = userRepo.findByNickname(nickname)
                .orElseThrow(() -> new ServiceException("User not found"));
        if (user.isBlocked()) throw new ServiceException("Account is blocked");
        if (!HashService.verifyPassword(password, user.getPasswordHash())) {
            throw new ServiceException("Invalid password");
        }
        long sessionId = RANDOM.nextLong() & Long.MAX_VALUE;
        sessions.register(sessionId, user.getId(), handler);
        return new LoginResult(sessionId, user.getId(), user.getNickname(), user.getRole());
    }

    public void logout(long sessionId) {
        sessions.remove(sessionId);
    }

    public record LoginResult(long sessionId, int userId, String nickname, UserRole role) {}
}
