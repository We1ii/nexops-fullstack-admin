package com.nexops.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.entity.SysAuditLog;
import com.nexops.mapper.SysAuditLogMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "操作审计日志")
@RestController
@RequestMapping("/api/system/audit-logs")
@RequiredArgsConstructor
public class SysAuditLogController {

    private final SysAuditLogMapper auditLogMapper;

    @Operation(summary = "分页查询审计日志")
    @PreAuthorize("hasAuthority('sys:audit:list')")
    @GetMapping
    public Result<PageResult<SysAuditLog>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "15") long size,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) Integer status) {

        LambdaQueryWrapper<SysAuditLog> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(username)) {
            qw.like(SysAuditLog::getUsername, username);
        }
        if (StringUtils.hasText(module)) {
            qw.like(SysAuditLog::getModule, module);
        }
        if (status != null) {
            qw.eq(SysAuditLog::getStatus, status);
        }
        qw.orderByDesc(SysAuditLog::getId);

        Page<SysAuditLog> page = auditLogMapper.selectPage(new Page<>(current, size), qw);
        return Result.ok(PageResult.of(page));
    }
}
