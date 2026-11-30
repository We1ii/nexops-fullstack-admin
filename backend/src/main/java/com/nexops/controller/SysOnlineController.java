package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.Result;
import com.nexops.security.TokenSessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@Tag(name = "在线用户与会话监控")
@RestController
@RequestMapping("/api/system/online")
@RequiredArgsConstructor
public class SysOnlineController {

    private final TokenSessionService tokenSessionService;

    @Operation(summary = "查询当前在线会话列表")
    @PreAuthorize("hasAuthority('sys:user:list')")
    @GetMapping
    public Result<Map<String, Object>> list() {
        Map<String, Object> data = new HashMap<>();
        data.put("storageMode", tokenSessionService.getStorageMode());
        data.put("sessions", tokenSessionService.listOnlineSessions());
        return Result.ok(data);
    }

    @Operation(summary = "强制踢出指定在线会话（拉黑 JWT）")
    @PreAuthorize("hasAuthority('sys:user:edit')")
    @AuditLog(module = "在线用户", action = "强制踢人下线")
    @DeleteMapping("/{jti}")
    public Result<Void> forceLogout(@PathVariable String jti) {
        tokenSessionService.invalidateSession(jti);
        return Result.ok();
    }
}
