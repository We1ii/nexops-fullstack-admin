package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexops.entity.SysNotice;
import com.nexops.mapper.SysNoticeMapper;
import com.nexops.security.SecurityUtils;
import com.nexops.service.NoticeService;
import com.nexops.ws.NoticeWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class NoticeServiceImpl implements NoticeService {

    private final SysNoticeMapper noticeMapper;
    private final NoticeWebSocketHandler webSocketHandler;

    @Override
    public SysNotice sendNotice(Long userId, String title, String content, String noticeType, Long relatedTicketId) {
        if (userId == null) return null;
        SysNotice notice = new SysNotice();
        notice.setUserId(userId);
        notice.setTitle(title);
        notice.setContent(content);
        notice.setNoticeType(noticeType);
        notice.setIsRead(0);
        notice.setRelatedTicketId(relatedTicketId);
        notice.setCreateTime(LocalDateTime.now());
        noticeMapper.insert(notice);
        webSocketHandler.pushToUser(userId, notice);
        return notice;
    }

    @Override
    public Map<String, Object> listMyNotices() {
        Long uid = SecurityUtils.getCurrentUser().getUserId();
        List<SysNotice> list = noticeMapper.selectList(new LambdaQueryWrapper<SysNotice>()
                .eq(SysNotice::getUserId, uid)
                .orderByDesc(SysNotice::getId)
                .last("LIMIT 30"));
        long unread = noticeMapper.selectCount(new LambdaQueryWrapper<SysNotice>()
                .eq(SysNotice::getUserId, uid)
                .eq(SysNotice::getIsRead, 0));

        Map<String, Object> data = new HashMap<>();
        data.put("records", list);
        data.put("unreadCount", unread);
        return data;
    }

    @Override
    public void markRead(Long id) {
        Long uid = SecurityUtils.getCurrentUser().getUserId();
        noticeMapper.update(null, new LambdaUpdateWrapper<SysNotice>()
                .eq(SysNotice::getId, id)
                .eq(SysNotice::getUserId, uid)
                .set(SysNotice::getIsRead, 1));
    }

    @Override
    public void markAllRead() {
        Long uid = SecurityUtils.getCurrentUser().getUserId();
        noticeMapper.update(null, new LambdaUpdateWrapper<SysNotice>()
                .eq(SysNotice::getUserId, uid)
                .eq(SysNotice::getIsRead, 0)
                .set(SysNotice::getIsRead, 1));
    }
}
