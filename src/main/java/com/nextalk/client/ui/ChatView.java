package com.nextalk.client.ui;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextalk.client.ChatClient;
import com.nextalk.client.PacketDispatcher;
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

import java.nio.charset.StandardCharsets;
import java.util.*;

public class ChatView {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final ChatClient client;
    private final long sessionId;
    private final int userId;
    private final String nickname;
    private final boolean isAdmin;

    private VBox chatListBox;
    private VBox messageBox;
    private ScrollPane messageScroll;
    private TextField messageInput;
    private Label partnerLabel;
    private Circle partnerStatusDot;

    private int currentChatId    = -1;
    private int currentPartnerId = -1;
    private final List<Map<String, Object>> chats = new ArrayList<>();

    public ChatView(ChatClient client, long sessionId, int userId, String nickname, String role) {
        this.client    = client;
        this.sessionId = sessionId;
        this.userId    = userId;
        this.nickname  = nickname;
        this.isAdmin   = "ADMIN".equals(role);
    }

    public Scene buildScene() {
        BorderPane root = new BorderPane();
        root.setLeft(buildSidebar());
        root.setCenter(buildChatArea());

        Scene scene = new Scene(root, 900, 620);
        scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());

        client.setOnDisconnect(() -> Platform.runLater(MainApp::showLogin));
        registerPushListeners();
        loadChats();

        return scene;
    }

    private VBox buildSidebar() {
        VBox sidebar = new VBox();
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(280);

        HBox header = new HBox(8);
        header.getStyleClass().add("sidebar-header");
        header.setAlignment(Pos.CENTER_LEFT);

        Label userLabel = new Label(nickname);
        userLabel.getStyleClass().add("user-label");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button logoutBtn = new Button("⏻");
        logoutBtn.getStyleClass().add("icon-button");
        logoutBtn.setOnAction(e -> handleLogout());

        if (isAdmin) {
            Button adminBtn = new Button("⚙");
            adminBtn.getStyleClass().add("icon-button");
            adminBtn.setOnAction(e -> new AdminView(client, sessionId).show());
            header.getChildren().addAll(userLabel, spacer, adminBtn, logoutBtn);
        } else {
            header.getChildren().addAll(userLabel, spacer, logoutBtn);
        }

        TextField searchField = new TextField();
        searchField.setPromptText("Пошук користувача...");
        searchField.getStyleClass().add("search-field");
        searchField.setOnAction(e -> {
            String q = searchField.getText().trim();
            if (q.isEmpty()) loadChats();
            else searchUser(q);
        });
        HBox searchBox = new HBox(searchField);
        searchBox.setPadding(new Insets(8, 12, 8, 12));
        HBox.setHgrow(searchField, Priority.ALWAYS);

        chatListBox = new VBox();
        chatListBox.getStyleClass().add("chat-list");
        ScrollPane scroll = new ScrollPane(chatListBox);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("chat-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        sidebar.getChildren().addAll(header, searchBox, scroll);
        return sidebar;
    }

    private BorderPane buildChatArea() {
        BorderPane area = new BorderPane();
        area.getStyleClass().add("chat-area");

        HBox topBar = new HBox(8);
        topBar.getStyleClass().add("chat-top-bar");
        topBar.setAlignment(Pos.CENTER_LEFT);

        partnerStatusDot = new Circle(5);
        partnerStatusDot.setFill(Color.web("#45475a"));

        partnerLabel = new Label("Оберіть чат");
        partnerLabel.getStyleClass().add("partner-label");

        topBar.getChildren().addAll(partnerStatusDot, partnerLabel);

        messageBox = new VBox(8);
        messageBox.setPadding(new Insets(12));
        messageBox.getStyleClass().add("message-box");

        messageScroll = new ScrollPane(messageBox);
        messageScroll.setFitToWidth(true);
        messageScroll.getStyleClass().add("message-scroll");

        HBox inputBar = new HBox(8);
        inputBar.getStyleClass().add("input-bar");
        inputBar.setAlignment(Pos.CENTER);

        messageInput = new TextField();
        messageInput.setPromptText("Повідомлення...");
        messageInput.getStyleClass().add("message-input");
        messageInput.setOnAction(e -> handleSend());
        HBox.setHgrow(messageInput, Priority.ALWAYS);

        Button sendBtn = new Button("➤");
        sendBtn.getStyleClass().add("send-button");
        sendBtn.setOnAction(e -> handleSend());

        inputBar.getChildren().addAll(messageInput, sendBtn);

        area.setTop(topBar);
        area.setCenter(messageScroll);
        area.setBottom(inputBar);

        return area;
    }

    private void registerPushListeners() {
        client.getPushDispatcher().addListener(new PacketDispatcher.PushListener() {
            @Override
            public void onPushMsg(Packet packet) {
                try {
                    Map<String, Object> body = MAPPER.readValue(packet.getPayload(), MAP_TYPE);
                    int chatId  = ((Number) body.get("chatId")).intValue();
                    byte[] content = Base64.getDecoder().decode((String) body.get("content"));
                    String sentAt  = (String) body.get("sentAt");
                    Platform.runLater(() -> {
                        if (chatId == currentChatId) {
                            addBubble(false, new String(content, StandardCharsets.UTF_8), sentAt, "DELIVERED");
                            scrollToBottom();
                        } else {
                            incrementUnread(chatId);
                        }
                    });
                } catch (Exception e) {
                    System.err.println("[ChatView] push msg: " + e.getMessage());
                }
            }

            @Override public void onPushStatus(Packet packet) {}
            @Override public void onPushUserStatus(Packet packet) {}
        });
    }

    private void loadChats() {
        async(() -> {
            try {
                Packet resp = client.sendAndReceive(new Packet(PacketType.GET_CHATS, sessionId, "{}"));
                if (client.isOk(resp)) {
                    Map<String, Object> body = MAPPER.readValue(resp.getPayload(), MAP_TYPE);
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> list = (List<Map<String, Object>>) body.get("chats");
                    Platform.runLater(() -> {
                        chats.clear();
                        chats.addAll(list);
                        if (currentChatId == -2) {
                            for (Map<String, Object> c : chats) {
                                if (((Number) c.get("partnerId")).intValue() == currentPartnerId) {
                                    currentChatId = ((Number) c.get("chatId")).intValue();
                                    break;
                                }
                            }
                        }
                        renderChatList();
                    });
                }
            } catch (Exception e) {
                System.err.println("[ChatView] loadChats: " + e.getMessage());
            }
        });
    }

    private void renderChatList() {
        chatListBox.getChildren().clear();
        for (Map<String, Object> chat : chats) {
            chatListBox.getChildren().add(buildChatItem(chat));
        }
    }

    private HBox buildChatItem(Map<String, Object> chat) {
        int chatId       = ((Number) chat.get("chatId")).intValue();
        int partnerId    = ((Number) chat.get("partnerId")).intValue();
        String partnerNick = (String) chat.get("partnerNickname");
        boolean online   = Boolean.TRUE.equals(chat.get("online"));
        int unread       = ((Number) chat.get("unread")).intValue();

        HBox item = new HBox(8);
        item.getStyleClass().add("chat-item");
        item.setAlignment(Pos.CENTER_LEFT);
        item.setPadding(new Insets(10, 12, 10, 12));

        Circle dot = new Circle(5);
        dot.setFill(online ? Color.web("#a6e3a1") : Color.web("#45475a"));

        Label nameLabel = new Label(partnerNick);
        nameLabel.getStyleClass().add("chat-item-name");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        item.getChildren().addAll(dot, nameLabel, spacer);
        if (unread > 0) {
            Label badge = new Label(String.valueOf(unread));
            badge.getStyleClass().add("unread-badge");
            item.getChildren().add(badge);
        }

        item.setOnMouseClicked(e -> openChat(chatId, partnerId, partnerNick, online));
        return item;
    }

    private void openChat(int chatId, int partnerId, String partnerNick, boolean online) {
        currentChatId      = chatId;
        currentPartnerId   = partnerId;

        partnerLabel.setText(partnerNick);
        partnerStatusDot.setFill(online ? Color.web("#a6e3a1") : Color.web("#45475a"));
        messageBox.getChildren().clear();

        async(() -> {
            try {
                String payload = MAPPER.writeValueAsString(Map.of("chatId", chatId, "limit", 50));
                Packet resp = client.sendAndReceive(new Packet(PacketType.GET_HISTORY, sessionId, payload));
                if (client.isOk(resp)) {
                    Map<String, Object> body = MAPPER.readValue(resp.getPayload(), MAP_TYPE);
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> messages = (List<Map<String, Object>>) body.get("messages");
                    Platform.runLater(() -> {
                        messageBox.getChildren().clear();
                        for (Map<String, Object> msg : messages) {
                            boolean mine = ((Number) msg.get("senderId")).intValue() == userId;
                            byte[] content = Base64.getDecoder().decode((String) msg.get("content"));
                            addBubble(mine,
                                    new String(content, StandardCharsets.UTF_8),
                                    (String) msg.get("sentAt"),
                                    (String) msg.get("status"));
                        }
                        scrollToBottom();
                        clearUnread(chatId);
                    });
                }
            } catch (Exception e) {
                System.err.println("[ChatView] loadMessages: " + e.getMessage());
            }
        });
    }

    private void handleSend() {
        if (currentPartnerId < 0) return;
        String text = messageInput.getText().trim();
        if (text.isEmpty()) return;
        messageInput.clear();

        String encoded = Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
        addBubble(true, text, "щойно", "SENT");
        scrollToBottom();

        async(() -> {
            try {
                String payload = MAPPER.writeValueAsString(
                        Map.of("recipientId", currentPartnerId, "content", encoded));
                client.sendAndReceive(new Packet(PacketType.SEND_MSG, sessionId, payload));
                if (currentChatId == -2) loadChats();
            } catch (Exception e) {
                System.err.println("[ChatView] send: " + e.getMessage());
            }
        });
    }

    private void addBubble(boolean mine, String text, String time, String status) {
        Label bubble = new Label(text);
        bubble.setWrapText(true);
        bubble.setMaxWidth(420);
        bubble.getStyleClass().add(mine ? "bubble-mine" : "bubble-theirs");

        String t = time != null && time.length() >= 16 ? time.substring(11, 16) : time;
        String statusIcon = mine ? "  " + (switch (status) {
            case "DELIVERED" -> "✓✓";
            case "READ"      -> "✓✓";
            default          -> "✓";
        }) : "";
        Label timeLabel = new Label(t + statusIcon);
        timeLabel.getStyleClass().add("bubble-time");

        VBox box = new VBox(2, bubble, timeLabel);
        HBox row = new HBox(box);
        row.setPadding(new Insets(2, 8, 2, 8));
        row.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);

        messageBox.getChildren().add(row);
    }

    private void scrollToBottom() {
        Platform.runLater(() -> {
            messageScroll.layout();
            messageScroll.setVvalue(1.0);
        });
    }

    private void incrementUnread(int chatId) {
        for (Map<String, Object> chat : chats) {
            if (((Number) chat.get("chatId")).intValue() == chatId) {
                chat.put("unread", ((Number) chat.get("unread")).intValue() + 1);
                break;
            }
        }
        renderChatList();
    }

    private void clearUnread(int chatId) {
        for (Map<String, Object> chat : chats) {
            if (((Number) chat.get("chatId")).intValue() == chatId) {
                chat.put("unread", 0);
                break;
            }
        }
        renderChatList();
    }

    private void searchUser(String query) {
        async(() -> {
            try {
                String payload = MAPPER.writeValueAsString(Map.of("query", query));
                Packet resp = client.sendAndReceive(new Packet(PacketType.SEARCH_USER, sessionId, payload));
                if (client.isOk(resp)) {
                    Map<String, Object> body = MAPPER.readValue(resp.getPayload(), MAP_TYPE);
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> users = (List<Map<String, Object>>) body.get("users");
                    Platform.runLater(() -> renderSearchResults(users));
                }
            } catch (Exception e) {
                System.err.println("[ChatView] search: " + e.getMessage());
            }
        });
    }

    private void renderSearchResults(List<Map<String, Object>> users) {
        chatListBox.getChildren().clear();
        if (users.isEmpty()) {
            Label empty = new Label("Нікого не знайдено");
            empty.getStyleClass().add("empty-label");
            chatListBox.getChildren().add(empty);
            return;
        }
        for (Map<String, Object> user : users) {
            int uid        = ((Number) user.get("id")).intValue();
            String nick    = (String) user.get("nickname");
            boolean online = Boolean.TRUE.equals(user.get("online"));

            HBox item = new HBox(8);
            item.getStyleClass().add("chat-item");
            item.setAlignment(Pos.CENTER_LEFT);
            item.setPadding(new Insets(10, 12, 10, 12));

            Circle dot = new Circle(5);
            dot.setFill(online ? Color.web("#a6e3a1") : Color.web("#45475a"));

            Label nameLabel = new Label(nick);
            nameLabel.getStyleClass().add("chat-item-name");
            item.getChildren().addAll(dot, nameLabel);

            item.setOnMouseClicked(e -> {
                for (Map<String, Object> chat : chats) {
                    if (((Number) chat.get("partnerId")).intValue() == uid) {
                        openChat(((Number) chat.get("chatId")).intValue(), uid, nick, online);
                        return;
                    }
                }
                currentChatId      = -2;
                currentPartnerId   = uid;
                partnerLabel.setText(nick);
                partnerStatusDot.setFill(online ? Color.web("#a6e3a1") : Color.web("#45475a"));
                messageBox.getChildren().clear();
            });

            chatListBox.getChildren().add(item);
        }
    }

    private void handleLogout() {
        async(() -> {
            try {
                client.sendAndReceive(new Packet(PacketType.LOGOUT, sessionId, "{}"));
            } catch (Exception ignored) {}
            client.setOnDisconnect(null);
            client.disconnect();
            Platform.runLater(MainApp::showLogin);
        });
    }

    private void async(Runnable task) {
        new Thread(task).start();
    }
}
