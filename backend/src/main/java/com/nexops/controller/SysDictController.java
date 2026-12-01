package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.Result;
import com.nexops.entity.SysDictData;
import com.nexops.entity.SysDictType;
import com.nexops.service.SysDictService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "数据字典管理")
@RestController
@RequestMapping("/api/system/dicts")
@RequiredArgsConstructor
public class SysDictController {

    private final SysDictService dictService;

    @Operation(summary = "查询字典类型列表")
    @PreAuthorize("hasAuthority('sys:dict:list')")
    @GetMapping("/types")
    public Result<List<SysDictType>> listTypes(@RequestParam(required = false) String keyword) {
        return Result.ok(dictService.listTypes(keyword));
    }

    @Operation(summary = "新增字典类型")
    @PreAuthorize("hasAuthority('sys:dict:edit')")
    @AuditLog(module = "数据字典", action = "新增字典类型")
    @PostMapping("/types")
    public Result<SysDictType> createType(@RequestBody SysDictType req) {
        return Result.ok(dictService.createType(req));
    }

    @Operation(summary = "更新字典类型")
    @PreAuthorize("hasAuthority('sys:dict:edit')")
    @AuditLog(module = "数据字典", action = "更新字典类型")
    @PutMapping("/types/{id}")
    public Result<SysDictType> updateType(@PathVariable Long id, @RequestBody SysDictType req) {
        return Result.ok(dictService.updateType(id, req));
    }

    @Operation(summary = "删除字典类型及其字典项")
    @PreAuthorize("hasAuthority('sys:dict:edit')")
    @AuditLog(module = "数据字典", action = "删除字典类型")
    @DeleteMapping("/types/{id}")
    public Result<Void> deleteType(@PathVariable Long id) {
        dictService.deleteType(id);
        return Result.ok();
    }

    @Operation(summary = "按字典类型查询启用的字典项（所有登录用户可用）")
    @GetMapping("/data/{dictType}")
    public Result<List<SysDictData>> listDataByType(
            @PathVariable String dictType,
            @RequestParam(defaultValue = "false") boolean includeDisabled) {
        return Result.ok(dictService.listDataByType(dictType, includeDisabled));
    }

    @Operation(summary = "新增字典项")
    @PreAuthorize("hasAuthority('sys:dict:edit')")
    @AuditLog(module = "数据字典", action = "新增字典项")
    @PostMapping("/data")
    public Result<SysDictData> createData(@RequestBody SysDictData req) {
        return Result.ok(dictService.createData(req));
    }

    @Operation(summary = "更新字典项")
    @PreAuthorize("hasAuthority('sys:dict:edit')")
    @AuditLog(module = "数据字典", action = "更新字典项")
    @PutMapping("/data/{id}")
    public Result<SysDictData> updateData(@PathVariable Long id, @RequestBody SysDictData req) {
        return Result.ok(dictService.updateData(id, req));
    }

    @Operation(summary = "删除字典项")
    @PreAuthorize("hasAuthority('sys:dict:edit')")
    @AuditLog(module = "数据字典", action = "删除字典项")
    @DeleteMapping("/data/{id}")
    public Result<Void> deleteData(@PathVariable Long id) {
        dictService.deleteData(id);
        return Result.ok();
    }
}
