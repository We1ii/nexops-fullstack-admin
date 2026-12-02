package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.common.BusinessException;
import com.nexops.common.PageResult;
import com.nexops.entity.OpsSslCert;
import com.nexops.mapper.OpsSslCertMapper;
import com.nexops.security.SecurityUtils;
import com.nexops.service.OpsSslCertService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class OpsSslCertServiceImpl implements OpsSslCertService {

    private final OpsSslCertMapper certMapper;

    @Override
    public PageResult<OpsSslCert> page(long current, long size, String keyword) {
        LambdaQueryWrapper<OpsSslCert> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(OpsSslCert::getDomain, keyword)
                    .or().like(OpsSslCert::getIssuer, keyword)
                    .or().like(OpsSslCert::getOwnerName, keyword));
        }
        // 按到期时间升序：已过期和最快到期的永远排在最前面
        qw.orderByAsc(OpsSslCert::getExpireDate, OpsSslCert::getId);

        Page<OpsSslCert> page = certMapper.selectPage(new Page<>(current, size), qw);
        page.getRecords().forEach(this::enrichHealth);
        return PageResult.of(page);
    }

    @Override
    public OpsSslCert create(OpsSslCert req) {
        validate(req, null);
        req.setId(null);
        req.setDomain(req.getDomain().trim().toLowerCase());
        if (!StringUtils.hasText(req.getOwnerName())) {
            req.setOwnerName(SecurityUtils.getCurrentUser().getUser().getNickname());
        }
        req.setRenewCount(0);
        req.setCreateTime(LocalDateTime.now());
        certMapper.insert(req);
        return enrichHealth(req);
    }

    @Override
    public OpsSslCert update(Long id, OpsSslCert req) {
        OpsSslCert existing = certMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException("证书记录不存在");
        }
        validate(req, id);
        existing.setDomain(req.getDomain().trim().toLowerCase());
        existing.setIssuer(req.getIssuer());
        existing.setExpireDate(req.getExpireDate());
        existing.setOwnerName(req.getOwnerName());
        existing.setRemark(req.getRemark());
        certMapper.updateById(existing);
        return enrichHealth(existing);
    }

    @Override
    public OpsSslCert renew(Long id, int extendDays) {
        if (extendDays <= 0 || extendDays > 3650) {
            throw new BusinessException("续期天数需在 1~3650 天之间");
        }
        OpsSslCert cert = certMapper.selectById(id);
        if (cert == null) {
            throw new BusinessException("证书记录不存在");
        }
        // 已过期则从今天起算，未过期则从原到期日顺延
        LocalDate baseDate = (cert.getExpireDate() != null && cert.getExpireDate().isAfter(LocalDate.now()))
                ? cert.getExpireDate()
                : LocalDate.now();
        cert.setExpireDate(baseDate.plusDays(extendDays));
        cert.setRenewCount((cert.getRenewCount() == null ? 0 : cert.getRenewCount()) + 1);
        cert.setLastRenewTime(LocalDateTime.now());
        certMapper.updateById(cert);
        return enrichHealth(cert);
    }

    @Override
    public void delete(Long id) {
        certMapper.deleteById(id);
    }

    private void validate(OpsSslCert req, Long excludeId) {
        if (!StringUtils.hasText(req.getDomain()) || req.getExpireDate() == null) {
            throw new BusinessException("域名和到期日期不能为空");
        }
        String domain = req.getDomain().trim().toLowerCase();
        LambdaQueryWrapper<OpsSslCert> qw = new LambdaQueryWrapper<OpsSslCert>()
                .eq(OpsSslCert::getDomain, domain);
        if (excludeId != null) {
            qw.ne(OpsSslCert::getId, excludeId);
        }
        if (certMapper.selectCount(qw) > 0) {
            throw new BusinessException("域名已存在证书监控记录：" + domain);
        }
    }

    private OpsSslCert enrichHealth(OpsSslCert cert) {
        if (cert.getExpireDate() != null) {
            long days = ChronoUnit.DAYS.between(LocalDate.now(), cert.getExpireDate());
            cert.setDaysLeft(days);
            if (days < 0) {
                cert.setHealthStatus("EXPIRED");
            } else if (days <= 30) {
                cert.setHealthStatus("EXPIRING_SOON");
            } else {
                cert.setHealthStatus("HEALTHY");
            }
        }
        return cert;
    }
}
