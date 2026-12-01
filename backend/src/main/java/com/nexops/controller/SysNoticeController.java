package com.nexops.controller;

import com.nexops.common.Result;
import com.nexops.service.NoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "站内信与实时通知")
@RestController
@RequestMapping("/api/notices")
@RequiredArgsConstructor
public class SysNoticeController {

    private final NoticeService noticeService;

    @Operation(summary = "查询当前用户的最近通知及未读数")
    @GetMapping
    public Result<Map<String, Object>> list() {
        return Result.ok(noticeService.listMyNotices());
    }

    @Operation(summary = "标记单条通知已读")
    @PutMapping("/{id}/read")
    public Result<Void> markRead(@PathVariable Long id) {
        noticeService.markRead(id);
        return Result.ok();
    }

    @Operation(summary = "全部标记已读")
    @PutMapping("/read-all")
    public Result<Void> markAllRead() {
        noticeService.markAllRead();
        return Result.ok();
    }
}
