package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.common.BusinessException;
import com.nexops.common.PageResult;
import com.nexops.entity.OpsOncallSchedule;
import com.nexops.entity.SysUser;
import com.nexops.mapper.OpsOncallScheduleMapper;
import com.nexops.mapper.SysUserMapper;
import com.nexops.service.OpsOncallService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class OpsOncallServiceImpl implements OpsOncallService {

    private final OpsOncallScheduleMapper oncallMapper;
    private final SysUserMapper userMapper;

    @Override
    public PageResult<OpsOncallSchedule> page(long current, long size, String startDate, String endDate, String keyword) {
        LambdaQueryWrapper<OpsOncallSchedule> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(startDate)) {
            qw.ge(OpsOncallSchedule::getDutyDate, LocalDate.parse(startDate));
        }
        if (StringUtils.hasText(endDate)) {
            qw.le(OpsOncallSchedule::getDutyDate, LocalDate.parse(endDate));
        }
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(OpsOncallSchedule::getPrimaryUserName, keyword)
                    .or().like(OpsOncallSchedule::getBackupUserName, keyword));
        }
        qw.orderByDesc(OpsOncallSchedule::getDutyDate, OpsOncallSchedule::getId);
        return PageResult.of(oncallMapper.selectPage(new Page<>(current, size), qw));
    }

    @Override
    public OpsOncallSchedule today() {
        return oncallMapper.selectOne(new LambdaQueryWrapper<OpsOncallSchedule>()
                .eq(OpsOncallSchedule::getDutyDate, LocalDate.now())
                .last("LIMIT 1"));
    }

    @Override
    public OpsOncallSchedule create(OpsOncallSchedule req) {
        validateAndFillUsers(req, null);
        req.setId(null);
        req.setCreateTime(LocalDateTime.now());
        oncallMapper.insert(req);
        return req;
    }

    @Override
    public OpsOncallSchedule update(Long id, OpsOncallSchedule req) {
        OpsOncallSchedule existing = oncallMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException("排班记录不存在");
        }
        validateAndFillUsers(req, id);
        existing.setDutyDate(req.getDutyDate());
        existing.setShiftType(req.getShiftType());
        existing.setPrimaryUserId(req.getPrimaryUserId());
        existing.setPrimaryUserName(req.getPrimaryUserName());
        existing.setPrimaryPhone(req.getPrimaryPhone());
        existing.setBackupUserId(req.getBackupUserId());
        existing.setBackupUserName(req.getBackupUserName());
        existing.setRemark(req.getRemark());
        oncallMapper.updateById(existing);
        return existing;
    }

    @Override
    public void delete(Long id) {
        oncallMapper.deleteById(id);
    }

    private void validateAndFillUsers(OpsOncallSchedule req, Long excludeId) {
        if (req.getDutyDate() == null || req.getPrimaryUserId() == null) {
            throw new BusinessException("值班日期和主值班人不能为空");
        }
        if (req.getBackupUserId() != null && Objects.equals(req.getPrimaryUserId(), req.getBackupUserId())) {
            throw new BusinessException("主值班人和备值班人不能是同一个人");
        }
        LambdaQueryWrapper<OpsOncallSchedule> dupQw = new LambdaQueryWrapper<OpsOncallSchedule>()
                .eq(OpsOncallSchedule::getDutyDate, req.getDutyDate());
        if (excludeId != null) {
            dupQw.ne(OpsOncallSchedule::getId, excludeId);
        }
        if (oncallMapper.selectCount(dupQw) > 0) {
            throw new BusinessException("该日期已存在排班记录：" + req.getDutyDate());
        }
        if (!StringUtils.hasText(req.getShiftType())) {
            req.setShiftType("ALL_DAY");
        }

        SysUser primary = userMapper.selectById(req.getPrimaryUserId());
        if (primary == null) {
            throw new BusinessException("主值班人不存在");
        }
        req.setPrimaryUserName(primary.getNickname());
        req.setPrimaryPhone(primary.getPhone());

        if (req.getBackupUserId() != null) {
            SysUser backup = userMapper.selectById(req.getBackupUserId());
            if (backup == null) {
                throw new BusinessException("备值班人不存在");
            }
            req.setBackupUserName(backup.getNickname());
        } else {
            req.setBackupUserName(null);
        }
    }
}
