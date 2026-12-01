package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.common.BusinessException;
import com.nexops.common.PageResult;
import com.nexops.dto.TicketCreateRequest;
import com.nexops.entity.OpsAsset;
import com.nexops.entity.OpsInspection;
import com.nexops.entity.OpsTicket;
import com.nexops.mapper.OpsAssetMapper;
import com.nexops.mapper.OpsInspectionMapper;
import com.nexops.security.SecurityUtils;
import com.nexops.service.OpsInspectionService;
import com.nexops.service.OpsTicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OpsInspectionServiceImpl implements OpsInspectionService {

    private final OpsInspectionMapper inspectionMapper;
    private final OpsAssetMapper assetMapper;
    private final OpsTicketService ticketService;

    @Override
    public PageResult<OpsInspection> page(long current, long size, String keyword, String result) {
        LambdaQueryWrapper<OpsInspection> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(OpsInspection::getAssetCode, keyword)
                    .or().like(OpsInspection::getAssetName, keyword)
                    .or().like(OpsInspection::getInspectorName, keyword));
        }
        if (StringUtils.hasText(result)) {
            qw.eq(OpsInspection::getResult, result);
        }
        qw.orderByDesc(OpsInspection::getId);
        return PageResult.of(inspectionMapper.selectPage(new Page<>(current, size), qw));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OpsInspection submitInspection(OpsInspection req) {
        if (req.getAssetId() == null) {
            throw new BusinessException("请选择巡检资产");
        }
        OpsAsset asset = assetMapper.selectById(req.getAssetId());
        if (asset == null) {
            throw new BusinessException("所选资产不存在");
        }
        int cpu = req.getCpuUsage() == null ? 0 : req.getCpuUsage();
        int mem = req.getMemUsage() == null ? 0 : req.getMemUsage();
        int disk = req.getDiskUsage() == null ? 0 : req.getDiskUsage();
        if (cpu < 0 || cpu > 100 || mem < 0 || mem > 100 || disk < 0 || disk > 100) {
            throw new BusinessException("CPU、内存、磁盘使用率必须在 0~100 之间");
        }

        req.setId(null);
        req.setAssetCode(asset.getAssetCode());
        req.setAssetName(asset.getAssetName());
        req.setCpuUsage(cpu);
        req.setMemUsage(mem);
        req.setDiskUsage(disk);
        req.setResult("ABNORMAL".equals(req.getResult()) ? "ABNORMAL" : "NORMAL");
        req.setInspectorName(SecurityUtils.getCurrentUser().getUser().getNickname());
        req.setInspectTime(LocalDateTime.now());
        req.setTicketNo(null);

        // Reuse OpsTicketService in the same transaction (zero duplicate ticket creation code!)
        if ("ABNORMAL".equals(req.getResult()) && Boolean.TRUE.equals(req.getAutoCreateTicket())) {
            TicketCreateRequest ticketReq = new TicketCreateRequest();
            ticketReq.setTitle("[巡检异常] " + asset.getAssetName() + " (" + asset.getAssetCode() + ")");
            ticketReq.setDescription(String.format(
                    "设备巡检发现异常：CPU %d%% / 内存 %d%% / 磁盘 %d%%。异常描述：%s",
                    cpu, mem, disk, StringUtils.hasText(req.getRemark()) ? req.getRemark() : "请尽快排查"));
            ticketReq.setCategory("INCIDENT");
            ticketReq.setPriority("HIGH");
            ticketReq.setAssetId(asset.getId());
            ticketReq.setSlaHours(12);
            OpsTicket created = ticketService.create(ticketReq);
            req.setTicketNo(created.getTicketNo());
        }

        inspectionMapper.insert(req);
        return req;
    }

    @Override
    public Map<String, Long> getStats() {
        long total = inspectionMapper.selectCount(null);
        long normalCount = inspectionMapper.selectCount(
                new LambdaQueryWrapper<OpsInspection>().eq(OpsInspection::getResult, "NORMAL"));
        long abnormalCount = inspectionMapper.selectCount(
                new LambdaQueryWrapper<OpsInspection>().eq(OpsInspection::getResult, "ABNORMAL"));
        Map<String, Long> stats = new HashMap<>();
        stats.put("total", total);
        stats.put("normalCount", normalCount);
        stats.put("abnormalCount", abnormalCount);
        return stats;
    }
}
