package com.nextalk.db;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

public class DatabaseManager implements AutoCloseable {

    private final BlockingQueue<Connection> pool;
    private final String url;
    private final String user;
    private final String password;

    public DatabaseManager(String url, String user, String password, int poolSize) throws SQLException {
        this.url = url;
        this.user = user;
        this.password = password;
        this.pool = new ArrayBlockingQueue<>(poolSize);
        for (int i = 0; i < poolSize; i++) {
            pool.add(DriverManager.getConnection(url, user, password));
        }
        initSchema();
    }

    public static DatabaseManager fromProperties() throws SQLException, IOException {
        Properties props = new Properties();
        try (InputStream in = DatabaseManager.class
                .getClassLoader().getResourceAsStream("db.properties")) {
            if (in == null) throw new IOException("db.properties not found in classpath");
            props.load(in);
        }
        return new DatabaseManager(
                props.getProperty("db.url"),
                props.getProperty("db.user"),
                props.getProperty("db.password"),
                Integer.parseInt(props.getProperty("db.pool.size", "5"))
        );
    }

    public Connection acquire() throws SQLException {
        try {
            return pool.take();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException("Interrupted while waiting for DB connection");
        }
    }

    public void release(Connection conn) {
        if (conn != null) pool.offer(conn);
    }

    private void initSchema() throws SQLException {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("schema.sql")) {
            if (in == null) throw new SQLException("schema.sql not found in classpath");
            String sql = new String(in.readAllBytes());
            Connection conn = acquire();
            try (Statement st = conn.createStatement()) {
                st.execute(sql);
            } finally {
                release(conn);
            }
        } catch (IOException e) {
            throw new SQLException("Failed to read schema.sql", e);
        }
    }

    @Override
    public void close() {
        for (Connection conn : pool) {
            try { conn.close(); } catch (SQLException ignored) {}
        }
    }
}
