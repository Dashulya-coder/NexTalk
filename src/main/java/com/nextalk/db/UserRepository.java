package com.nextalk.db;

import com.nextalk.model.User;
import com.nextalk.model.UserRole;
import com.nextalk.model.UserStatus;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class UserRepository {

    private final DatabaseManager db;

    public UserRepository(DatabaseManager db) {
        this.db = db;
    }

    public User create(User user) {
        String sql = "INSERT INTO users(nickname, email, password_hash, role, status) VALUES (?,?,?,?,?)";
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, user.getNickname());
                ps.setString(2, user.getEmail());
                ps.setString(3, user.getPasswordHash());
                ps.setString(4, user.getRole().name());
                ps.setString(5, user.getStatus().name());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) user.setId(keys.getInt(1));
                }
            }
            return user;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to create user: " + user.getNickname(), e);
        } finally {
            db.release(conn);
        }
    }

    public Optional<User> findById(int id) {
        return queryOne("SELECT * FROM users WHERE id = ?", ps -> ps.setInt(1, id));
    }

    public Optional<User> findByNickname(String nickname) {
        return queryOne("SELECT * FROM users WHERE nickname = ?", ps -> ps.setString(1, nickname));
    }

    public Optional<User> findByEmail(String email) {
        return queryOne("SELECT * FROM users WHERE email = ?", ps -> ps.setString(1, email));
    }

    public List<User> findAll() {
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM users ORDER BY id");
                 ResultSet rs = ps.executeQuery()) {
                List<User> result = new ArrayList<>();
                while (rs.next()) result.add(map(rs));
                return result;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to fetch all users", e);
        } finally {
            db.release(conn);
        }
    }

    public boolean updateStatus(int userId, UserStatus status) {
        return update("UPDATE users SET status = ? WHERE id = ?",
                ps -> { ps.setString(1, status.name()); ps.setInt(2, userId); });
    }

    public boolean updateRole(int userId, UserRole role) {
        return update("UPDATE users SET role = ? WHERE id = ?",
                ps -> { ps.setString(1, role.name()); ps.setInt(2, userId); });
    }

    public int countAll() {
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM users");
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to count users", e);
        } finally {
            db.release(conn);
        }
    }

    private Optional<User> queryOne(String sql, SqlConsumer<PreparedStatement> setter) {
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setter.accept(ps);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Query failed: " + sql, e);
        } finally {
            db.release(conn);
        }
    }

    private boolean update(String sql, SqlConsumer<PreparedStatement> setter) {
        Connection conn = null;
        try {
            conn = db.acquire();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setter.accept(ps);
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Update failed: " + sql, e);
        } finally {
            db.release(conn);
        }
    }

    private User map(ResultSet rs) throws SQLException {
        User user = new User(
                rs.getString("nickname"),
                rs.getString("email"),
                rs.getString("password_hash"));
        user.setId(rs.getInt("id"));
        user.setRole(UserRole.fromString(rs.getString("role")));
        user.setStatus(UserStatus.fromString(rs.getString("status")));
        user.setCreatedAt(rs.getTimestamp("created_at"));
        return user;
    }

    @FunctionalInterface
    interface SqlConsumer<T> {
        void accept(T t) throws SQLException;
    }
}
