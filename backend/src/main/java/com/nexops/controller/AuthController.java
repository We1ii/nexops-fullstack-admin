package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.BusinessException;
import com.nexops.common.Result;
import com.nexops.dto.LoginRequest;
import com.nexops.dto.PasswordChangeRequest;
import com.nexops.dto.ProfileUpdateRequest;
import com.nexops.entity.SysMenu;
import com.nexops.entity.SysUser;
import com.nexops.mapper.SysMenuMapper;
import com.nexops.mapper.SysUserMapper;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.time.LocalDateTime;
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
    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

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

    @Operation(summary = "更新当前用户个人资料")
    @AuditLog(module = "个人中心", action = "更新个人资料")
    @PutMapping("/auth/profile")
    public Result<Map<String, Object>> updateProfile(@Valid @RequestBody ProfileUpdateRequest req) {
        LoginUser loginUser = SecurityUtils.getCurrentUser();
        SysUser user = userMapper.selectById(loginUser.getUserId());
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        user.setNickname(req.getNickname());
        user.setEmail(req.getEmail());
        user.setPhone(req.getPhone());
        if (req.getDepartment() != null) {
            user.setDepartment(req.getDepartment());
        }
        user.setUpdateTime(LocalDateTime.now());
        userMapper.updateById(user);
        loginUser.getUser().setNickname(user.getNickname());
        loginUser.getUser().setEmail(user.getEmail());
        loginUser.getUser().setPhone(user.getPhone());
        loginUser.getUser().setDepartment(user.getDepartment());
        return Result.ok(buildUserProfile(loginUser));
    }

    @Operation(summary = "修改当前用户密码")
    @AuditLog(module = "个人中心", action = "修改登录密码")
    @PutMapping("/auth/password")
    public Result<Void> changePassword(@Valid @RequestBody PasswordChangeRequest req) {
        LoginUser loginUser = SecurityUtils.getCurrentUser();
        SysUser user = userMapper.selectById(loginUser.getUserId());
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        if (!passwordEncoder.matches(req.getOldPassword(), user.getPassword())) {
            throw new BusinessException("原密码输入不正确");
        }
        user.setPassword(passwordEncoder.encode(req.getNewPassword()));
        user.setUpdateTime(LocalDateTime.now());
        userMapper.updateById(user);
        return Result.ok();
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
        profile.put("phone", loginUser.getUser().getPhone());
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
