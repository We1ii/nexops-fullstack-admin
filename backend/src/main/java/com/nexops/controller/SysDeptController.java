package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.Result;
import com.nexops.entity.SysDept;
import com.nexops.service.SysDeptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "部门组织架构管理")
@RestController
@RequestMapping("/api/system/depts")
@RequiredArgsConstructor
public class SysDeptController {

    private final SysDeptService deptService;

    @Operation(summary = "查询部门树（支持按名称模糊搜索）")
    @GetMapping("/tree")
    public Result<List<SysDept>> tree(@RequestParam(required = false) String keyword) {
        return Result.ok(deptService.tree(keyword));
    }

    @Operation(summary = "新增部门")
    @PreAuthorize("hasAuthority('sys:dept:edit')")
    @AuditLog(module = "部门架构", action = "新增部门")
    @PostMapping
    public Result<SysDept> create(@RequestBody SysDept req) {
        return Result.ok(deptService.create(req));
    }

    @Operation(summary = "更新部门")
    @PreAuthorize("hasAuthority('sys:dept:edit')")
    @AuditLog(module = "部门架构", action = "更新部门")
    @PutMapping("/{id}")
    public Result<SysDept> update(@PathVariable Long id, @RequestBody SysDept req) {
        return Result.ok(deptService.update(id, req));
    }

    @Operation(summary = "删除部门")
    @PreAuthorize("hasAuthority('sys:dept:edit')")
    @AuditLog(module = "部门架构", action = "删除部门")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        deptService.delete(id);
        return Result.ok();
    }
}
