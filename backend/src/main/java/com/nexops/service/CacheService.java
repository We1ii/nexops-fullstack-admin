package com.nexops.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Redis-backed cache service with graceful in-memory TTL fallback when Redis is unavailable.
 */
@Slf4j
@Service
public class CacheService {

    private final StringRedisTemplate redisTemplate;
    private final Map<String, LocalEntry> localStore = new ConcurrentHashMap<>();
    private volatile boolean redisAvailable = true;
    private volatile long lastRedisCheck = 0L;

    public CacheService(@Autowired(required = false) StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public boolean isRedisActive() {
        if (redisTemplate == null) return false;
        long now = System.currentTimeMillis();
        if (!redisAvailable && now - lastRedisCheck < 15000) {
            return false;
        }
        try {
            redisTemplate.getConnectionFactory().getConnection().ping();
            redisAvailable = true;
            return true;
        } catch (Exception e) {
            redisAvailable = false;
            lastRedisCheck = now;
            return false;
        }
    }

    public void set(String key, String value, long ttlSeconds) {
        if (isRedisActive()) {
            try {
                redisTemplate.opsForValue().set(key, value, ttlSeconds, TimeUnit.SECONDS);
                return;
            } catch (Exception e) {
                markRedisDown(e);
            }
        }
        localStore.put(key, new LocalEntry(value, System.currentTimeMillis() + ttlSeconds * 1000L));
    }

    public String get(String key) {
        if (isRedisActive()) {
            try {
                return redisTemplate.opsForValue().get(key);
            } catch (Exception e) {
                markRedisDown(e);
            }
        }
        LocalEntry entry = localStore.get(key);
        if (entry == null) return null;
        if (entry.isExpired()) {
            localStore.remove(key);
            return null;
        }
        return entry.value;
    }

    public boolean hasKey(String key) {
        return get(key) != null;
    }

    public void delete(String key) {
        if (isRedisActive()) {
            try {
                redisTemplate.delete(key);
                return;
            } catch (Exception e) {
                markRedisDown(e);
            }
        }
        localStore.remove(key);
    }

    public long increment(String key, long ttlSeconds) {
        if (isRedisActive()) {
            try {
                Long val = redisTemplate.opsForValue().increment(key);
                if (val != null && val == 1L) {
                    redisTemplate.expire(key, ttlSeconds, TimeUnit.SECONDS);
                }
                return val != null ? val : 1L;
            } catch (Exception e) {
                markRedisDown(e);
            }
        }
        LocalEntry existing = localStore.get(key);
        long now = System.currentTimeMillis();
        long nextVal;
        long expireAt;
        if (existing == null || existing.isExpired()) {
            nextVal = 1L;
            expireAt = now + ttlSeconds * 1000L;
        } else {
            nextVal = Long.parseLong(existing.value) + 1L;
            expireAt = existing.expireAt;
        }
        localStore.put(key, new LocalEntry(String.valueOf(nextVal), expireAt));
        return nextVal;
    }

    public Set<String> keys(String prefix) {
        if (isRedisActive()) {
            try {
                Set<String> ks = redisTemplate.keys(prefix + "*");
                return ks != null ? ks : Collections.emptySet();
            } catch (Exception e) {
                markRedisDown(e);
            }
        }
        Set<String> result = new HashSet<>();
        for (Map.Entry<String, LocalEntry> e : localStore.entrySet()) {
            if (e.getKey().startsWith(prefix)) {
                if (e.getValue().isExpired()) {
                    localStore.remove(e.getKey());
                } else {
                    result.add(e.getKey());
                }
            }
        }
        return result;
    }

    private void markRedisDown(Exception e) {
        redisAvailable = false;
        lastRedisCheck = System.currentTimeMillis();
        log.debug("Redis unavailable, using local TTL fallback: {}", e.getMessage());
    }

    private static class LocalEntry {
        final String value;
        final long expireAt;

        LocalEntry(String value, long expireAt) {
            this.value = value;
            this.expireAt = expireAt;
        }

        boolean isExpired() {
            return System.currentTimeMillis() > expireAt;
        }
    }
}
