package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.entity.OpsInspection;
import com.nexops.service.OpsInspectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "设备巡检打卡")
@RestController
@RequestMapping("/api/inspections")
@RequiredArgsConstructor
public class OpsInspectionController {

    private final OpsInspectionService inspectionService;

    @Operation(summary = "分页查询巡检记录")
    @PreAuthorize("hasAuthority('inspect:list')")
    @GetMapping
    public Result<PageResult<OpsInspection>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String result) {
        return Result.ok(inspectionService.page(current, size, keyword, result));
    }

    @Operation(summary = "查询巡检汇总统计")
    @PreAuthorize("hasAuthority('inspect:list')")
    @GetMapping("/stats")
    public Result<Map<String, Long>> stats() {
        return Result.ok(inspectionService.getStats());
    }

    @Operation(summary = "提交巡检打卡（异常可自动触发故障工单）")
    @PreAuthorize("hasAuthority('inspect:edit')")
    @AuditLog(module = "设备巡检", action = "提交巡检打卡")
    @PostMapping
    public Result<OpsInspection> submit(@RequestBody OpsInspection req) {
        return Result.ok(inspectionService.submitInspection(req));
    }
}
