package com.nexops.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexops.common.Result;
import com.nexops.entity.SysNotice;
import com.nexops.mapper.SysNoticeMapper;
import com.nexops.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "站内信与实时通知")
@RestController
@RequestMapping("/api/notices")
@RequiredArgsConstructor
public class SysNoticeController {

    private final SysNoticeMapper noticeMapper;

    @Operation(summary = "查询当前用户的最近通知及未读数")
    @GetMapping
    public Result<Map<String, Object>> list() {
        Long uid = SecurityUtils.getCurrentUser().getUserId();
        List<SysNotice> list = noticeMapper.selectList(new LambdaQueryWrapper<SysNotice>()
                .eq(SysNotice::getUserId, uid)
                .orderByDesc(SysNotice::getId)
                .last("LIMIT 30"));
        long unread = noticeMapper.selectCount(new LambdaQueryWrapper<SysNotice>()
                .eq(SysNotice::getUserId, uid)
                .eq(SysNotice::getIsRead, 0));

        Map<String, Object> data = new HashMap<>();
        data.put("records", list);
        data.put("unreadCount", unread);
        return Result.ok(data);
    }

    @Operation(summary = "标记单条通知已读")
    @PutMapping("/{id}/read")
    public Result<Void> markRead(@PathVariable Long id) {
        Long uid = SecurityUtils.getCurrentUser().getUserId();
        noticeMapper.update(null, new LambdaUpdateWrapper<SysNotice>()
                .eq(SysNotice::getId, id)
                .eq(SysNotice::getUserId, uid)
                .set(SysNotice::getIsRead, 1));
        return Result.ok();
    }

    @Operation(summary = "全部标记已读")
    @PutMapping("/read-all")
    public Result<Void> markAllRead() {
        Long uid = SecurityUtils.getCurrentUser().getUserId();
        noticeMapper.update(null, new LambdaUpdateWrapper<SysNotice>()
                .eq(SysNotice::getUserId, uid)
                .eq(SysNotice::getIsRead, 0)
                .set(SysNotice::getIsRead, 1));
        return Result.ok();
    }
}
