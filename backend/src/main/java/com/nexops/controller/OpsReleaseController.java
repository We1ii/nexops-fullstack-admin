package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.entity.OpsRelease;
import com.nexops.service.OpsReleaseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "生产变更与发布审批")
@RestController
@RequestMapping("/api/releases")
@RequiredArgsConstructor
public class OpsReleaseController {

    private final OpsReleaseService releaseService;

    @Operation(summary = "分页查询发布审批单")
    @PreAuthorize("hasAuthority('release:list')")
    @GetMapping
    public Result<PageResult<OpsRelease>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String env) {
        return Result.ok(releaseService.page(current, size, keyword, status, env));
    }

    @Operation(summary = "提交发布申请")
    @PreAuthorize("hasAuthority('release:create')")
    @AuditLog(module = "发布审批", action = "提交发布申请")
    @PostMapping
    public Result<OpsRelease> create(@RequestBody OpsRelease req) {
        return Result.ok(releaseService.create(req));
    }

    @Operation(summary = "审批发布单（通过或驳回）")
    @PreAuthorize("hasAuthority('release:approve')")
    @AuditLog(module = "发布审批", action = "审批发布单")
    @PostMapping("/{id}/approve")
    public Result<OpsRelease> approve(
            @PathVariable Long id,
            @RequestParam boolean approved,
            @RequestParam(required = false) String comment) {
        return Result.ok(releaseService.approve(id, approved, comment));
    }

    @Operation(summary = "确认上线或执行紧急回滚")
    @PreAuthorize("hasAuthority('release:create')")
    @AuditLog(module = "发布审批", action = "变更发布/回滚状态")
    @PostMapping("/{id}/deploy")
    public Result<OpsRelease> deploy(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean rollback) {
        return Result.ok(releaseService.markDeployed(id, rollback));
    }
}
