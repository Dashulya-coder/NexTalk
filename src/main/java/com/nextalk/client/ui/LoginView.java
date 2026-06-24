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

import java.util.Map;

public class LoginView {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final ChatClient client;
    private boolean registerMode = false;

    private TextField nicknameField;
    private PasswordField passwordField;
    private TextField emailField;
    private Label messageLabel;
    private Button actionButton;
    private Hyperlink switchLink;

    public LoginView(ChatClient client) {
        this.client = client;
    }

    public Scene buildScene() {
        VBox root = new VBox(16);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(48));
        root.setPrefWidth(360);
        root.getStyleClass().add("login-root");

        Label title = new Label("NexTalk");
        title.getStyleClass().add("login-title");

        nicknameField = new TextField();
        nicknameField.setPromptText("Нікнейм");
        nicknameField.getStyleClass().add("input-field");

        emailField = new TextField();
        emailField.setPromptText("Email");
        emailField.getStyleClass().add("input-field");
        emailField.setVisible(false);
        emailField.setManaged(false);

        passwordField = new PasswordField();
        passwordField.setPromptText("Пароль");
        passwordField.getStyleClass().add("input-field");
        passwordField.setOnAction(e -> handleAction());

        actionButton = new Button("Увійти");
        actionButton.getStyleClass().add("primary-button");
        actionButton.setMaxWidth(Double.MAX_VALUE);
        actionButton.setOnAction(e -> handleAction());

        messageLabel = new Label();
        messageLabel.getStyleClass().add("message-label");

        switchLink = new Hyperlink("Немає акаунту? Зареєструватись");
        switchLink.getStyleClass().add("switch-link");
        switchLink.setOnAction(e -> toggleMode());

        root.getChildren().addAll(title, nicknameField, emailField, passwordField,
                actionButton, messageLabel, switchLink);

        Scene scene = new Scene(root);
        scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
        return scene;
    }

    private void toggleMode() {
        registerMode = !registerMode;
        emailField.setVisible(registerMode);
        emailField.setManaged(registerMode);
        actionButton.setText(registerMode ? "Зареєструватись" : "Увійти");
        switchLink.setText(registerMode ? "Вже є акаунт? Увійти" : "Немає акаунту? Зареєструватись");
        messageLabel.setText("");
    }

    private void handleAction() {
        String nickname = nicknameField.getText().trim();
        String password = passwordField.getText();
        String email    = emailField.getText().trim();

        if (nickname.isEmpty() || password.isEmpty()) {
            messageLabel.setText("Заповніть всі поля");
            return;
        }
        if (registerMode && email.isEmpty()) {
            messageLabel.setText("Введіть email");
            return;
        }

        actionButton.setDisable(true);
        messageLabel.setText("З'єднання...");

        new Thread(() -> {
            try {
                if (!client.isConnected()) client.connect();

                Map<String, String> bodyMap = registerMode
                        ? Map.of("nickname", nickname, "email", email, "password", password)
                        : Map.of("nickname", nickname, "password", password);

                PacketType type = registerMode ? PacketType.REGISTER : PacketType.LOGIN;
                Packet request = new Packet(type, Packet.NO_SESSION, MAPPER.writeValueAsString(bodyMap));
                Packet response = client.sendAndReceive(request);
                Map<String, Object> body = MAPPER.readValue(response.getPayload(), MAP_TYPE);

                if (client.isOk(response)) {
                    if (registerMode) {
                        Platform.runLater(() -> {
                            messageLabel.setText("Акаунт створено! Тепер увійдіть.");
                            toggleMode();
                            actionButton.setDisable(false);
                        });
                    } else {
                        long sessionId = ((Number) body.get("sessionId")).longValue();
                        int userId     = ((Number) body.get("userId")).intValue();
                        String nick    = (String) body.get("nickname");
                        String role    = (String) body.getOrDefault("role", "USER");
                        client.setSessionId(sessionId);
                        Platform.runLater(() -> MainApp.showChat(sessionId, userId, nick, role));
                    }
                } else {
                    String error = (String) body.getOrDefault("error", "Помилка");
                    Platform.runLater(() -> {
                        messageLabel.setText(error);
                        actionButton.setDisable(false);
                    });
                }
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    messageLabel.setText("Помилка з'єднання: " + ex.getMessage());
                    actionButton.setDisable(false);
                });
            }
        }).start();
    }
}
