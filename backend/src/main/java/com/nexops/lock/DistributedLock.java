package com.nexops.lock;

import java.lang.annotation.*;

/**
 * Distributed lock annotation backed by Redis SET NX EX + Lua atomic unlock
 * (with automatic JVM ConcurrentHashMap fallback when Redis is unavailable).
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DistributedLock {

    /**
     * Lock key suffix (automatically prefixed with "nexops:lock:").
     */
    String key();

    /**
     * Lock TTL in seconds to prevent deadlocks if a node crashes.
     */
    long leaseSeconds() default 30;

    /**
     * true: throw 429 BusinessException when lock is busy (for HTTP endpoints).
     * false: silently skip execution when lock is busy (for @Scheduled tasks).
     */
    boolean failFast() default true;

    /**
     * Error message when failFast is true and lock cannot be acquired.
     */
    String message() default "任务正在执行中，请勿重复操作";
}
