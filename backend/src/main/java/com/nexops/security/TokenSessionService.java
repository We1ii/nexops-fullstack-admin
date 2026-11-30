package com.nexops.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexops.service.CacheService;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
public class TokenSessionService {

    private static final String SESSION_PREFIX = "nexops:session:";
    private static final String BLACKLIST_PREFIX = "nexops:blacklist:";
    private static final String LOGIN_FAIL_PREFIX = "nexops:login:fail:";
    private static final long SESSION_TTL_SEC = 86400L;
    private static final long LOCK_TTL_SEC = 900L; // 15 minutes
    private static final int MAX_FAIL_COUNT = 5;

    private final CacheService cacheService;
    private final ObjectMapper objectMapper;

    public void registerSession(String jti, LoginUser loginUser, String ip) {
        OnlineSession session = new OnlineSession(
                jti,
                loginUser.getUserId(),
                loginUser.getUsername(),
                loginUser.getUser().getNickname(),
                loginUser.getUser().getDepartment(),
                ip,
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
        );
        try {
            cacheService.set(SESSION_PREFIX + jti, objectMapper.writeValueAsString(session), SESSION_TTL_SEC);
        } catch (Exception ignored) {
        }
    }

    public void invalidateSession(String jti) {
        if (jti == null) return;
        cacheService.delete(SESSION_PREFIX + jti);
        cacheService.set(BLACKLIST_PREFIX + jti, "1", SESSION_TTL_SEC);
    }

    public boolean isBlacklisted(String jti) {
        if (jti == null) return false;
        return cacheService.hasKey(BLACKLIST_PREFIX + jti);
    }

    public List<OnlineSession> listOnlineSessions() {
        Set<String> keys = cacheService.keys(SESSION_PREFIX);
        List<OnlineSession> list = new ArrayList<>();
        for (String key : keys) {
            String json = cacheService.get(key);
            if (json != null) {
                try {
                    list.add(objectMapper.readValue(json, OnlineSession.class));
                } catch (Exception ignored) {
                }
            }
        }
        list.sort(Comparator.comparing(OnlineSession::getLoginTime).reversed());
        return list;
    }

    public boolean isLoginLocked(String username) {
        String val = cacheService.get(LOGIN_FAIL_PREFIX + username);
        if (val == null) return false;
        try {
            return Long.parseLong(val) >= MAX_FAIL_COUNT;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public long recordLoginFailure(String username) {
        return cacheService.increment(LOGIN_FAIL_PREFIX + username, LOCK_TTL_SEC);
    }

    public void clearLoginFailure(String username) {
        cacheService.delete(LOGIN_FAIL_PREFIX + username);
    }

    public String getStorageMode() {
        return cacheService.isRedisActive() ? "Redis" : "MemoryFallback";
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OnlineSession {
        private String jti;
        private Long userId;
        private String username;
        private String nickname;
        private String department;
        private String ipAddress;
        private String loginTime;
    }
}
