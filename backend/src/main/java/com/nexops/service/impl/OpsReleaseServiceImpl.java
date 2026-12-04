package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.common.BusinessException;
import com.nexops.common.PageResult;
import com.nexops.entity.OpsRelease;
import com.nexops.entity.SysUser;
import com.nexops.mapper.OpsReleaseMapper;
import com.nexops.mapper.SysUserMapper;
import com.nexops.security.LoginUser;
import com.nexops.security.SecurityUtils;
import com.nexops.service.OpsReleaseService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import com.nexops.service.NoticeService;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class OpsReleaseServiceImpl implements OpsReleaseService {
    private final OpsReleaseMapper releaseMapper;
    private final NoticeService noticeService;

    @Override
    public PageResult<OpsRelease> page(long current, long size, String keyword, String status, String env) {        LambdaQueryWrapper<OpsRelease> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(OpsRelease::getReleaseNo, keyword)
                    .or().like(OpsRelease::getAppName, keyword)
                    .or().like(OpsRelease::getVersionTag, keyword)
                    .or().like(OpsRelease::getApplicantName, keyword));
        }
        if (StringUtils.hasText(status)) {
            qw.eq(OpsRelease::getStatus, status);
        }
        if (StringUtils.hasText(env)) {
            qw.eq(OpsRelease::getEnv, env);
        }
        qw.orderByDesc(OpsRelease::getId);
        return  PageResult.of(releaseMapper.selectPage(new Page<>(current, size), qw));
    }

    @Override
    public OpsRelease create(OpsRelease req) {
        if (!StringUtils.hasText(req.getAppName()) || !StringUtils.hasText(req.getVersionTag())) {
            throw new BusinessException("应用名称和发布版本号不能为空");
        }
        if (!StringUtils.hasText(req.getChangeSummary()) || !StringUtils.hasText(req.getRollbackPlan())) {
            throw new BusinessException("变更说明与回滚预案为必填项");
        }
        LoginUser currentUser = SecurityUtils.getCurrentUser();
        String prefix = "REL-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        long seq = releaseMapper.selectCount(null) + 1;
        req.setId(null);
        req.setReleaseNo(String.format("%s-%03d", prefix, seq));
        if (!StringUtils.hasText(req.getEnv())) {
            req.setEnv("PROD");
        }
        req.setStatus("PENDING");
        req.setApplicantId(currentUser.getUserId());
        req.setApplicantName(currentUser.getUser().getNickname());
        req.setCreateTime(LocalDateTime.now());
        if (!Objects.equals(currentUser.getUserId(), 1L)) {
            noticeService.sendNotice(1L,
                    "待审批发布单：" + req.getReleaseNo(),
                    currentUser.getUser().getNickname() + " 提交了 " + req.getEnv() + " 发布申请："
                            + req.getAppName() + " " + req.getVersionTag(),
                    "URGENT", null);
        }
        releaseMapper.insert(req);

        return req;
    }

    @Override
    public OpsRelease approve(Long id, boolean approved, String comment) {
        OpsRelease release = releaseMapper.selectById(id);
        if(release==null){
            throw new BusinessException("发布单不存在");
        }
        if (!"PENDING".equals(release.getStatus())) {
            throw new BusinessException("仅待审批 (PENDING) 状态的发布单允许审批");
        }
        if (!approved && !StringUtils.hasText(comment)) {
            throw new BusinessException("驳回发布申请时必须填写驳回原因");
        }

        LoginUser approver = SecurityUtils.getCurrentUser();
        release.setStatus(approved ? "APPROVED" : "REJECTED");
        release.setApproverName(approver.getUser().getNickname());
        release.setApproveComment(comment);
        release.setApproveTime(LocalDateTime.now());
        releaseMapper.updateById(release);

        // 实时推送审批结果给申请人
        if (!Objects.equals(release.getApplicantId(), approver.getUserId())) {
            noticeService.sendNotice(release.getApplicantId(),
                    (approved ? "发布审批已通过：" : "发布审批被驳回：") + release.getReleaseNo(),
                    approver.getUser().getNickname() + (approved ? " 批准了 " : " 驳回了 ")
                            + release.getAppName() + " " + release.getVersionTag()
                            + (StringUtils.hasText(comment) ? "（意见：" + comment + "）" : ""),
                    approved ? "TICKET" : "URGENT", null);
        }
        return release;
    }

    @Override
    public OpsRelease markDeployed(Long id, boolean rollback) {
        OpsRelease release = releaseMapper.selectById(id);
        if (release == null) {
            throw new BusinessException("发布单不存在");
        }
        if (!rollback) {
            if (!"APPROVED".equals(release.getStatus())) {
                throw new BusinessException("仅已审批通过 (APPROVED) 的发布单允许确认上线");
            }
            release.setStatus("DEPLOYED");
        } else {
            if (!"DEPLOYED".equals(release.getStatus())) {
                throw new BusinessException("仅已发布 (DEPLOYED) 的发布单允许执行紧急回滚");
            }
            release.setStatus("ROLLBACK");
        }
        release.setDeployTime(LocalDateTime.now());
        releaseMapper.updateById(release);
        return release;
    }

}
