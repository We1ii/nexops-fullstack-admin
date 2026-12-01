package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.common.BusinessException;
import com.nexops.common.PageResult;
import com.nexops.dto.UserSaveRequest;
import com.nexops.entity.OpsAsset;
import com.nexops.entity.SysRole;
import com.nexops.entity.SysUser;
import com.nexops.entity.SysUserRole;
import com.nexops.mapper.OpsAssetMapper;
import com.nexops.mapper.SysRoleMapper;
import com.nexops.mapper.SysUserMapper;
import com.nexops.mapper.SysUserRoleMapper;
import com.nexops.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SysUserServiceImpl implements SysUserService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final OpsAssetMapper assetMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public PageResult<Map<String, Object>> page(long current, long size, String keyword, String department, Integer status) {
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

        return new PageResult<>(rows, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public List<Map<String, Object>> listActiveOptions() {
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getStatus, 1)
                .orderByAsc(SysUser::getId));
        return users.stream().map(u -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", u.getId());
            m.put("username", u.getUsername());
            m.put("nickname", u.getNickname());
            m.put("department", u.getDepartment());
            return m;
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(UserSaveRequest req) {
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
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, UserSaveRequest req) {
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
    }

    @Override
    public void delete(Long id) {
        if (id == 1L) {
            throw new BusinessException("不能删除超级管理员账号");
        }
        assertNoActiveAssets(id);
        userMapper.deleteById(id);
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
