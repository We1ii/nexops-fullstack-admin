package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.Result;
import com.nexops.dto.RoleSaveRequest;
import com.nexops.entity.SysMenu;
import com.nexops.service.SysRoleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;
import java.util.Map;

@Tag(name = "角色与权限管理")
@RestController
@RequestMapping("/api/system/roles")
@RequiredArgsConstructor
public class SysRoleController {

    private final SysRoleService roleService;

    @Operation(summary = "查询角色列表（含已分配菜单ID）")
    @PreAuthorize("hasAuthority('sys:role:list') or hasAuthority('sys:user:list')")
    @GetMapping
    public Result<List<Map<String, Object>>> list() {
        return Result.ok(roleService.listAllWithMenus());
    }

    @Operation(summary = "查询全部菜单权限树")
    @PreAuthorize("hasAuthority('sys:role:list')")
    @GetMapping("/menus")
    public Result<List<SysMenu>> menuTree() {
        return Result.ok(roleService.menuTree());
    }

    @Operation(summary = "新增角色")
    @PreAuthorize("hasAuthority('sys:role:edit')")
    @AuditLog(module = "角色权限", action = "新增角色")
    @PostMapping
    public Result<Void> create(@Valid @RequestBody RoleSaveRequest req) {
        roleService.create(req);
        return Result.ok();
    }

    @Operation(summary = "更新角色与权限绑定")
    @PreAuthorize("hasAuthority('sys:role:edit')")
    @AuditLog(module = "角色权限", action = "更新角色权限")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody RoleSaveRequest req) {
        roleService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除角色")
    @PreAuthorize("hasAuthority('sys:role:edit')")
    @AuditLog(module = "角色权限", action = "删除角色")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        roleService.delete(id);
        return Result.ok();
    }
}
