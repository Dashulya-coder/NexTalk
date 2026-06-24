package com.nextalk.db;

import com.nextalk.model.Message;
import com.nextalk.model.MessageStatus;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class MessageRepository {

    private final DatabaseManager db;

    public MessageRepository(DatabaseManager db) {
        this.db = db;
    }

    public Message create(Message message) {
        String sql = "INSERT INTO messages(chat_id, sender_id, content, status) VALUES (?,?,?,?) RETURNING id, sent_at";
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, message.getChatId());
                ps.setInt(2, message.getSenderId());
                ps.setBytes(3, message.getContent());
                ps.setString(4, message.getStatus().name());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        message.setId(rs.getInt("id"));
                        message.setSentAt(rs.getTimestamp("sent_at"));
                    }
                }
            }
            return message;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to create message", e);
        } finally {
            db.release(conn);
        }
    }

    public List<Message> findByChatId(int chatId, int limit) {
        String sql = """
                SELECT * FROM (
                    SELECT * FROM messages WHERE chat_id = ? ORDER BY sent_at DESC LIMIT ?
                ) sub ORDER BY sent_at ASC
                """;
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, chatId);
                ps.setInt(2, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    List<Message> result = new ArrayList<>();
                    while (rs.next()) result.add(map(rs));
                    return result;
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to fetch messages for chat: " + chatId, e);
        } finally {
            db.release(conn);
        }
    }

    public boolean updateStatus(int messageId, MessageStatus status) {
        String timestampCol = switch (status) {
            case DELIVERED -> "delivered_at";
            case READ      -> "read_at";
            default        -> null;
        };

        String sql = timestampCol != null
                ? "UPDATE messages SET status = ?, " + timestampCol + " = NOW() WHERE id = ?"
                : "UPDATE messages SET status = ? WHERE id = ?";

        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, status.name());
                ps.setInt(2, messageId);
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update message status: " + messageId, e);
        } finally {
            db.release(conn);
        }
    }

    public int markDelivered(int chatId, int recipientId) {
        String sql = """
                UPDATE messages SET status = 'DELIVERED', delivered_at = NOW()
                WHERE chat_id = ? AND sender_id != ? AND status = 'SENT'
                """;
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, chatId);
                ps.setInt(2, recipientId);
                return ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to mark delivered in chat: " + chatId, e);
        } finally {
            db.release(conn);
        }
    }

    public int markRead(int chatId, int recipientId) {
        String sql = """
                UPDATE messages SET status = 'READ', read_at = NOW()
                WHERE chat_id = ? AND sender_id != ? AND status = 'DELIVERED'
                """;
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, chatId);
                ps.setInt(2, recipientId);
                return ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to mark read in chat: " + chatId, e);
        } finally {
            db.release(conn);
        }
    }

    public boolean deleteById(int messageId) {
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM messages WHERE id = ?")) {
                ps.setInt(1, messageId);
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to delete message: " + messageId, e);
        } finally {
            db.release(conn);
        }
    }

    public boolean deleteByIdAndSender(int messageId, int senderId) {
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM messages WHERE id = ? AND sender_id = ?")) {
                ps.setInt(1, messageId);
                ps.setInt(2, senderId);
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to delete message: " + messageId, e);
        } finally {
            db.release(conn);
        }
    }

    public int countUnread(int chatId, int recipientId) {
        String sql = "SELECT COUNT(*) FROM messages WHERE chat_id = ? AND sender_id != ? AND status != 'READ'";
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, chatId);
                ps.setInt(2, recipientId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to count unread in chat: " + chatId, e);
        } finally {
            db.release(conn);
        }
    }

    public int countAll() {
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM messages");
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to count messages", e);
        } finally {
            db.release(conn);
        }
    }

    private Message map(ResultSet rs) throws SQLException {
        Message msg = new Message(
                rs.getInt("chat_id"),
                rs.getInt("sender_id"),
                rs.getBytes("content"));
        msg.setId(rs.getInt("id"));
        msg.setStatus(MessageStatus.fromString(rs.getString("status")));
        msg.setSentAt(rs.getTimestamp("sent_at"));
        msg.setDeliveredAt(rs.getTimestamp("delivered_at"));
        msg.setReadAt(rs.getTimestamp("read_at"));
        return msg;
    }
}
