package com.nexops.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.audit.AuditLog;
import com.nexops.common.BusinessException;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.entity.OpsOncallSchedule;
import com.nexops.entity.SysAnnouncement;
import com.nexops.entity.SysUser;
import com.nexops.mapper.OpsOncallScheduleMapper;
import com.nexops.mapper.SysUserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

@Tag(name="运维值班排班表")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/oncall")
public class OpsOncallController {
    private final OpsOncallScheduleMapper oncallMapper;
    private final SysUserMapper userMapper;

    @GetMapping
    @PreAuthorize("hasAuthority('oncall:list')")
    public Result<PageResult<OpsOncallSchedule>> getOpsOncallScheduleMapper(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String startDate ,
            @RequestParam(required = false) String endDate ,
            @RequestParam(required = false) String keyword
    ) {
        LambdaQueryWrapper<OpsOncallSchedule> qw=new LambdaQueryWrapper<>();
        if (StringUtils.hasText(startDate)) {
            qw.ge(OpsOncallSchedule::getDutyDate, LocalDate.parse(startDate));
        }
        if (StringUtils.hasText(endDate)) {
            qw.le(OpsOncallSchedule::getDutyDate, LocalDate.parse(endDate));
        }
        if (StringUtils.hasText(keyword)) {
          qw.and(  w -> w.like(OpsOncallSchedule::getPrimaryUserName, keyword)
                    .or().like(OpsOncallSchedule::getBackupUserName, keyword));
        }
        qw.orderByDesc(OpsOncallSchedule::getDutyDate, OpsOncallSchedule::getId);
        Page<OpsOncallSchedule> page = oncallMapper.selectPage(new Page<>(current, size), qw);
        return Result.ok(PageResult.of(page));
    }

    @Operation(summary = "查询今日值班信息")
    @GetMapping("/today")
    public Result<OpsOncallSchedule> today(){
        OpsOncallSchedule today =  oncallMapper.selectOne(new LambdaQueryWrapper<OpsOncallSchedule>()
                .eq(OpsOncallSchedule::getDutyDate, LocalDate.now())
                .last("LIMIT 1"));
      return Result.ok(today);
    }

    @Operation(summary = "新增排班（校验日期不重复、主备不同人，自动带出手机号）")
    @PreAuthorize("hasAuthority('oncall:edit')")
    @AuditLog(module = "运维值班", action = "新增排班")
    @PostMapping
    public Result<OpsOncallSchedule> create(@RequestBody OpsOncallSchedule req) {
        validateAndFillUsers(req, null);
        req.setId(null);
        req.setCreateTime(LocalDateTime.now());
        oncallMapper.insert(req);
        return Result.ok(req);
    }

    @Operation(summary = "编辑排班")
    @PutMapping("/{id}")
    @AuditLog(module = "运维值班", action = "编辑排班")
    @PreAuthorize("hasAuthority('oncall:edit')")
    public Result<OpsOncallSchedule> update(
            @PathVariable Long id, @RequestBody OpsOncallSchedule req
    ){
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
        return Result.ok(existing);
    }

    @Operation(summary = "删除排班（逻辑删除）")
    @PreAuthorize("hasAuthority('oncall:edit')")
    @AuditLog(module = "运维值班", action = "删除排班")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        oncallMapper.deleteById(id);
        return Result.ok();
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

        // 查用户表自动补全主值班人姓名和电话
        SysUser primary = userMapper.selectById(req.getPrimaryUserId());
        if (primary == null) {
            throw new BusinessException("主值班人不存在");
        }
        req.setPrimaryUserName(primary.getNickname());
        req.setPrimaryPhone(primary.getPhone());
        // 若选了备值班人，自动补全姓名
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
