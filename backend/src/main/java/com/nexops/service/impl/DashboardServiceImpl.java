package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexops.common.BusinessException;
import com.nexops.entity.OpsAsset;
import com.nexops.entity.OpsTicket;
import com.nexops.mapper.OpsAssetMapper;
import com.nexops.mapper.OpsTicketMapper;
import com.nexops.mapper.SysUserMapper;
import com.nexops.service.DashboardService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
public class DashboardServiceImpl implements DashboardService {

    private final OpsAssetMapper assetMapper;
    private final OpsTicketMapper ticketMapper;
    private final SysUserMapper userMapper;
    private final Executor queryExecutor;

    public DashboardServiceImpl(OpsAssetMapper assetMapper,
                                OpsTicketMapper ticketMapper,
                                SysUserMapper userMapper,
                                @Qualifier("nexopsQueryExecutor") Executor queryExecutor) {
        this.assetMapper = assetMapper;
        this.ticketMapper = ticketMapper;
        this.userMapper = userMapper;
        this.queryExecutor = queryExecutor;
    }

    @Override
    public Map<String, Object> overview() {
        CompletableFuture<List<OpsAsset>> assetsFuture = CompletableFuture.supplyAsync(
                () -> assetMapper.selectList(null), queryExecutor);
        CompletableFuture<List<OpsTicket>> ticketsFuture = CompletableFuture.supplyAsync(
                () -> ticketMapper.selectList(
                        new LambdaQueryWrapper<OpsTicket>().orderByDesc(OpsTicket::getCreateTime)),
                queryExecutor);
        CompletableFuture<Long> usersFuture = CompletableFuture.supplyAsync(
                () -> userMapper.selectCount(null), queryExecutor);

        List<OpsAsset> assets;
        List<OpsTicket> tickets;
        long totalUsers;
        try {
            CompletableFuture.allOf(assetsFuture, ticketsFuture, usersFuture).get(5, TimeUnit.SECONDS);
            assets = assetsFuture.join();
            tickets = ticketsFuture.join();
            totalUsers = usersFuture.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(500, "仪表盘统计任务被中断");
        } catch (Exception e) {
            throw new BusinessException(500, "仪表盘统计超时或查询失败: " + e.getMessage());
        }

        BigDecimal totalAssetValue = assets.stream()
                .map(OpsAsset::getPurchasePrice)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long openTickets = tickets.stream()
                .filter(t -> "OPEN".equals(t.getStatus()) || "IN_PROGRESS".equals(t.getStatus()))
                .count();
        long urgentTickets = tickets.stream()
                .filter(t -> "URGENT".equals(t.getPriority()) && !"CLOSED".equals(t.getStatus()))
                .count();
        long completedTickets = tickets.stream()
                .filter(t -> "RESOLVED".equals(t.getStatus()) || "CLOSED".equals(t.getStatus()))
                .count();
        long overdueTickets = tickets.stream()
                .filter(t -> t.getOverdue() != null && t.getOverdue() == 1
                        && !"CLOSED".equals(t.getStatus()) && !"REJECTED".equals(t.getStatus()))
                .count();

        double resolveRate = tickets.isEmpty() ? 100.0
                : Math.round((completedTickets * 1000.0) / tickets.size()) / 10.0;
        double slaComplianceRate = tickets.isEmpty() ? 100.0
                : Math.round(((tickets.size() - overdueTickets) * 1000.0) / tickets.size()) / 10.0;
        double avgRating = tickets.stream()
                .map(OpsTicket::getRating)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .average()
                .orElse(5.0);
        avgRating = Math.round(avgRating * 10.0) / 10.0;

        Map<String, Long> ticketByStatus = tickets.stream()
                .collect(Collectors.groupingBy(OpsTicket::getStatus, Collectors.counting()));
        Map<String, Long> assetByCategory = assets.stream()
                .collect(Collectors.groupingBy(OpsAsset::getCategory, Collectors.counting()));
        Map<String, Long> assetByStatus = assets.stream()
                .collect(Collectors.groupingBy(OpsAsset::getStatus, Collectors.counting()));

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MM-dd");
        List<String> trendDates = new ArrayList<>();
        List<Long> trendCounts = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            trendDates.add(d.format(fmt));
            long cnt = tickets.stream()
                    .filter(t -> t.getCreateTime() != null && t.getCreateTime().toLocalDate().equals(d))
                    .count();
            trendCounts.add(cnt);
        }

        Map<String, Object> kpi = new LinkedHashMap<>();
        kpi.put("totalAssets", assets.size());
        kpi.put("totalAssetValue", totalAssetValue);
        kpi.put("totalTickets", tickets.size());
        kpi.put("openTickets", openTickets);
        kpi.put("urgentTickets", urgentTickets);
        kpi.put("overdueTickets", overdueTickets);
        kpi.put("resolveRate", resolveRate);
        kpi.put("slaComplianceRate", slaComplianceRate);
        kpi.put("avgRating", avgRating);
        kpi.put("totalUsers", totalUsers);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("kpi", kpi);
        data.put("ticketByStatus", ticketByStatus);
        data.put("assetByCategory", assetByCategory);
        data.put("assetByStatus", assetByStatus);
        data.put("trendDates", trendDates);
        data.put("trendCounts", trendCounts);
        data.put("recentTickets", tickets.stream().limit(6).collect(Collectors.toList()));
        return data;
    }
}
