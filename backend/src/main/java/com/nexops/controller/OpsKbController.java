package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.entity.OpsKbArticle;
import com.nexops.service.OpsKbService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@Tag(name = "运维知识库")
@RestController
@RequestMapping("/api/kb")
@RequiredArgsConstructor
public class OpsKbController {

    private final OpsKbService kbService;

    @Operation(summary = "分页检索知识库文档")
    @PreAuthorize("hasAuthority('kb:list')")
    @GetMapping
    public Result<PageResult<OpsKbArticle>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category) {
        return Result.ok(kbService.page(current, size, keyword, category));
    }

    @Operation(summary = "查看文档详情（自动累加阅读量）")
    @PreAuthorize("hasAuthority('kb:list')")
    @GetMapping("/{id}")
    public Result<OpsKbArticle> detail(@PathVariable Long id) {
        return Result.ok(kbService.detail(id));
    }

    @Operation(summary = "新建知识库文档")
    @PreAuthorize("hasAuthority('kb:edit')")
    @AuditLog(module = "运维知识库", action = "新建文档")
    @PostMapping
    public Result<OpsKbArticle> create(@RequestBody OpsKbArticle req) {
        return Result.ok(kbService.create(req));
    }

    @Operation(summary = "更新知识库文档")
    @PreAuthorize("hasAuthority('kb:edit')")
    @AuditLog(module = "运维知识库", action = "更新文档")
    @PutMapping("/{id}")
    public Result<OpsKbArticle> update(@PathVariable Long id, @RequestBody OpsKbArticle req) {
        return Result.ok(kbService.update(id, req));
    }

    @Operation(summary = "删除知识库文档")
    @PreAuthorize("hasAuthority('kb:edit')")
    @AuditLog(module = "运维知识库", action = "删除文档")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        kbService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "从已解决/已关闭工单一键沉淀为知识库文档")
    @PreAuthorize("hasAuthority('kb:edit')")
    @AuditLog(module = "运维知识库", action = "工单沉淀为知识库")
    @PostMapping("/from-ticket/{ticketId}")
    public Result<OpsKbArticle> createFromTicket(@PathVariable Long ticketId) {
        return Result.ok(kbService.createFromTicket(ticketId));
    }

    @Operation(summary = "上传并自动解析 MD/TXT/PDF 文档入库（供 RAG 检索）")
    @PreAuthorize("hasAuthority('kb:edit')")
    @AuditLog(module = "运维知识库", action = "上传解析知识文档")
    @PostMapping("/import")
    public Result<OpsKbArticle> importFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String tags) {
        return Result.ok(kbService.importFile(file, title, category, tags));
    }

    @Operation(summary = "批量上传并逐个解析 MD/TXT/PDF 文档入库（最多 5 个）")
    @PreAuthorize("hasAuthority('kb:edit')")
    @AuditLog(module = "运维知识库", action = "批量上传解析知识文档")
    @PostMapping("/import-batch")
    public Result<Map<String, Object>> importFiles(
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String tags) {
        return Result.ok(kbService.importFiles(files, category, tags));
    }
}
