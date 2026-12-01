package com.nexops.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.audit.AuditLog;
import com.nexops.common.BusinessException;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.entity.SysAnnouncement;
import com.nexops.mapper.SysAnnouncementMapper;
import com.nexops.security.LoginUser;
import com.nexops.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@Tag(name="系统运维公告栏")
@RestController
@RequestMapping("/api/announcements")
@RequiredArgsConstructor
public class SysAnnouncementController {
    private final  SysAnnouncementMapper announcementMapper;

    @GetMapping
    @PreAuthorize("hasAuthority('notice:list')")
    @Operation(summary = "分页查询公告（置顶优先，普通员工仅看已发布）")
    public  Result<PageResult<SysAnnouncement>> sysAnnouncement(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String level
    ){
        LambdaQueryWrapper<SysAnnouncement> qw = new LambdaQueryWrapper<>();

        if (StringUtils.hasText(keyword)) {
            qw.like(SysAnnouncement::getTitle, keyword);
        }
        if (StringUtils.hasText(level)) {
            qw.eq(SysAnnouncement::getLevel, level);
        }
        // 关键逻辑：如果没有 notice:edit 权限（如普通员工），强制只查 status = 1（已发布）
        LoginUser currentUser = SecurityUtils.getCurrentUser();
        if (!currentUser.getPermissions().contains("notice:edit")) {
            qw.eq(SysAnnouncement::getStatus, 1);
        }
        qw.orderByDesc(SysAnnouncement::getPinned,SysAnnouncement::getId);

        Page<SysAnnouncement> page = announcementMapper.selectPage(new Page<>(current, size), qw);
        return Result.ok(PageResult.of(page));
    }

    @PostMapping
    @Operation(summary = "新增/发布公告")
    @AuditLog(module = "运维公告", action = "发布公告")
    @PreAuthorize("hasAuthority('notice:edit')")
    public Result<SysAnnouncement> create(@RequestBody SysAnnouncement req) {
        if (!StringUtils.hasText(req.getTitle()) || !StringUtils.hasText(req.getContent())) {
            throw new BusinessException("公告标题和正文不能为空");
        }
        req.setId(null);
        if (!StringUtils.hasText(req.getLevel())) req.setLevel("INFO");
        if (req.getPinned() == null) req.setPinned(0);
        if (req.getStatus() == null) req.setStatus(1);
        req.setAuthorName(SecurityUtils.getCurrentUser().getUser().getNickname());
        req.setCreateTime(LocalDateTime.now());
        announcementMapper.insert(req);
        return Result.ok(req);
    }

    @Operation(summary = "编辑公告")
    @PreAuthorize("hasAuthority('notice:edit')")
    @AuditLog(module = "运维公告", action = "编辑公告")
    @PutMapping("/{id}")
    public Result<SysAnnouncement> update(@PathVariable Long id, @RequestBody SysAnnouncement req) {
        SysAnnouncement existing = announcementMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException("公告不存在");
        }

        existing.setTitle(req.getTitle());
        existing.setContent(req.getContent());
        if (StringUtils.hasText(req.getLevel())) existing.setLevel(req.getLevel());
        if (req.getPinned() != null) existing.setPinned(req.getPinned());
        if (req.getStatus() != null) existing.setStatus(req.getStatus());

        announcementMapper.updateById(existing);
        return Result.ok(existing);
    }

    @Operation(summary = "删除公告（逻辑删除）")
    @PreAuthorize("hasAuthority('notice:edit')")
    @AuditLog(module = "运维公告", action = "删除公告")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        announcementMapper.deleteById(id);
        return Result.ok();
    }
}