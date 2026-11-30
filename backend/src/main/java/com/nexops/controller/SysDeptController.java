package com.nexops.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexops.audit.AuditLog;
import com.nexops.common.BusinessException;
import com.nexops.common.Result;
import com.nexops.entity.SysDept;
import com.nexops.mapper.SysDeptMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Tag(name = "部门组织架构管理")
@RestController
@RequestMapping("/api/system/depts")
@RequiredArgsConstructor
public class SysDeptController {

    private final SysDeptMapper deptMapper;

    @Operation(summary = "查询部门树（支持按名称模糊搜索）")
    @GetMapping("/tree")
    public Result<List<SysDept>> tree(@RequestParam(required = false) String keyword) {
        LambdaQueryWrapper<SysDept> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.like(SysDept::getDeptName, keyword);
        }
        qw.orderByAsc(SysDept::getSortOrder, SysDept::getId);
        List<SysDept> all = deptMapper.selectList(qw);
        if (StringUtils.hasText(keyword)) {
            return Result.ok(all);
        }
        return Result.ok(buildTree(all, 0L));
    }

    @Operation(summary = "新增部门")
    @PreAuthorize("hasAuthority('sys:dept:edit')")
    @AuditLog(module = "部门架构", action = "新增部门")
    @PostMapping
    public Result<SysDept> create(@RequestBody SysDept req) {
        if (!StringUtils.hasText(req.getDeptName())) {
            throw new BusinessException("部门名称不能为空");
        }
        req.setId(null);
        if (req.getParentId() == null) req.setParentId(0L);
        if (req.getSortOrder() == null) req.setSortOrder(0);
        if (req.getStatus() == null) req.setStatus(1);
        req.setCreateTime(LocalDateTime.now());
        req.setUpdateTime(LocalDateTime.now());
        deptMapper.insert(req);
        return Result.ok(req);
    }

    @Operation(summary = "更新部门")
    @PreAuthorize("hasAuthority('sys:dept:edit')")
    @AuditLog(module = "部门架构", action = "更新部门")
    @PutMapping("/{id}")
    public Result<SysDept> update(@PathVariable Long id, @RequestBody SysDept req) {
        SysDept existing = deptMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException("部门不存在");
        }
        if (Objects.equals(id, req.getParentId())) {
            throw new BusinessException("上级部门不能选择自己");
        }
        existing.setParentId(req.getParentId() == null ? 0L : req.getParentId());
        existing.setDeptName(req.getDeptName());
        existing.setLeader(req.getLeader());
        existing.setPhone(req.getPhone());
        existing.setSortOrder(req.getSortOrder() == null ? 0 : req.getSortOrder());
        if (req.getStatus() != null) {
            existing.setStatus(req.getStatus());
        }
        existing.setUpdateTime(LocalDateTime.now());
        deptMapper.updateById(existing);
        return Result.ok(existing);
    }

    @Operation(summary = "删除部门")
    @PreAuthorize("hasAuthority('sys:dept:edit')")
    @AuditLog(module = "部门架构", action = "删除部门")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        Long childCount = deptMapper.selectCount(new LambdaQueryWrapper<SysDept>().eq(SysDept::getParentId, id));
        if (childCount > 0) {
            throw new BusinessException("请先删除下级子部门");
        }
        deptMapper.deleteById(id);
        return Result.ok();
    }

    private List<SysDept> buildTree(List<SysDept> all, Long parentId) {
        List<SysDept> list = new ArrayList<>();
        for (SysDept d : all) {
            if (Objects.equals(d.getParentId(), parentId)) {
                d.setChildren(buildTree(all, d.getId()));
                list.add(d);
            }
        }
        return list;
    }
}
