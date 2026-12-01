package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.entity.SysAnnouncement;
import com.nexops.service.SysAnnouncementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "系统运维公告栏")
@RestController
@RequestMapping("/api/announcements")
@RequiredArgsConstructor
public class SysAnnouncementController {

    private final SysAnnouncementService announcementService;

    @Operation(summary = "分页查询公告（置顶优先，普通员工仅看已发布）")
    @PreAuthorize("hasAuthority('notice:list')")
    @GetMapping
    public Result<PageResult<SysAnnouncement>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String level) {
        return Result.ok(announcementService.page(current, size, keyword, level));
    }

    @Operation(summary = "新增/发布公告")
    @PreAuthorize("hasAuthority('notice:edit')")
    @AuditLog(module = "运维公告", action = "发布公告")
    @PostMapping
    public Result<SysAnnouncement> create(@RequestBody SysAnnouncement req) {
        return Result.ok(announcementService.create(req));
    }

    @Operation(summary = "编辑公告")
    @PreAuthorize("hasAuthority('notice:edit')")
    @AuditLog(module = "运维公告", action = "编辑公告")
    @PutMapping("/{id}")
    public Result<SysAnnouncement> update(@PathVariable Long id, @RequestBody SysAnnouncement req) {
        return Result.ok(announcementService.update(id, req));
    }

    @Operation(summary = "删除公告（逻辑删除）")
    @PreAuthorize("hasAuthority('notice:edit')")
    @AuditLog(module = "运维公告", action = "删除公告")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        announcementService.delete(id);
        return Result.ok();
    }
}
