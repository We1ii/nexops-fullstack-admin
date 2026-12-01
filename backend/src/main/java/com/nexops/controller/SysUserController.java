package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.dto.UserSaveRequest;
import com.nexops.service.SysUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;
import java.util.Map;

@Tag(name = "系统用户管理")
@RestController
@RequestMapping("/api/system/users")
@RequiredArgsConstructor
public class SysUserController {

    private final SysUserService userService;

    @Operation(summary = "分页查询用户列表")
    @PreAuthorize("hasAuthority('sys:user:list')")
    @GetMapping
    public Result<PageResult<Map<String, Object>>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) Integer status) {
        return Result.ok(userService.page(current, size, keyword, department, status));
    }

    @Operation(summary = "获取简洁用户下拉列表（用于工单派单、资产领用、值班排班）")
    @GetMapping("/options")
    public Result<List<Map<String, Object>>> options() {
        return Result.ok(userService.listActiveOptions());
    }

    @Operation(summary = "新增用户")
    @PreAuthorize("hasAuthority('sys:user:edit')")
    @AuditLog(module = "用户管理", action = "新增用户")
    @PostMapping
    public Result<Void> create(@Valid @RequestBody UserSaveRequest req) {
        userService.create(req);
        return Result.ok();
    }

    @Operation(summary = "更新用户")
    @PreAuthorize("hasAuthority('sys:user:edit')")
    @AuditLog(module = "用户管理", action = "更新用户")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody UserSaveRequest req) {
        userService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除用户")
    @PreAuthorize("hasAuthority('sys:user:edit')")
    @AuditLog(module = "用户管理", action = "删除用户")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        userService.delete(id);
        return Result.ok();
    }
}
