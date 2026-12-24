package com.nexops.service.impl;

import com.nexops.service.CacheService;
import com.nexops.service.SystemMonitorService;
import com.nexops.ws.NoticeWebSocketHandler;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.lang.management.*;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

@Service
public class SystemMonitorServiceImpl implements SystemMonitorService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Executor queryExecutor;
    private final Executor asyncExecutor;
    private final DataSource dataSource;
    private final CacheService cacheService;
    private final NoticeWebSocketHandler wsHandler;

    public SystemMonitorServiceImpl(@Qualifier("nexopsQueryExecutor") Executor queryExecutor,
                                    @Qualifier("nexopsAsyncExecutor") Executor asyncExecutor,
                                    DataSource dataSource,
                                    CacheService cacheService,
                                    NoticeWebSocketHandler wsHandler) {
        this.queryExecutor = queryExecutor;
        this.asyncExecutor = asyncExecutor;
        this.dataSource = dataSource;
        this.cacheService = cacheService;
        this.wsHandler = wsHandler;
    }

    @Override
    public Map<String, Object> getRuntimeMetrics() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("timestamp", LocalDateTime.now().format(TIME_FMT));
        result.put("jvm", collectJvmMetrics());
        result.put("gc", collectGcMetrics());
        result.put("threadPools", Arrays.asList(
                collectPoolMetrics("nexopsQueryExecutor", "并发查询与拨测线程池 (IO密集)", queryExecutor),
                collectPoolMetrics("nexopsAsyncExecutor", "异步日志与事件监听线程池", asyncExecutor)
        ));
        result.put("datasource", collectHikariMetrics());
        result.put("infra", collectInfraMetrics());
        return result;
    }

    private Map<String, Object> collectJvmMetrics() {
        MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
        MemoryUsage heap = memoryMXBean.getHeapMemoryUsage();
        MemoryUsage nonHeap = memoryMXBean.getNonHeapMemoryUsage();
        RuntimeMXBean runtimeMXBean = ManagementFactory.getRuntimeMXBean();
        OperatingSystemMXBean osMXBean = ManagementFactory.getOperatingSystemMXBean();
        ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();

        long heapUsedMb = bytesToMb(heap.getUsed());
        long heapCommittedMb = bytesToMb(heap.getCommitted());
        long heapMaxMb = heap.getMax() > 0 ? bytesToMb(heap.getMax()) : heapCommittedMb;
        double heapUsagePercent = heapMaxMb > 0
                ? Math.round((heap.getUsed() * 1000.0) / (heapMaxMb * 1024.0 * 1024.0)) / 10.0
                : 0.0;

        Map<String, Object> jvm = new LinkedHashMap<>();
        jvm.put("javaVersion", System.getProperty("java.version"));
        jvm.put("vmName", runtimeMXBean.getVmName());
        jvm.put("osName", osMXBean.getName() + " (" + osMXBean.getArch() + ")");
        jvm.put("cpuCores", osMXBean.getAvailableProcessors());
        jvm.put("systemLoad", osMXBean.getSystemLoadAverage());
        jvm.put("startTime", LocalDateTime.ofInstant(
                Instant.ofEpochMilli(runtimeMXBean.getStartTime()), ZoneId.systemDefault()).format(TIME_FMT));
        jvm.put("uptimeSeconds", runtimeMXBean.getUptime() / 1000L);
        jvm.put("heapUsedMb", heapUsedMb);
        jvm.put("heapCommittedMb", heapCommittedMb);
        jvm.put("heapMaxMb", heapMaxMb);
        jvm.put("heapUsagePercent", Math.min(100.0, heapUsagePercent));
        jvm.put("nonHeapUsedMb", bytesToMb(nonHeap.getUsed()));
        jvm.put("liveThreads", threadMXBean.getThreadCount());
        jvm.put("peakThreads", threadMXBean.getPeakThreadCount());
        jvm.put("daemonThreads", threadMXBean.getDaemonThreadCount());
        return jvm;
    }

    private Map<String, Object> collectGcMetrics() {
        List<GarbageCollectorMXBean> gcBeans = ManagementFactory.getGarbageCollectorMXBeans();
        long totalCount = 0L;
        long totalTimeMs = 0L;
        List<Map<String, Object>> details = new ArrayList<>();
        for (GarbageCollectorMXBean bean : gcBeans) {
            long count = Math.max(0L, bean.getCollectionCount());
            long time = Math.max(0L, bean.getCollectionTime());
            totalCount += count;
            totalTimeMs += time;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", bean.getName());
            item.put("count", count);
            item.put("timeMs", time);
            details.add(item);
        }
        Map<String, Object> gc = new LinkedHashMap<>();
        gc.put("totalCount", totalCount);
        gc.put("totalTimeMs", totalTimeMs);
        gc.put("collectors", details);
        return gc;
    }

    private Map<String, Object> collectPoolMetrics(String name, String description, Executor executor) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", name);
        map.put("description", description);
        if (executor instanceof ThreadPoolTaskExecutor) {
            ThreadPoolTaskExecutor taskExecutor = (ThreadPoolTaskExecutor) executor;
            ThreadPoolExecutor tpe = taskExecutor.getThreadPoolExecutor();
            int queueSize = tpe.getQueue().size();
            int queueRemaining = tpe.getQueue().remainingCapacity();
            int queueCapacity = queueSize + queueRemaining;
            double activeRatio = tpe.getMaximumPoolSize() > 0
                    ? Math.round((tpe.getActiveCount() * 1000.0) / tpe.getMaximumPoolSize()) / 10.0
                    : 0.0;
            map.put("threadPrefix", taskExecutor.getThreadNamePrefix());
            map.put("corePoolSize", tpe.getCorePoolSize());
            map.put("maxPoolSize", tpe.getMaximumPoolSize());
            map.put("poolSize", tpe.getPoolSize());
            map.put("activeCount", tpe.getActiveCount());
            map.put("largestPoolSize", tpe.getLargestPoolSize());
            map.put("queueSize", queueSize);
            map.put("queueCapacity", queueCapacity);
            map.put("completedTaskCount", tpe.getCompletedTaskCount());
            map.put("activeRatio", activeRatio);
        }
        return map;
    }

    private Map<String, Object> collectHikariMetrics() {
        Map<String, Object> ds = new LinkedHashMap<>();
        if (dataSource instanceof HikariDataSource) {
            HikariDataSource hikari = (HikariDataSource) dataSource;
            HikariPoolMXBean mxBean = hikari.getHikariPoolMXBean();
            ds.put("poolName", hikari.getPoolName());
            ds.put("maximumPoolSize", hikari.getMaximumPoolSize());
            ds.put("jdbcUrl", sanitizeJdbcUrl(hikari.getJdbcUrl()));
            if (mxBean != null) {
                ds.put("activeConnections", mxBean.getActiveConnections());
                ds.put("idleConnections", mxBean.getIdleConnections());
                ds.put("totalConnections", mxBean.getTotalConnections());
                ds.put("threadsAwaitingConnection", mxBean.getThreadsAwaitingConnection());
            } else {
                ds.put("activeConnections", 0);
                ds.put("idleConnections", 0);
                ds.put("totalConnections", 0);
                ds.put("threadsAwaitingConnection", 0);
            }
        } else {
            ds.put("poolName", dataSource.getClass().getSimpleName());
        }
        return ds;
    }

    private Map<String, Object> collectInfraMetrics() {
        boolean redisActive = cacheService.isRedisActive();
        Map<String, Object> infra = new LinkedHashMap<>();
        infra.put("redisActive", redisActive);
        infra.put("cacheMode", redisActive ? "REDIS_CLUSTER_READY" : "LOCAL_CONCURRENT_FALLBACK");
        infra.put("wsOnlineUsers", wsHandler.getOnlineUserCount());
        infra.put("wsOnlineSessions", wsHandler.getOnlineSessionCount());
        return infra;
    }

    private long bytesToMb(long bytes) {
        return bytes / (1024L * 1024L);
    }

    private String sanitizeJdbcUrl(String url) {
        if (url == null) return "-";
        int idx = url.indexOf('?');
        return idx > 0 ? url.substring(0, idx) : url;
    }
}
