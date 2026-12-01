package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.dto.TicketAcceptRequest;
import com.nexops.dto.TicketCommentRequest;
import com.nexops.dto.TicketCreateRequest;
import com.nexops.dto.TicketTransitionRequest;
import com.nexops.entity.OpsTicket;
import com.nexops.entity.OpsTicketAttachment;
import com.nexops.entity.OpsTicketComment;
import com.nexops.limit.RateLimit;
import com.nexops.service.OpsTicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.Valid;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Tag(name = "工单流转中心")
@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class OpsTicketController {

    private final OpsTicketService ticketService;

    @Operation(summary = "分页查询工单列表（支持数据权限与 scope=mine|assigned）")
    @PreAuthorize("hasAuthority('ticket:list')")
    @GetMapping
    public Result<PageResult<OpsTicket>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String scope) {
        return Result.ok(ticketService.page(current, size, keyword, status, priority, category, scope));
    }

    @Operation(summary = "查看工单详情、附件与处理时间线")
    @PreAuthorize("hasAuthority('ticket:list')")
    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(ticketService.detail(id));
    }

    @Operation(summary = "创建工单（含防重提交限流与实时消息推送）")
    @PreAuthorize("hasAuthority('ticket:create')")
    @RateLimit(keyPrefix = "ticket_create", seconds = 10, maxCount = 5, message = "提交工单过于频繁，请稍后再试")
    @AuditLog(module = "工单中心", action = "创建工单")
    @PostMapping
    public Result<OpsTicket> create(@Valid @RequestBody TicketCreateRequest req) {
        return Result.ok(ticketService.create(req));
    }

    @Operation(summary = "工单状态流转 / 派单处理")
    @PreAuthorize("hasAuthority('ticket:handle')")
    @AuditLog(module = "工单中心", action = "工单状态流转")
    @PostMapping("/{id}/transition")
    public Result<OpsTicket> transition(@PathVariable Long id, @Valid @RequestBody TicketTransitionRequest req) {
        return Result.ok(ticketService.transition(id, req));
    }

    @Operation(summary = "申请人验收评价（确认关闭并评分，或打回重做）")
    @PreAuthorize("hasAuthority('ticket:list')")
    @AuditLog(module = "工单中心", action = "申请人验收评价")
    @PostMapping("/{id}/accept")
    public Result<OpsTicket> accept(@PathVariable Long id, @Valid @RequestBody TicketAcceptRequest req) {
        return Result.ok(ticketService.accept(id, req));
    }

    @Operation(summary = "添加工单评论")
    @PreAuthorize("hasAuthority('ticket:list')")
    @AuditLog(module = "工单中心", action = "工单评论")
    @PostMapping("/{id}/comments")
    public Result<OpsTicketComment> addComment(@PathVariable Long id, @Valid @RequestBody TicketCommentRequest req) {
        return Result.ok(ticketService.addComment(id, req));
    }

    @Operation(summary = "上传工单附件（截图/日志/文档，最大 10MB）")
    @PreAuthorize("hasAuthority('ticket:list')")
    @AuditLog(module = "工单中心", action = "上传工单附件")
    @PostMapping("/{id}/attachments")
    public Result<OpsTicketAttachment> uploadAttachment(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        return Result.ok(ticketService.uploadAttachment(id, file));
    }

    @Operation(summary = "下载工单附件")
    @PreAuthorize("hasAuthority('ticket:list')")
    @GetMapping("/attachments/{attachmentId}/download")
    public ResponseEntity<Resource> downloadAttachment(@PathVariable Long attachmentId) throws IOException {
        OpsTicketService.AttachmentDownload download = ticketService.loadAttachment(attachmentId);
        OpsTicketAttachment att = download.getMeta();
        String encoded = URLEncoder.encode(att.getFileName(), StandardCharsets.UTF_8.name()).replace("+", "%20");
        MediaType mediaType = StringUtils.hasText(att.getContentType())
                ? MediaType.parseMediaType(att.getContentType())
                : MediaType.APPLICATION_OCTET_STREAM;
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .body(download.getResource());
    }
}
