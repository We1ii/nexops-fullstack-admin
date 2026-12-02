package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.entity.OpsSslCert;
import com.nexops.service.OpsSslCertService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "域名与 SSL 证书监控")
@RestController
@RequestMapping("/api/certs")
@RequiredArgsConstructor
public class OpsSslCertController {

    private final OpsSslCertService certService;

    @Operation(summary = "分页查询 SSL 证书台账（按到期时间升序）")
    @PreAuthorize("hasAuthority('cert:list')")
    @GetMapping
    public Result<PageResult<OpsSslCert>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword) {
        return Result.ok(certService.page(current, size, keyword));
    }

    @Operation(summary = "新增证书监控")
    @PreAuthorize("hasAuthority('cert:edit')")
    @AuditLog(module = "证书监控", action = "新增证书")
    @PostMapping
    public Result<OpsSslCert> create(@RequestBody OpsSslCert req) {
        return Result.ok(certService.create(req));
    }

    @Operation(summary = "编辑证书信息")
    @PreAuthorize("hasAuthority('cert:edit')")
    @AuditLog(module = "证书监控", action = "编辑证书")
    @PutMapping("/{id}")
    public Result<OpsSslCert> update(@PathVariable Long id, @RequestBody OpsSslCert req) {
        return Result.ok(certService.update(id, req));
    }

    @Operation(summary = "一键续期证书（默认顺延 365 天）")
    @PreAuthorize("hasAuthority('cert:edit')")
    @AuditLog(module = "证书监控", action = "证书一键续期")
    @PostMapping("/{id}/renew")
    public Result<OpsSslCert> renew(
            @PathVariable Long id,
            @RequestParam(defaultValue = "365") int extendDays) {
        return Result.ok(certService.renew(id, extendDays));
    }

    @Operation(summary = "删除证书记录（逻辑删除）")
    @PreAuthorize("hasAuthority('cert:edit')")
    @AuditLog(module = "证书监控", action = "删除证书")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        certService.delete(id);
        return Result.ok();
    }
}
