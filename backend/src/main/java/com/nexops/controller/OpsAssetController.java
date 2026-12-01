package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.dto.AssetActionRequest;
import com.nexops.dto.AssetSaveRequest;
import com.nexops.entity.OpsAsset;
import com.nexops.entity.OpsAssetLog;
import com.nexops.service.OpsAssetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.Valid;
import java.util.List;
import java.util.Map;

@Tag(name = "IT 资产管理")
@RestController
@RequestMapping("/api/assets")
@RequiredArgsConstructor
public class OpsAssetController {

    private final OpsAssetService assetService;

    @Operation(summary = "分页查询资产（支持数据权限与 scope=mine）")
    @PreAuthorize("hasAuthority('asset:list')")
    @GetMapping
    public Result<PageResult<OpsAsset>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String scope) {
        return Result.ok(assetService.page(current, size, keyword, category, status, scope));
    }

    @Operation(summary = "获取资产下拉列表（供工单/巡检关联使用）")
    @GetMapping("/options")
    public Result<List<OpsAsset>> options() {
        return Result.ok(assetService.listActiveOptions());
    }

    @Operation(summary = "新增资产")
    @PreAuthorize("hasAuthority('asset:edit')")
    @AuditLog(module = "资产管理", action = "新增资产")
    @PostMapping
    public Result<OpsAsset> create(@Valid @RequestBody AssetSaveRequest req) {
        return Result.ok(assetService.create(req));
    }

    @Operation(summary = "更新资产")
    @PreAuthorize("hasAuthority('asset:edit')")
    @AuditLog(module = "资产管理", action = "更新资产")
    @PutMapping("/{id}")
    public Result<OpsAsset> update(@PathVariable Long id, @Valid @RequestBody AssetSaveRequest req) {
        return Result.ok(assetService.update(id, req));
    }

    @Operation(summary = "删除资产")
    @PreAuthorize("hasAuthority('asset:delete')")
    @AuditLog(module = "资产管理", action = "删除资产")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        assetService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "查看资产全生命周期流转履历")
    @PreAuthorize("hasAuthority('asset:list')")
    @GetMapping("/{id}/logs")
    public Result<List<OpsAssetLog>> logs(@PathVariable Long id) {
        return Result.ok(assetService.listLogs(id));
    }

    @Operation(summary = "资产状态流转（领用/归还/送修/修复/报废，含乐观锁）")
    @PreAuthorize("hasAuthority('asset:edit')")
    @AuditLog(module = "资产管理", action = "资产状态流转")
    @PostMapping("/{id}/action")
    public Result<OpsAsset> action(@PathVariable Long id, @Valid @RequestBody AssetActionRequest req) {
        return Result.ok(assetService.executeAction(id, req));
    }

    @Operation(summary = "下载 EasyExcel 资产批量导入模板 (.xlsx)")
    @PreAuthorize("hasAuthority('asset:list')")
    @GetMapping("/import-template")
    public ResponseEntity<byte[]> downloadImportTemplate() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"nexops-asset-template.xlsx\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(assetService.buildImportTemplate());
    }

    @Operation(summary = "EasyExcel 批量导入资产（逐行校验并返回明细报告）")
    @PreAuthorize("hasAuthority('asset:edit')")
    @AuditLog(module = "资产管理", action = "Excel 批量导入资产")
    @PostMapping("/import")
    public Result<Map<String, Object>> importExcel(@RequestParam("file") MultipartFile file) {
        return Result.ok(assetService.importExcel(file));
    }

    @Operation(summary = "导出资产清单 CSV")
    @PreAuthorize("hasAuthority('asset:list')")
    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"nexops-assets.csv\"")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(assetService.exportCsv(keyword, category, status));
    }
}
