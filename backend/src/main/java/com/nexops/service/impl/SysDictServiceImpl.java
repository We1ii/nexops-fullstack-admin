package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexops.common.BusinessException;
import com.nexops.entity.SysDictData;
import com.nexops.entity.SysDictType;
import com.nexops.mapper.SysDictDataMapper;
import com.nexops.mapper.SysDictTypeMapper;
import com.nexops.service.SysDictService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SysDictServiceImpl implements SysDictService {

    private final SysDictTypeMapper dictTypeMapper;
    private final SysDictDataMapper dictDataMapper;

    @Override
    public List<SysDictType> listTypes(String keyword) {
        LambdaQueryWrapper<SysDictType> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(SysDictType::getDictName, keyword).or().like(SysDictType::getDictType, keyword));
        }
        qw.orderByAsc(SysDictType::getId);
        return dictTypeMapper.selectList(qw);
    }

    @Override
    public SysDictType createType(SysDictType req) {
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
        return req;
    }

    @Override
    public SysDictType updateType(Long id, SysDictType req) {
        SysDictType existing = dictTypeMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException("字典类型不存在");
        }
        existing.setDictName(req.getDictName());
        existing.setRemark(req.getRemark());
        if (req.getStatus() != null) existing.setStatus(req.getStatus());
        dictTypeMapper.updateById(existing);
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteType(Long id) {
        SysDictType existing = dictTypeMapper.selectById(id);
        if (existing != null) {
            dictDataMapper.delete(new LambdaQueryWrapper<SysDictData>()
                    .eq(SysDictData::getDictType, existing.getDictType()));
            dictTypeMapper.deleteById(id);
        }
    }

    @Override
    public List<SysDictData> listDataByType(String dictType, boolean includeDisabled) {
        LambdaQueryWrapper<SysDictData> qw = new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getDictType, dictType);
        if (!includeDisabled) {
            qw.eq(SysDictData::getStatus, 1);
        }
        qw.orderByAsc(SysDictData::getSortOrder, SysDictData::getId);
        return dictDataMapper.selectList(qw);
    }

    @Override
    public SysDictData createData(SysDictData req) {
        if (!StringUtils.hasText(req.getDictType()) || !StringUtils.hasText(req.getDictLabel()) || !StringUtils.hasText(req.getDictValue())) {
            throw new BusinessException("字典标签与键值不能为空");
        }
        req.setId(null);
        if (req.getSortOrder() == null) req.setSortOrder(0);
        if (req.getStatus() == null) req.setStatus(1);
        if (!StringUtils.hasText(req.getTagType())) req.setTagType("info");
        req.setCreateTime(LocalDateTime.now());
        dictDataMapper.insert(req);
        return req;
    }

    @Override
    public SysDictData updateData(Long id, SysDictData req) {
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
        return existing;
    }

    @Override
    public void deleteData(Long id) {
        dictDataMapper.deleteById(id);
    }
}
