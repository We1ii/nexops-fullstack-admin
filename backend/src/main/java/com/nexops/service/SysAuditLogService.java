package com.nexops.service;

import com.nexops.common.PageResult;
import com.nexops.entity.SysAuditLog;

public interface SysAuditLogService {

    PageResult<SysAuditLog> page(long current, long size, String username, String module, Integer status);

    void saveAsync(SysAuditLog record);
}
