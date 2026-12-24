package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.entity.OpsServiceProbe;
import com.nexops.lock.DistributedLock;
import com.nexops.service.OpsServiceProbeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "服务健康拨测")
@RestController
@RequestMapping("/api/probes")
@RequiredArgsConstructor
public class OpsServiceProbeController {

    private final OpsServiceProbeService probeService;

    @Operation(summary = "分页查询拨测服务")
    @PreAuthorize("hasAuthority('probe:list')")
    @GetMapping
    public Result<PageResult<OpsServiceProbe>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String env,
            @RequestParam(required = false) String lastStatus) {
        return Result.ok(probeService.page(current, size, keyword, env, lastStatus));
    }

    @Operation(summary = "新增拨测服务")
    @PreAuthorize("hasAuthority('probe:manage')")
    @AuditLog(module = "服务拨测", action = "新增拨测服务")
    @PostMapping
    public Result<OpsServiceProbe> create(@RequestBody OpsServiceProbe req) {
        return Result.ok(probeService.create(req));
    }

    @Operation(summary = "编辑拨测服务")
    @PreAuthorize("hasAuthority('probe:manage')")
    @AuditLog(module = "服务拨测", action = "编辑拨测服务")
    @PutMapping("/{id}")
    public Result<OpsServiceProbe> update(@PathVariable Long id, @RequestBody OpsServiceProbe req) {
        return Result.ok(probeService.update(id, req));
    }

    @Operation(summary = "删除拨测服务")
    @PreAuthorize("hasAuthority('probe:manage')")
    @AuditLog(module = "服务拨测", action = "删除拨测服务")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        probeService.delete(id);
        return Result.ok(null);
    }

    @Operation(summary = "单个立即探测")
    @PreAuthorize("hasAuthority('probe:manage')")
    @PostMapping("/{id}/check")
    public Result<OpsServiceProbe> checkOne(@PathVariable Long id) {
        return Result.ok(probeService.checkOne(id));
    }

    @Operation(summary = "一键并发探测所有启用服务")
    @PreAuthorize("hasAuthority('probe:manage')")
    @AuditLog(module = "服务拨测", action = "一键并发拨测")
    @DistributedLock(key = "probe:check-all", leaseSeconds = 20, message = "全量拨测正在执行中，请稍后再试")
    @PostMapping("/check-all")
    public Result<Map<String, Object>> checkAll() {
        return Result.ok(probeService.checkAll());
    }
}
