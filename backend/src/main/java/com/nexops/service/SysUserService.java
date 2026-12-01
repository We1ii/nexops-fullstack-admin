package com.nexops.service;

import com.nexops.common.PageResult;
import com.nexops.dto.UserSaveRequest;

import java.util.List;
import java.util.Map;

public interface SysUserService {

    PageResult<Map<String, Object>> page(long current, long size, String keyword, String department, Integer status);

    List<Map<String, Object>> listActiveOptions();

    void create(UserSaveRequest req);

    void update(Long id, UserSaveRequest req);

    void delete(Long id);
}
