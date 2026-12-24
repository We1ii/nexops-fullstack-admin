package com.nexops.ws;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexops.security.JwtTokenProvider;
import com.nexops.security.TokenSessionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URI;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@Slf4j
@Component
@RequiredArgsConstructor
public class NoticeWebSocketHandler extends TextWebSocketHandler {

    private final JwtTokenProvider jwtTokenProvider;
    private final TokenSessionService tokenSessionService;
    private final ObjectMapper objectMapper;

    private final Map<Long, Set<WebSocketSession>> userSessions = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String token = extractToken(session.getUri());
        if (!StringUtils.hasText(token)
                || !jwtTokenProvider.validate(token)
                || tokenSessionService.isBlacklisted(jwtTokenProvider.getJti(token))) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        Long userId = jwtTokenProvider.getUserId(token);
        if (userId == null) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        session.getAttributes().put("userId", userId);
        userSessions.computeIfAbsent(userId, k -> new CopyOnWriteArraySet<>()).add(session);
        log.debug("WebSocket connected for userId={}", userId);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Object uid = session.getAttributes().get("userId");
        if (uid instanceof Long) {
            Set<WebSocketSession> set = userSessions.get(uid);
            if (set != null) {
                set.remove(session);
            }
        }
    }

    public int getOnlineUserCount() {
        int count = 0;
        for (Set<WebSocketSession> sessions : userSessions.values()) {
            if (sessions != null && sessions.stream().anyMatch(WebSocketSession::isOpen)) {
                count++;
            }
        }
        return count;
    }

    public int getOnlineSessionCount() {
        int count = 0;
        for (Set<WebSocketSession> sessions : userSessions.values()) {
            if (sessions != null) {
                count += (int) sessions.stream().filter(WebSocketSession::isOpen).count();
            }
        }
        return count;
    }

    public void pushToUser(Long userId, Object payload) {
        if (userId == null) return;
        Set<WebSocketSession> sessions = userSessions.get(userId);
        if (sessions == null || sessions.isEmpty()) return;
        try {
            String json = objectMapper.writeValueAsString(payload);
            TextMessage msg = new TextMessage(json);
            for (WebSocketSession s : sessions) {
                if (s.isOpen()) {
                    s.sendMessage(msg);
                }
            }
        } catch (Exception e) {
            log.warn("Failed to push WS notice to userId={}: {}", userId, e.getMessage());
        }
    }

    private String extractToken(URI uri) {
        if (uri == null || uri.getQuery() == null) return null;
        for (String param : uri.getQuery().split("&")) {
            String[] kv = param.split("=", 2);
            if (kv.length == 2 && "token".equals(kv[0])) {
                return kv[1];
            }
        }
        return null;
    }
}
