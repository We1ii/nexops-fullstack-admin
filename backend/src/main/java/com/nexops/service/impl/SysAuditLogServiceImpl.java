package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.common.PageResult;
import com.nexops.entity.SysAuditLog;
import com.nexops.mapper.SysAuditLogMapper;
import com.nexops.service.SysAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class SysAuditLogServiceImpl implements SysAuditLogService {

    private final SysAuditLogMapper auditLogMapper;

    @Override
    public PageResult<SysAuditLog> page(long current, long size, String username, String module, Integer status) {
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
        return PageResult.of(auditLogMapper.selectPage(new Page<>(current, size), qw));
    }

    @Override
    @Async("nexopsAsyncExecutor")
    public void saveAsync(SysAuditLog record) {
        try {
            auditLogMapper.insert(record);
        } catch (Exception e) {
            log.warn("Failed to persist audit log asynchronously: {}", e.getMessage());
        }
    }
}
