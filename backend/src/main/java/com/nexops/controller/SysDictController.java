package com.nexops.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexops.audit.AuditLog;
import com.nexops.common.BusinessException;
import com.nexops.common.Result;
import com.nexops.entity.SysDictData;
import com.nexops.entity.SysDictType;
import com.nexops.mapper.SysDictDataMapper;
import com.nexops.mapper.SysDictTypeMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Tag(name = "数据字典管理")
@RestController
@RequestMapping("/api/system/dicts")
@RequiredArgsConstructor
public class SysDictController {

    private final SysDictTypeMapper dictTypeMapper;
    private final SysDictDataMapper dictDataMapper;

    @Operation(summary = "查询字典类型列表")
    @PreAuthorize("hasAuthority('sys:dict:list')")
    @GetMapping("/types")
    public Result<List<SysDictType>> listTypes(@RequestParam(required = false) String keyword) {
        LambdaQueryWrapper<SysDictType> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(SysDictType::getDictName, keyword).or().like(SysDictType::getDictType, keyword));
        }
        qw.orderByAsc(SysDictType::getId);
        return Result.ok(dictTypeMapper.selectList(qw));
    }

    @Operation(summary = "新增字典类型")
    @PreAuthorize("hasAuthority('sys:dict:edit')")
    @AuditLog(module = "数据字典", action = "新增字典类型")
    @PostMapping("/types")
    public Result<SysDictType> createType(@RequestBody SysDictType req) {
        if (!StringUtils.hasText(req.getDictName()) || !StringUtils.hasText(req.getDictType())) {
            throw new BusinessException("字典名称和类型编码不能为空");
        }
        Long exists = dictTypeMapper.selectCount(new LambdaQueryWrapper<SysDictType>()
                .eq(SysDictType::getDictType, req.getDictType()));
        if (exists > 0) {
            throw new BusinessException("字典类型编码已存在");
        }
        req.setId(null);
        if (req.getStatus() == null) req.setStatus(1);
        req.setCreateTime(LocalDateTime.now());
        dictTypeMapper.insert(req);
        return Result.ok(req);
    }

    @Operation(summary = "更新字典类型")
    @PreAuthorize("hasAuthority('sys:dict:edit')")
    @AuditLog(module = "数据字典", action = "更新字典类型")
    @PutMapping("/types/{id}")
    public Result<SysDictType> updateType(@PathVariable Long id, @RequestBody SysDictType req) {
        SysDictType existing = dictTypeMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException("字典类型不存在");
        }
        existing.setDictName(req.getDictName());
        existing.setRemark(req.getRemark());
        if (req.getStatus() != null) existing.setStatus(req.getStatus());
        dictTypeMapper.updateById(existing);
        return Result.ok(existing);
    }

    @Operation(summary = "删除字典类型及其字典项")
    @PreAuthorize("hasAuthority('sys:dict:edit')")
    @AuditLog(module = "数据字典", action = "删除字典类型")
    @DeleteMapping("/types/{id}")
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> deleteType(@PathVariable Long id) {
        SysDictType existing = dictTypeMapper.selectById(id);
        if (existing != null) {
            dictDataMapper.delete(new LambdaQueryWrapper<SysDictData>()
                    .eq(SysDictData::getDictType, existing.getDictType()));
            dictTypeMapper.deleteById(id);
        }
        return Result.ok();
    }

    @Operation(summary = "按字典类型查询启用的字典项（所有登录用户可用）")
    @GetMapping("/data/{dictType}")
    public Result<List<SysDictData>> listDataByType(
            @PathVariable String dictType,
            @RequestParam(defaultValue = "false") boolean includeDisabled) {
        LambdaQueryWrapper<SysDictData> qw = new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getDictType, dictType);
        if (!includeDisabled) {
            qw.eq(SysDictData::getStatus, 1);
        }
        qw.orderByAsc(SysDictData::getSortOrder, SysDictData::getId);
        return Result.ok(dictDataMapper.selectList(qw));
    }

    @Operation(summary = "新增字典项")
    @PreAuthorize("hasAuthority('sys:dict:edit')")
    @AuditLog(module = "数据字典", action = "新增字典项")
    @PostMapping("/data")
    public Result<SysDictData> createData(@RequestBody SysDictData req) {
        if (!StringUtils.hasText(req.getDictType()) || !StringUtils.hasText(req.getDictLabel()) || !StringUtils.hasText(req.getDictValue())) {
            throw new BusinessException("字典标签与键值不能为空");
        }
        req.setId(null);
        if (req.getSortOrder() == null) req.setSortOrder(0);
        if (req.getStatus() == null) req.setStatus(1);
        if (!StringUtils.hasText(req.getTagType())) req.setTagType("info");
        req.setCreateTime(LocalDateTime.now());
        dictDataMapper.insert(req);
        return Result.ok(req);
    }

    @Operation(summary = "更新字典项")
    @PreAuthorize("hasAuthority('sys:dict:edit')")
    @AuditLog(module = "数据字典", action = "更新字典项")
    @PutMapping("/data/{id}")
    public Result<SysDictData> updateData(@PathVariable Long id, @RequestBody SysDictData req) {
        SysDictData existing = dictDataMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException("字典项不存在");
        }
        existing.setDictLabel(req.getDictLabel());
        existing.setDictValue(req.getDictValue());
        existing.setTagType(req.getTagType());
        existing.setSortOrder(req.getSortOrder() == null ? 0 : req.getSortOrder());
        if (req.getStatus() != null) existing.setStatus(req.getStatus());
        existing.setRemark(req.getRemark());
        dictDataMapper.updateById(existing);
        return Result.ok(existing);
    }

    @Operation(summary = "删除字典项")
    @PreAuthorize("hasAuthority('sys:dict:edit')")
    @AuditLog(module = "数据字典", action = "删除字典项")
    @DeleteMapping("/data/{id}")
    public Result<Void> deleteData(@PathVariable Long id) {
        dictDataMapper.deleteById(id);
        return Result.ok();
    }
}
