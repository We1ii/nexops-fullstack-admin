package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.common.BusinessException;
import com.nexops.common.PageResult;
import com.nexops.entity.SysAnnouncement;
import com.nexops.mapper.SysAnnouncementMapper;
import com.nexops.security.LoginUser;
import com.nexops.security.SecurityUtils;
import com.nexops.service.SysAnnouncementService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class SysAnnouncementServiceImpl implements SysAnnouncementService {

    private final SysAnnouncementMapper announcementMapper;

    @Override
    public PageResult<SysAnnouncement> page(long current, long size, String keyword, String level) {
        LambdaQueryWrapper<SysAnnouncement> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.like(SysAnnouncement::getTitle, keyword);
        }
        if (StringUtils.hasText(level)) {
            qw.eq(SysAnnouncement::getLevel, level);
        }
        LoginUser currentUser = SecurityUtils.getCurrentUser();
        if (!currentUser.getPermissions().contains("notice:edit")) {
            qw.eq(SysAnnouncement::getStatus, 1);
        }
        qw.orderByDesc(SysAnnouncement::getPinned, SysAnnouncement::getId);
        return PageResult.of(announcementMapper.selectPage(new Page<>(current, size), qw));
    }

    @Override
    public SysAnnouncement create(SysAnnouncement req) {
        if (!StringUtils.hasText(req.getTitle()) || !StringUtils.hasText(req.getContent())) {
            throw new BusinessException("公告标题和正文不能为空");
        }
        req.setId(null);
        if (!StringUtils.hasText(req.getLevel())) req.setLevel("INFO");
        if (req.getPinned() == null) req.setPinned(0);
        if (req.getStatus() == null) req.setStatus(1);
        req.setAuthorName(SecurityUtils.getCurrentUser().getUser().getNickname());
        req.setCreateTime(LocalDateTime.now());
        announcementMapper.insert(req);
        return req;
    }

    @Override
    public SysAnnouncement update(Long id, SysAnnouncement req) {
        SysAnnouncement existing = announcementMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException("公告不存在");
        }
        existing.setTitle(req.getTitle());
        existing.setContent(req.getContent());
        if (StringUtils.hasText(req.getLevel())) existing.setLevel(req.getLevel());
        if (req.getPinned() != null) existing.setPinned(req.getPinned());
        if (req.getStatus() != null) existing.setStatus(req.getStatus());
        announcementMapper.updateById(existing);
        return existing;
    }

    @Override
    public void delete(Long id) {
        announcementMapper.deleteById(id);
    }
}
