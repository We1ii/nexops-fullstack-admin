package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.common.BusinessException;
import com.nexops.common.PageResult;
import com.nexops.entity.OpsServiceProbe;
import com.nexops.event.ProbeDownEvent;
import com.nexops.mapper.OpsServiceProbeMapper;
import com.nexops.service.OpsServiceProbeService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.net.HttpURLConnection;
import java.net.URL;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
public class OpsServiceProbeServiceImpl implements OpsServiceProbeService {

    private final OpsServiceProbeMapper probeMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final Executor queryExecutor;

    public OpsServiceProbeServiceImpl(OpsServiceProbeMapper probeMapper,
                                      ApplicationEventPublisher eventPublisher,
                                      @Qualifier("nexopsQueryExecutor") Executor queryExecutor) {
        this.probeMapper = probeMapper;
        this.eventPublisher = eventPublisher;
        this.queryExecutor = queryExecutor;
    }

    @Override
    public PageResult<OpsServiceProbe> page(long current, long size, String keyword, String env, String lastStatus) {
        LambdaQueryWrapper<OpsServiceProbe> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(OpsServiceProbe::getServiceName, keyword)
                    .or().like(OpsServiceProbe::getTargetUrl, keyword));
        }
        if (StringUtils.hasText(env)) {
            qw.eq(OpsServiceProbe::getEnv, env);
        }
        if (StringUtils.hasText(lastStatus)) {
            qw.eq(OpsServiceProbe::getLastStatus, lastStatus);
        }
        qw.orderByDesc(OpsServiceProbe::getId);
        return PageResult.of(probeMapper.selectPage(new Page<>(current, size), qw));
    }

    @Override
    public OpsServiceProbe create(OpsServiceProbe req) {
        validateRequest(req, null);
        OpsServiceProbe probe = new OpsServiceProbe();
        probe.setServiceName(req.getServiceName().trim());
        probe.setEnv(StringUtils.hasText(req.getEnv()) ? req.getEnv() : "PROD");
        probe.setTargetUrl(req.getTargetUrl().trim());
        probe.setTimeoutMs(normalizeTimeout(req.getTimeoutMs()));
        probe.setEnabled(req.getEnabled() != null ? req.getEnabled() : 1);
        probe.setLastStatus("UNKNOWN");
        probe.setCreateTime(LocalDateTime.now());
        probe.setUpdateTime(LocalDateTime.now());
        probeMapper.insert(probe);
        return probe;
    }

    @Override
    public OpsServiceProbe update(Long id, OpsServiceProbe req) {
        OpsServiceProbe existing = probeMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "拨测项不存在");
        }
        validateRequest(req, id);
        existing.setServiceName(req.getServiceName().trim());
        if (StringUtils.hasText(req.getEnv())) {
            existing.setEnv(req.getEnv());
        }
        existing.setTargetUrl(req.getTargetUrl().trim());
        existing.setTimeoutMs(normalizeTimeout(req.getTimeoutMs()));
        if (req.getEnabled() != null) {
            existing.setEnabled(req.getEnabled());
        }
        existing.setUpdateTime(LocalDateTime.now());
        probeMapper.updateById(existing);
        return existing;
    }

    @Override
    public void delete(Long id) {
        if (probeMapper.selectById(id) == null) {
            throw new BusinessException(404, "拨测项不存在");
        }
        probeMapper.deleteById(id);
    }

    @Override
    public OpsServiceProbe checkOne(Long id) {
        OpsServiceProbe probe = probeMapper.selectById(id);
        if (probe == null) {
            throw new BusinessException(404, "拨测项不存在");
        }
        return doProbe(probe);
    }

    @Override
    public Map<String, Object> checkAll() {
        long startAll = System.currentTimeMillis();
        List<OpsServiceProbe> enabledList = probeMapper.selectList(
                new LambdaQueryWrapper<OpsServiceProbe>().eq(OpsServiceProbe::getEnabled, 1));

        if (enabledList.isEmpty()) {
            Map<String, Object> empty = new LinkedHashMap<>();
            empty.put("total", 0);
            empty.put("upCount", 0);
            empty.put("downCount", 0);
            empty.put("totalCostMs", 0L);
            return empty;
        }

        // 将所有启用中的探测任务并行提交到自定义线程池
        List<CompletableFuture<OpsServiceProbe>> futures = enabledList.stream()
                .map(p -> CompletableFuture.supplyAsync(() -> doProbe(p), queryExecutor))
                .collect(Collectors.toList());

        try {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                    .get(15, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(500, "并发拨测任务被中断");
        } catch (Exception e) {
            throw new BusinessException(500, "并发拨测执行超时或异常: " + e.getMessage());
        }

        List<OpsServiceProbe> results = futures.stream()
                .map(CompletableFuture::join)
                .collect(Collectors.toList());

        long upCount = results.stream().filter(p -> "UP".equals(p.getLastStatus())).count();
        long downCount = results.size() - upCount;

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total", results.size());
        summary.put("upCount", upCount);
        summary.put("downCount", downCount);
        summary.put("totalCostMs", System.currentTimeMillis() - startAll);
        return summary;
    }

    private OpsServiceProbe doProbe(OpsServiceProbe probe) {
        int timeout = normalizeTimeout(probe.getTimeoutMs());
        long start = System.currentTimeMillis();
        HttpURLConnection conn = null;
        try {
            URL url = new URL(probe.getTargetUrl());
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(timeout);
            conn.setReadTimeout(timeout);
            conn.setInstanceFollowRedirects(true);
            int code = conn.getResponseCode();
            long latency = System.currentTimeMillis() - start;

            probe.setLastHttpCode(code);
            probe.setLastLatencyMs(latency);
            if (code >= 200 && code < 400) {
                probe.setLastStatus("UP");
                probe.setLastError(null);
            } else {
                probe.setLastStatus("DOWN");
                probe.setLastError("HTTP 状态码异常: " + code);
            }
        } catch (Exception e) {
            long latency = System.currentTimeMillis() - start;
            probe.setLastHttpCode(null);
            probe.setLastLatencyMs(latency);
            probe.setLastStatus("DOWN");
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            probe.setLastError(msg.length() > 280 ? msg.substring(0, 280) : msg);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }

        probe.setLastCheckTime(LocalDateTime.now());
        probe.setUpdateTime(LocalDateTime.now());
        probeMapper.updateById(probe);

        if ("DOWN".equals(probe.getLastStatus())) {
            // Publish domain event: decoupled async listeners handle alert notice & PROD auto-ticket
            eventPublisher.publishEvent(new ProbeDownEvent(this, probe));
        }
        return probe;
    }

    private void validateRequest(OpsServiceProbe req, Long excludeId) {
        if (!StringUtils.hasText(req.getServiceName())) {
            throw new BusinessException(400, "服务名称不能为空");
        }
        if (!StringUtils.hasText(req.getTargetUrl())
                || (!req.getTargetUrl().trim().startsWith("http://")
                && !req.getTargetUrl().trim().startsWith("https://"))) {
            throw new BusinessException(400, "探测地址必须以 http:// 或 https:// 开头");
        }
        LambdaQueryWrapper<OpsServiceProbe> dupQw = new LambdaQueryWrapper<OpsServiceProbe>()
                .eq(OpsServiceProbe::getServiceName, req.getServiceName().trim());
        if (excludeId != null) {
            dupQw.ne(OpsServiceProbe::getId, excludeId);
        }
        if (probeMapper.selectCount(dupQw) > 0) {
            throw new BusinessException(400, "服务名称已存在");
        }
    }

    private int normalizeTimeout(Integer timeoutMs) {
        if (timeoutMs == null) return 3000;
        return Math.max(500, Math.min(timeoutMs, 10000));
    }
}
