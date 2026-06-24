package com.nextalk.server;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextalk.model.MessageStatus;
import com.nextalk.model.User;
import com.nextalk.model.UserRole;
import com.nextalk.protocol.Packet;
import com.nextalk.protocol.PacketType;
import com.nextalk.service.AuthService;
import com.nextalk.service.MessageService;
import com.nextalk.service.ServiceException;
import com.nextalk.service.UserService;

import java.util.*;

public class RequestDispatcher {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final AuthService authService;
    private final MessageService messageService;
    private final UserService userService;
    private final SessionManager sessions;

    public RequestDispatcher(AuthService authService, MessageService messageService,
                             UserService userService, SessionManager sessions) {
        this.authService = authService;
        this.messageService = messageService;
        this.userService = userService;
        this.sessions = sessions;
    }

    public Packet dispatch(Packet request, ClientHandler handler) {
        try {
            return switch (request.getType()) {
                case REGISTER    -> handleRegister(request, handler);
                case LOGIN       -> handleLogin(request, handler);
                case LOGOUT      -> { requireAuth(request); yield handleLogout(request, handler); }
                case SEND_MSG    -> { requireAuth(request); yield handleSendMsg(request, handler); }
                case GET_HISTORY -> { requireAuth(request); yield handleGetHistory(request, handler); }
                case GET_CHATS   -> { requireAuth(request); yield handleGetChats(request, handler); }
                case SEARCH_USER -> { requireAuth(request); yield handleSearchUser(request); }
                case MSG_STATUS  -> { requireAuth(request); yield handleMsgStatus(request); }
                case DELETE_MSG  -> { requireAuth(request); yield handleDeleteMsg(request, handler); }
                case ADMIN_BLOCK_USER   -> { requireAdmin(request); yield handleAdminBlock(request, true); }
                case ADMIN_UNBLOCK_USER -> { requireAdmin(request); yield handleAdminBlock(request, false); }
                case ADMIN_GET_USERS    -> { requireAdmin(request); yield handleAdminGetUsers(request); }
                case ADMIN_STATS        -> { requireAdmin(request); yield handleAdminStats(request); }
                default -> error(request.getSessionId(), "Unsupported packet type");
            };
        } catch (ServiceException e) {
            return error(request.getSessionId(), e.getMessage());
        } catch (Exception e) {
            return error(request.getSessionId(), "Internal error: " + e.getMessage());
        }
    }

    private Packet handleRegister(Packet req, ClientHandler handler) throws Exception {
        Map<String, Object> b = json(req);
        String nickname = (String) b.get("nickname");
        String email    = (String) b.get("email");
        String password = (String) b.get("password");
        if (nickname == null || email == null || password == null) {
            throw new ServiceException("Missing required fields");
        }
        User user = authService.register(nickname, email, password);
        return ok(Packet.NO_SESSION, Map.of("userId", user.getId()));
    }

    private Packet handleLogin(Packet req, ClientHandler handler) throws Exception {
        Map<String, Object> b = json(req);
        String nickname = (String) b.get("nickname");
        String password = (String) b.get("password");
        if (nickname == null || password == null) throw new ServiceException("Missing required fields");
        AuthService.LoginResult r = authService.login(nickname, password, handler);
        handler.setSession(r.sessionId(), r.userId(), r.role() == UserRole.ADMIN);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("sessionId", r.sessionId());
        resp.put("userId", r.userId());
        resp.put("nickname", r.nickname());
        resp.put("role", r.role().name());
        return ok(r.sessionId(), resp);
    }

    private Packet handleLogout(Packet req, ClientHandler handler) throws Exception {
        authService.logout(req.getSessionId());
        handler.clearSession();
        return ok(Packet.NO_SESSION, Map.of());
    }

    private Packet handleSendMsg(Packet req, ClientHandler handler) throws Exception {
        Map<String, Object> b = json(req);
        int recipientId = intVal(b, "recipientId");
        byte[] content  = Base64.getDecoder().decode((String) b.get("content"));
        int messageId   = messageService.send(handler.getUserId(), recipientId, content);
        return ok(req.getSessionId(), Map.of("messageId", messageId));
    }

    private Packet handleGetHistory(Packet req, ClientHandler handler) throws Exception {
        Map<String, Object> b = json(req);
        int chatId = intVal(b, "chatId");
        int limit  = b.containsKey("limit") ? intVal(b, "limit") : 50;
        List<Map<String, Object>> messages = messageService.getHistory(chatId, handler.getUserId(), limit);
        return ok(req.getSessionId(), Map.of("messages", messages));
    }

    private Packet handleGetChats(Packet req, ClientHandler handler) throws Exception {
        List<Map<String, Object>> chats = messageService.getChats(handler.getUserId());
        return ok(req.getSessionId(), Map.of("chats", chats));
    }

    private Packet handleSearchUser(Packet req) throws Exception {
        Map<String, Object> b = json(req);
        String query = (String) b.get("query");
        if (query == null || query.isBlank()) throw new ServiceException("Query is required");
        List<User> users = userService.searchByNickname(query);
        List<Map<String, Object>> result = users.stream().map(u -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("nickname", u.getNickname());
            m.put("online", sessions.isOnline(u.getId()));
            return (Map<String, Object>) m;
        }).toList();
        return ok(req.getSessionId(), Map.of("users", result));
    }

    private Packet handleMsgStatus(Packet req) throws Exception {
        Map<String, Object> b = json(req);
        int messageId      = intVal(b, "messageId");
        MessageStatus status = MessageStatus.fromString((String) b.get("status"));
        messageService.updateStatus(messageId, status);
        return ok(req.getSessionId(), Map.of());
    }

    private Packet handleDeleteMsg(Packet req, ClientHandler handler) throws Exception {
        Map<String, Object> b = json(req);
        int messageId = intVal(b, "messageId");
        messageService.deleteMessage(messageId, handler.getUserId(), handler.isAdmin());
        return ok(req.getSessionId(), Map.of());
    }

    private Packet handleAdminBlock(Packet req, boolean block) throws Exception {
        int userId = intVal(json(req), "userId");
        if (block) userService.blockUser(userId);
        else       userService.unblockUser(userId);
        return ok(req.getSessionId(), Map.of());
    }

    private Packet handleAdminGetUsers(Packet req) throws Exception {
        List<User> users = userService.getAllUsers();
        List<Map<String, Object>> result = users.stream().map(u -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("nickname", u.getNickname());
            m.put("email", u.getEmail());
            m.put("role", u.getRole().name());
            m.put("status", u.getStatus().name());
            m.put("online", sessions.isOnline(u.getId()));
            return (Map<String, Object>) m;
        }).toList();
        return ok(req.getSessionId(), Map.of("users", result));
    }

    private Packet handleAdminStats(Packet req) throws Exception {
        return ok(req.getSessionId(), userService.getStats());
    }

    private void requireAuth(Packet req) {
        if (sessions.getBySession(req.getSessionId()) == null) {
            throw new ServiceException("Not authenticated");
        }
    }

    private void requireAdmin(Packet req) {
        ClientHandler h = sessions.getBySession(req.getSessionId());
        if (h == null) throw new ServiceException("Not authenticated");
        if (!h.isAdmin()) throw new ServiceException("Admin access required");
    }

    private static Packet ok(long sessionId, Map<String, ?> payload) throws Exception {
        return new Packet(PacketType.OK, sessionId, MAPPER.writeValueAsString(payload));
    }

    private static Packet error(long sessionId, String message) {
        try {
            return new Packet(PacketType.ERROR, sessionId,
                    MAPPER.writeValueAsString(Map.of("error", message)));
        } catch (Exception e) {
            return new Packet(PacketType.ERROR, sessionId, "{\"error\":\"" + message + "\"}");
        }
    }

    private Map<String, Object> json(Packet packet) throws Exception {
        return MAPPER.readValue(packet.getPayload(), MAP_TYPE);
    }

    private static int intVal(Map<String, Object> map, String key) {
        return ((Number) map.get(key)).intValue();
    }
}
