package com.nextalk.client.ui;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextalk.client.ChatClient;
import com.nextalk.protocol.Packet;
import com.nextalk.protocol.PacketType;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.List;
import java.util.Map;

public class AdminView {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final ChatClient client;
    private final long sessionId;

    private Label totalUsersLabel;
    private Label onlineUsersLabel;
    private Label totalMsgsLabel;
    private VBox userListBox;

    public AdminView(ChatClient client, long sessionId) {
        this.client    = client;
        this.sessionId = sessionId;
    }

    public void show() {
        Stage stage = new Stage();
        stage.initModality(Modality.NONE);
        stage.setTitle("NexTalk — Адміністратор");
        stage.setScene(buildScene());
        stage.setWidth(680);
        stage.setHeight(520);
        stage.show();
        loadStats();
        loadUsers();
    }

    private Scene buildScene() {
        BorderPane root = new BorderPane();
        root.getStyleClass().add("chat-area");

        root.setTop(buildStatsBar());
        root.setCenter(buildUserList());

        Scene scene = new Scene(root);
        scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
        return scene;
    }

    private HBox buildStatsBar() {
        HBox bar = new HBox(32);
        bar.getStyleClass().add("chat-top-bar");
        bar.setAlignment(Pos.CENTER_LEFT);

        totalUsersLabel  = new Label("Користувачі: —");
        onlineUsersLabel = new Label("Онлайн: —");
        totalMsgsLabel   = new Label("Повідомлень: —");

        for (Label l : new Label[]{totalUsersLabel, onlineUsersLabel, totalMsgsLabel}) {
            l.getStyleClass().add("partner-label");
        }

        Button refreshBtn = new Button("↻");
        refreshBtn.getStyleClass().add("icon-button");
        refreshBtn.setOnAction(e -> { loadStats(); loadUsers(); });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        bar.getChildren().addAll(totalUsersLabel, onlineUsersLabel, totalMsgsLabel, spacer, refreshBtn);
        return bar;
    }

    private ScrollPane buildUserList() {
        userListBox = new VBox();
        userListBox.getStyleClass().add("chat-list");

        ScrollPane scroll = new ScrollPane(userListBox);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("chat-scroll");
        return scroll;
    }

    private void loadStats() {
        async(() -> {
            try {
                Packet resp = client.sendAndReceive(new Packet(PacketType.ADMIN_STATS, sessionId, "{}"));
                if (client.isOk(resp)) {
                    Map<String, Object> body = MAPPER.readValue(resp.getPayload(), MAP_TYPE);
                    int total   = ((Number) body.get("totalUsers")).intValue();
                    int online  = ((Number) body.get("onlineUsers")).intValue();
                    int msgs    = ((Number) body.get("totalMessages")).intValue();
                    Platform.runLater(() -> {
                        totalUsersLabel.setText("Користувачі: " + total);
                        onlineUsersLabel.setText("Онлайн: " + online);
                        totalMsgsLabel.setText("Повідомлень: " + msgs);
                    });
                }
            } catch (Exception e) {
                System.err.println("[AdminView] loadStats: " + e.getMessage());
            }
        });
    }

    private void loadUsers() {
        async(() -> {
            try {
                Packet resp = client.sendAndReceive(new Packet(PacketType.ADMIN_GET_USERS, sessionId, "{}"));
                if (client.isOk(resp)) {
                    Map<String, Object> body = MAPPER.readValue(resp.getPayload(), MAP_TYPE);
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> users = (List<Map<String, Object>>) body.get("users");
                    Platform.runLater(() -> renderUsers(users));
                }
            } catch (Exception e) {
                System.err.println("[AdminView] loadUsers: " + e.getMessage());
            }
        });
    }

    private void renderUsers(List<Map<String, Object>> users) {
        userListBox.getChildren().clear();

        HBox header = new HBox();
        header.setPadding(new Insets(8, 12, 8, 12));
        header.setAlignment(Pos.CENTER_LEFT);
        header.setStyle("-fx-background-color: #313244;");
        for (String col : new String[]{"", "Нікнейм", "Email", "Роль", "Статус", ""}) {
            Label l = new Label(col);
            l.getStyleClass().add("chat-item-name");
            l.setStyle("-fx-font-weight: bold; -fx-font-size: 12px;");
            HBox.setHgrow(l, Priority.ALWAYS);
            header.getChildren().add(l);
        }
        userListBox.getChildren().add(header);

        for (Map<String, Object> user : users) {
            userListBox.getChildren().add(buildUserRow(user));
        }
    }

    private HBox buildUserRow(Map<String, Object> user) {
        int uid        = ((Number) user.get("id")).intValue();
        String nick    = (String) user.get("nickname");
        String email   = (String) user.get("email");
        String role    = (String) user.get("role");
        String status  = (String) user.get("status");
        boolean online = Boolean.TRUE.equals(user.get("online"));
        boolean blocked = "BLOCKED".equals(status);
        boolean isAdminUser = "ADMIN".equals(role);

        HBox row = new HBox(8);
        row.getStyleClass().add("chat-item");
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(10, 12, 10, 12));

        Circle dot = new Circle(5);
        dot.setFill(online ? Color.web("#a6e3a1") : Color.web("#45475a"));

        Label nickLabel   = styledLabel(nick);
        Label emailLabel  = styledLabel(email);
        Label roleLabel   = styledLabel(role);
        Label statusLabel = new Label(blocked ? "Заблокований" : "Активний");
        statusLabel.setStyle("-fx-text-fill: " + (blocked ? "#f38ba8" : "#a6e3a1") + "; -fx-font-size: 13px;");
        HBox.setHgrow(statusLabel, Priority.ALWAYS);

        for (Label l : new Label[]{nickLabel, emailLabel, roleLabel}) {
            HBox.setHgrow(l, Priority.ALWAYS);
        }

        row.getChildren().addAll(dot, nickLabel, emailLabel, roleLabel, statusLabel);

        if (!isAdminUser) {
            Button actionBtn = new Button(blocked ? "Розблокувати" : "Заблокувати");
            actionBtn.getStyleClass().add(blocked ? "primary-button" : "icon-button");
            actionBtn.setStyle(blocked ? "" : "-fx-text-fill: #f38ba8;");
            actionBtn.setOnAction(e -> toggleBlock(uid, blocked));
            row.getChildren().add(actionBtn);
        }

        return row;
    }

    private void toggleBlock(int userId, boolean currentlyBlocked) {
        async(() -> {
            try {
                String payload = MAPPER.writeValueAsString(Map.of("userId", userId));
                PacketType type = currentlyBlocked ? PacketType.ADMIN_UNBLOCK_USER : PacketType.ADMIN_BLOCK_USER;
                client.sendAndReceive(new Packet(type, sessionId, payload));
                loadUsers();
                loadStats();
            } catch (Exception e) {
                System.err.println("[AdminView] toggleBlock: " + e.getMessage());
            }
        });
    }

    private Label styledLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("chat-item-name");
        l.setStyle("-fx-font-size: 13px;");
        return l;
    }

    private void async(Runnable task) {
        new Thread(task).start();
    }
}
