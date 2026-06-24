package com.nextalk.db;

import com.nextalk.model.Chat;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ChatRepository {

    private final DatabaseManager db;

    public ChatRepository(DatabaseManager db) {
        this.db = db;
    }

    public Chat findOrCreate(int userA, int userB) {
        int u1 = Math.min(userA, userB);
        int u2 = Math.max(userA, userB);

        Optional<Chat> existing = findByUsers(u1, u2);
        if (existing.isPresent()) return existing.get();

        String sql = "INSERT INTO chats(user1_id, user2_id) VALUES (?,?) RETURNING id, created_at";
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, u1);
                ps.setInt(2, u2);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        Chat chat = new Chat(u1, u2);
                        chat.setId(rs.getInt("id"));
                        chat.setCreatedAt(rs.getTimestamp("created_at"));
                        return chat;
                    }
                }
            }
            throw new RuntimeException("Failed to create chat");
        } catch (SQLException e) {
            throw new RuntimeException("Failed to findOrCreate chat", e);
        } finally {
            db.release(conn);
        }
    }

    public Optional<Chat> findById(int id) {
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM chats WHERE id = ?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find chat by id: " + id, e);
        } finally {
            db.release(conn);
        }
    }

    public List<Chat> findByUserId(int userId) {
        String sql = "SELECT * FROM chats WHERE user1_id = ? OR user2_id = ? ORDER BY id";
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, userId);
                ps.setInt(2, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    List<Chat> result = new ArrayList<>();
                    while (rs.next()) result.add(map(rs));
                    return result;
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find chats for user: " + userId, e);
        } finally {
            db.release(conn);
        }
    }

    private Optional<Chat> findByUsers(int u1, int u2) {
        String sql = "SELECT * FROM chats WHERE user1_id = ? AND user2_id = ?";
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, u1);
                ps.setInt(2, u2);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find chat by users", e);
        } finally {
            db.release(conn);
        }
    }

    private Chat map(ResultSet rs) throws SQLException {
        Chat chat = new Chat(rs.getInt("user1_id"), rs.getInt("user2_id"));
        chat.setId(rs.getInt("id"));
        chat.setCreatedAt(rs.getTimestamp("created_at"));
        return chat;
    }
}
