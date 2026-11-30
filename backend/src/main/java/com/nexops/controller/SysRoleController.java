package com.nexops.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexops.audit.AuditLog;
import com.nexops.common.BusinessException;
import com.nexops.common.Result;
import com.nexops.dto.RoleSaveRequest;
import com.nexops.entity.SysMenu;
import com.nexops.entity.SysRole;
import com.nexops.entity.SysRoleMenu;
import com.nexops.mapper.SysMenuMapper;
import com.nexops.mapper.SysRoleMapper;
import com.nexops.mapper.SysRoleMenuMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Tag(name = "角色与权限管理")
@RestController
@RequestMapping("/api/system/roles")
@RequiredArgsConstructor
public class SysRoleController {

    private final SysRoleMapper roleMapper;
    private final SysMenuMapper menuMapper;
    private final SysRoleMenuMapper roleMenuMapper;

    @Operation(summary = "查询角色列表（含已分配菜单ID）")
    @PreAuthorize("hasAuthority('sys:role:list') or hasAuthority('sys:user:list')")
    @GetMapping
    public Result<List<Map<String, Object>>> list() {
        List<SysRole> roles = roleMapper.selectList(new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getId));
        List<Map<String, Object>> result = roles.stream().map(role -> {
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
        return Result.ok(result);
    }

    @Operation(summary = "查询全部菜单权限树")
    @PreAuthorize("hasAuthority('sys:role:list')")
    @GetMapping("/menus")
    public Result<List<SysMenu>> menuTree() {
        List<SysMenu> all = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                .orderByAsc(SysMenu::getSortOrder, SysMenu::getId));
        return Result.ok(buildTree(all, 0L));
    }

    @Operation(summary = "新增角色")
    @PreAuthorize("hasAuthority('sys:role:edit')")
    @AuditLog(module = "角色权限", action = "新增角色")
    @PostMapping
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> create(@Valid @RequestBody RoleSaveRequest req) {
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
        return Result.ok();
    }

    @Operation(summary = "更新角色与权限绑定")
    @PreAuthorize("hasAuthority('sys:role:edit')")
    @AuditLog(module = "角色权限", action = "更新角色权限")
    @PutMapping("/{id}")
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody RoleSaveRequest req) {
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
        return Result.ok();
    }

    @Operation(summary = "删除角色")
    @PreAuthorize("hasAuthority('sys:role:edit')")
    @AuditLog(module = "角色权限", action = "删除角色")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        if (id == 1L) {
            throw new BusinessException("不能删除超级管理员角色");
        }
        roleMapper.deleteById(id);
        return Result.ok();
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
