package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.Result;
import com.nexops.dto.LoginRequest;
import com.nexops.dto.PasswordChangeRequest;
import com.nexops.dto.ProfileUpdateRequest;
import com.nexops.limit.RateLimit;
import com.nexops.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.Map;

@Tag(name = "认证与权限中心")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        return Result.ok(authService.health());
    }

    @Operation(summary = "账号密码登录（含防爆破锁定与在线会话登记）")
    @RateLimit(keyPrefix = "login", seconds = 60, maxCount = 20, message = "登录请求过于频繁，请 1 分钟后再试")
    @AuditLog(module = "认证中心", action = "用户登录")
    @PostMapping("/auth/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpReq) {
        return Result.ok(authService.login(request, httpReq.getRemoteAddr()));
    }

    @Operation(summary = "主动安全登出（将当前 JWT 加入黑名单）")
    @AuditLog(module = "认证中心", action = "退出登录")
    @PostMapping("/auth/logout")
    public Result<Void> logout(HttpServletRequest request) {
        authService.logout(request.getHeader("Authorization"));
        return Result.ok();
    }

    @Operation(summary = "获取当前登录用户信息与菜单权限")
    @GetMapping("/auth/me")
    public Result<Map<String, Object>> me() {
        return Result.ok(authService.currentUserProfile());
    }

    @Operation(summary = "更新当前用户个人资料")
    @AuditLog(module = "个人中心", action = "更新个人资料")
    @PutMapping("/auth/profile")
    public Result<Map<String, Object>> updateProfile(@Valid @RequestBody ProfileUpdateRequest req) {
        return Result.ok(authService.updateProfile(req));
    }

    @Operation(summary = "修改当前用户密码")
    @AuditLog(module = "个人中心", action = "修改登录密码")
    @PutMapping("/auth/password")
    public Result<Void> changePassword(@Valid @RequestBody PasswordChangeRequest req) {
        authService.changePassword(req);
        return Result.ok();
    }
}
