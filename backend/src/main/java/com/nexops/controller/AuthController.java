package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.Result;
import com.nexops.dto.LoginRequest;
import com.nexops.entity.SysMenu;
import com.nexops.mapper.SysMenuMapper;
import com.nexops.security.JwtTokenProvider;
import com.nexops.security.LoginUser;
import com.nexops.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.*;
import java.util.stream.Collectors;

@Tag(name = "认证与权限中心")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final SysMenuMapper menuMapper;

    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        Map<String, Object> data = new HashMap<>();
        data.put("status", "UP");
        data.put("service", "nexops-admin");
        return Result.ok(data);
    }

    @Operation(summary = "账号密码登录")
    @AuditLog(module = "认证中心", action = "用户登录")
    @PostMapping("/auth/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
        SecurityContextHolder.getContext().setAuthentication(auth);
        LoginUser loginUser = (LoginUser) auth.getPrincipal();
        String token = jwtTokenProvider.generateToken(loginUser.getUserId(), loginUser.getUsername());

        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("user", buildUserProfile(loginUser));
        return Result.ok(data);
    }

    @Operation(summary = "获取当前登录用户信息与菜单权限")
    @GetMapping("/auth/me")
    public Result<Map<String, Object>> me() {
        LoginUser loginUser = SecurityUtils.getCurrentUser();
        return Result.ok(buildUserProfile(loginUser));
    }

    private Map<String, Object> buildUserProfile(LoginUser loginUser) {
        List<SysMenu> allMenus = menuMapper.selectMenusByUserId(loginUser.getUserId());
        List<SysMenu> navMenus = allMenus.stream()
                .filter(m -> !"BUTTON".equals(m.getMenuType()) && (m.getVisible() == null || m.getVisible() == 1))
                .collect(Collectors.toList());

        Map<String, Object> profile = new HashMap<>();
        profile.put("id", loginUser.getUserId());
        profile.put("username", loginUser.getUsername());
        profile.put("nickname", loginUser.getUser().getNickname());
        profile.put("department", loginUser.getUser().getDepartment());
        profile.put("email", loginUser.getUser().getEmail());
        profile.put("roles", loginUser.getRoles());
        profile.put("permissions", loginUser.getPermissions());
        profile.put("menus", buildMenuTree(navMenus, 0L));
        return profile;
    }

    private List<SysMenu> buildMenuTree(List<SysMenu> list, Long parentId) {
        List<SysMenu> tree = new ArrayList<>();
        for (SysMenu menu : list) {
            if (Objects.equals(menu.getParentId(), parentId)) {
                menu.setChildren(buildMenuTree(list, menu.getId()));
                tree.add(menu);
            }
        }
        return tree;
    }
}
