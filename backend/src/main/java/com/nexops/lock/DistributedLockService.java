package com.nexops.lock;

import com.nexops.service.CacheService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Distributed lock service using Redis SET NX EX for atomic acquire and
 * a Lua compare-and-delete script for atomic unlock (preventing accidental release
 * of another holder's lock after TTL expiration). Falls back to a thread-safe
 * local ConcurrentHashMap lock when Redis is unavailable.
 */
@Slf4j
@Service
public class DistributedLockService {

    private static final String LOCK_PREFIX = "nexops:lock:";

    /**
     * Atomic Lua unlock: only delete the key if its stored token matches the caller's token.
     */
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT;

    static {
        UNLOCK_SCRIPT = new DefaultRedisScript<>();
        UNLOCK_SCRIPT.setResultType(Long.class);
        UNLOCK_SCRIPT.setScriptText(
                "if redis.call('GET', KEYS[1]) == ARGV[1] then " +
                "  return redis.call('DEL', KEYS[1]); " +
                "else " +
                "  return 0; " +
                "end;"
        );
    }

    private final StringRedisTemplate redisTemplate;
    private final CacheService cacheService;
    private final Map<String, LocalLockEntry> localLocks = new ConcurrentHashMap<>();

    public DistributedLockService(@Autowired(required = false) StringRedisTemplate redisTemplate,
                                  CacheService cacheService) {
        this.redisTemplate = redisTemplate;
        this.cacheService = cacheService;
    }

    public boolean tryLock(String key, String token, long leaseSeconds) {
        String fullKey = LOCK_PREFIX + key;
        if (redisTemplate != null && cacheService.isRedisActive()) {
            try {
                Boolean ok = redisTemplate.opsForValue()
                        .setIfAbsent(fullKey, token, leaseSeconds, TimeUnit.SECONDS);
                return Boolean.TRUE.equals(ok);
            } catch (Exception e) {
                log.warn("Redis tryLock failed for {}, falling back to local lock: {}", fullKey, e.getMessage());
            }
        }
        long now = System.currentTimeMillis();
        long expireAt = now + leaseSeconds * 1000L;
        final boolean[] acquired = {false};
        localLocks.compute(fullKey, (k, existing) -> {
            if (existing == null || existing.expireAt <= now) {
                acquired[0] = true;
                return new LocalLockEntry(token, expireAt);
            }
            return existing;
        });
        return acquired[0];
    }

    public void unlock(String key, String token) {
        String fullKey = LOCK_PREFIX + key;
        if (redisTemplate != null && cacheService.isRedisActive()) {
            try {
                redisTemplate.execute(UNLOCK_SCRIPT, Collections.singletonList(fullKey), token);
                return;
            } catch (Exception e) {
                log.warn("Redis unlock failed for {}: {}", fullKey, e.getMessage());
            }
        }
        localLocks.computeIfPresent(fullKey, (k, existing) ->
                existing.token.equals(token) ? null : existing);
    }

    private static class LocalLockEntry {
        final String token;
        final long expireAt;

        LocalLockEntry(String token, long expireAt) {
            this.token = token;
            this.expireAt = expireAt;
        }
    }
}
