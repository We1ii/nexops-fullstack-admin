package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexops.common.BusinessException;
import com.nexops.dto.RoleSaveRequest;
import com.nexops.entity.SysMenu;
import com.nexops.entity.SysRole;
import com.nexops.entity.SysRoleMenu;
import com.nexops.mapper.SysMenuMapper;
import com.nexops.mapper.SysRoleMapper;
import com.nexops.mapper.SysRoleMenuMapper;
import com.nexops.service.SysRoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SysRoleServiceImpl implements SysRoleService {

    private final SysRoleMapper roleMapper;
    private final SysMenuMapper menuMapper;
    private final SysRoleMenuMapper roleMenuMapper;

    @Override
    public List<Map<String, Object>> listAllWithMenus() {
        List<SysRole> roles = roleMapper.selectList(new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getId));
        return roles.stream().map(role -> {
            List<Long> menuIds = roleMenuMapper.selectList(
                            new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleId, role.getId()))
                    .stream().map(SysRoleMenu::getMenuId).collect(Collectors.toList());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", role.getId());
            m.put("roleCode", role.getRoleCode());
            m.put("roleName", role.getRoleName());
            m.put("description", role.getDescription());
            m.put("dataScope", role.getDataScope() != null ? role.getDataScope() : "ALL");
            m.put("status", role.getStatus());
            m.put("createTime", role.getCreateTime());
            m.put("menuIds", menuIds);
            return m;
        }).collect(Collectors.toList());
    }

    @Override
    public List<SysMenu> menuTree() {
        List<SysMenu> all = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                .orderByAsc(SysMenu::getSortOrder, SysMenu::getId));
        return buildTree(all, 0L);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(RoleSaveRequest req) {
        Long exists = roleMapper.selectCount(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleCode, req.getRoleCode()));
        if (exists > 0) {
            throw new BusinessException("角色编码已存在");
        }
        SysRole role = new SysRole();
        role.setRoleCode(req.getRoleCode().toUpperCase());
        role.setRoleName(req.getRoleName());
        role.setDescription(req.getDescription());
        role.setDataScope(req.getDataScope() != null ? req.getDataScope() : "ALL");
        role.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        role.setCreateTime(LocalDateTime.now());
        role.setUpdateTime(LocalDateTime.now());
        roleMapper.insert(role);
        bindMenus(role.getId(), req.getMenuIds());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, RoleSaveRequest req) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException("角色不存在");
        }
        role.setRoleName(req.getRoleName());
        role.setDescription(req.getDescription());
        if (req.getDataScope() != null) {
            role.setDataScope(req.getDataScope());
        }
        if (req.getStatus() != null) {
            role.setStatus(req.getStatus());
        }
        role.setUpdateTime(LocalDateTime.now());
        roleMapper.updateById(role);
        if (req.getMenuIds() != null) {
            bindMenus(id, req.getMenuIds());
        }
    }

    @Override
    public void delete(Long id) {
        if (id == 1L) {
            throw new BusinessException("不能删除超级管理员角色");
        }
        roleMapper.deleteById(id);
    }

    private void bindMenus(Long roleId, List<Long> menuIds) {
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleId, roleId));
        if (menuIds != null) {
            for (Long menuId : menuIds) {
                roleMenuMapper.insert(new SysRoleMenu(null, roleId, menuId));
            }
        }
    }

    private List<SysMenu> buildTree(List<SysMenu> all, Long parentId) {
        List<SysMenu> list = new ArrayList<>();
        for (SysMenu m : all) {
            if (Objects.equals(m.getParentId(), parentId)) {
                m.setChildren(buildTree(all, m.getId()));
                list.add(m);
            }
        }
        return list;
    }
}
