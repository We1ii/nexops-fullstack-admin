package com.nexops.service;

import com.nexops.dto.RoleSaveRequest;
import com.nexops.entity.SysMenu;

import java.util.List;
import java.util.Map;

public interface SysRoleService {

    List<Map<String, Object>> listAllWithMenus();

    List<SysMenu> menuTree();

    void create(RoleSaveRequest req);

    void update(Long id, RoleSaveRequest req);

    void delete(Long id);
}
