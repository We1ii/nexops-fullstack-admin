package com.nexops.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.audit.AuditLog;
import com.nexops.common.BusinessException;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.dto.UserSaveRequest;
import com.nexops.entity.OpsAsset;
import com.nexops.entity.SysRole;
import com.nexops.entity.SysUser;
import com.nexops.entity.SysUserRole;
import com.nexops.mapper.OpsAssetMapper;
import com.nexops.mapper.SysRoleMapper;
import com.nexops.mapper.SysUserMapper;
import com.nexops.mapper.SysUserRoleMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Tag(name = "系统用户管理")
@RestController
@RequestMapping("/api/system/users")
@RequiredArgsConstructor
public class SysUserController {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final OpsAssetMapper assetMapper;
    private final PasswordEncoder passwordEncoder;

    @Operation(summary = "分页查询用户列表")
    @PreAuthorize("hasAuthority('sys:user:list')")
    @GetMapping
    public Result<PageResult<Map<String, Object>>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) Integer status) {

        LambdaQueryWrapper<SysUser> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(SysUser::getUsername, keyword)
                    .or().like(SysUser::getNickname, keyword)
                    .or().like(SysUser::getDepartment, keyword));
        }
        if (StringUtils.hasText(department)) {
            qw.eq(SysUser::getDepartment, department);
        }
        if (status != null) {
            qw.eq(SysUser::getStatus, status);
        }
        qw.orderByDesc(SysUser::getId);

        Page<SysUser> page = userMapper.selectPage(new Page<>(current, size), qw);
        List<Map<String, Object>> rows = page.getRecords().stream().map(u -> {
            List<SysRole> roles = roleMapper.selectRolesByUserId(u.getId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("username", u.getUsername());
            m.put("nickname", u.getNickname());
            m.put("email", u.getEmail());
            m.put("phone", u.getPhone());
            m.put("department", u.getDepartment());
            m.put("status", u.getStatus());
            m.put("createTime", u.getCreateTime());
            m.put("roles", roles);
            m.put("roleIds", roles.stream().map(SysRole::getId).collect(Collectors.toList()));
            return m;
        }).collect(Collectors.toList());

        return Result.ok(new PageResult<>(rows, page.getTotal(), page.getCurrent(), page.getSize()));
    }

    @Operation(summary = "获取简洁用户下拉列表（用于工单派单、资产领用）")
    @GetMapping("/options")
    public Result<List<Map<String, Object>>> options() {
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getStatus, 1)
                .orderByAsc(SysUser::getId));
        List<Map<String, Object>> list = users.stream().map(u -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", u.getId());
            m.put("username", u.getUsername());
            m.put("nickname", u.getNickname());
            m.put("department", u.getDepartment());
            return m;
        }).collect(Collectors.toList());
        return Result.ok(list);
    }

    @Operation(summary = "新增用户")
    @PreAuthorize("hasAuthority('sys:user:edit')")
    @AuditLog(module = "用户管理", action = "新增用户")
    @PostMapping
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> create(@Valid @RequestBody UserSaveRequest req) {
        Long count = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, req.getUsername()));
        if (count > 0) {
            throw new BusinessException("用户名已存在");
        }
        SysUser user = new SysUser();
        user.setUsername(req.getUsername());
        String rawPwd = StringUtils.hasText(req.getPassword()) ? req.getPassword() : "123456";
        user.setPassword(passwordEncoder.encode(rawPwd));
        user.setNickname(req.getNickname());
        user.setEmail(req.getEmail());
        user.setPhone(req.getPhone());
        user.setDepartment(req.getDepartment());
        user.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
        userMapper.insert(user);
        bindRoles(user.getId(), req.getRoleIds());
        return Result.ok();
    }

    @Operation(summary = "更新用户")
    @PreAuthorize("hasAuthority('sys:user:edit')")
    @AuditLog(module = "用户管理", action = "更新用户")
    @PutMapping("/{id}")
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody UserSaveRequest req) {
        SysUser existing = userMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException("用户不存在");
        }
        existing.setNickname(req.getNickname());
        existing.setEmail(req.getEmail());
        existing.setPhone(req.getPhone());
        existing.setDepartment(req.getDepartment());
        if (req.getStatus() != null) {
            if (req.getStatus() == 0 && (existing.getStatus() == null || existing.getStatus() == 1)) {
                assertNoActiveAssets(id);
            }
            existing.setStatus(req.getStatus());
        }
        if (StringUtils.hasText(req.getPassword())) {
            existing.setPassword(passwordEncoder.encode(req.getPassword()));
        }
        existing.setUpdateTime(LocalDateTime.now());
        userMapper.updateById(existing);
        if (req.getRoleIds() != null) {
            bindRoles(id, req.getRoleIds());
        }
        return Result.ok();
    }

    @Operation(summary = "删除用户")
    @PreAuthorize("hasAuthority('sys:user:edit')")
    @AuditLog(module = "用户管理", action = "删除用户")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        if (id == 1L) {
            throw new BusinessException("不能删除超级管理员账号");
        }
        assertNoActiveAssets(id);
        userMapper.deleteById(id);
        return Result.ok();
    }

    private void assertNoActiveAssets(Long userId) {
        Long activeAssets = assetMapper.selectCount(new LambdaQueryWrapper<OpsAsset>()
                .eq(OpsAsset::getOwnerId, userId)
                .eq(OpsAsset::getStatus, "IN_USE"));
        if (activeAssets > 0) {
            throw new BusinessException("该员工名下仍有 " + activeAssets + " 台在用 IT 资产未归还，请先办理资产退库或交接后再禁用/删除账号");
        }
    }

    private void bindRoles(Long userId, List<Long> roleIds) {
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        if (roleIds != null) {
            for (Long roleId : roleIds) {
                userRoleMapper.insert(new SysUserRole(null, userId, roleId));
            }
        }
    }
}
