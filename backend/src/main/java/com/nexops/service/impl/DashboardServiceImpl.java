package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexops.entity.OpsAsset;
import com.nexops.entity.OpsTicket;
import com.nexops.mapper.OpsAssetMapper;
import com.nexops.mapper.OpsTicketMapper;
import com.nexops.mapper.SysUserMapper;
import com.nexops.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final OpsAssetMapper assetMapper;
    private final OpsTicketMapper ticketMapper;
    private final SysUserMapper userMapper;

    @Override
    public Map<String, Object> overview() {
        List<OpsAsset> assets = assetMapper.selectList(null);
        List<OpsTicket> tickets = ticketMapper.selectList(
                new LambdaQueryWrapper<OpsTicket>().orderByDesc(OpsTicket::getCreateTime));
        long totalUsers = userMapper.selectCount(null);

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
