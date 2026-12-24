package com.nexops.service;

import java.util.Map;

public interface SystemMonitorService {

    /**
     * Collect real-time JVM, GC, custom thread pools, HikariCP, Redis and WebSocket metrics.
     */
    Map<String, Object> getRuntimeMetrics();
}
