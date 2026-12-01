package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.common.PageResult;
import com.nexops.entity.SysAuditLog;
import com.nexops.mapper.SysAuditLogMapper;
import com.nexops.service.SysAuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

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
}
