package com.nextalk.client.ui;

import com.nextalk.client.ChatClient;
import javafx.application.Application;
import javafx.stage.Stage;

public class MainApp extends Application {

    private static Stage stage;
    private static ChatClient client;

    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;
        client = new ChatClient();
        stage.setTitle("NexTalk");
        stage.setResizable(true);
        showLogin();
        stage.show();
    }

    public static void showLogin() {
        stage.setScene(new LoginView(client).buildScene());
        stage.sizeToScene();
    }

    public static void showChat(long sessionId, int userId, String nickname, String role) {
        stage.setScene(new ChatView(client, sessionId, userId, nickname, role).buildScene());
        stage.sizeToScene();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
