package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexops.common.BusinessException;
import com.nexops.entity.SysDept;
import com.nexops.mapper.SysDeptMapper;
import com.nexops.service.SysDeptService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class SysDeptServiceImpl implements SysDeptService {

    private final SysDeptMapper deptMapper;

    @Override
    public List<SysDept> tree(String keyword) {
        LambdaQueryWrapper<SysDept> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.like(SysDept::getDeptName, keyword);
        }
        qw.orderByAsc(SysDept::getSortOrder, SysDept::getId);
        List<SysDept> all = deptMapper.selectList(qw);
        if (StringUtils.hasText(keyword)) {
            return all;
        }
        return buildTree(all, 0L);
    }

    @Override
    public SysDept create(SysDept req) {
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
        return req;
    }

    @Override
    public SysDept update(Long id, SysDept req) {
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
        return existing;
    }

    @Override
    public void delete(Long id) {
        Long childCount = deptMapper.selectCount(new LambdaQueryWrapper<SysDept>().eq(SysDept::getParentId, id));
        if (childCount > 0) {
            throw new BusinessException("请先删除下级子部门");
        }
        deptMapper.deleteById(id);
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
