package com.nexops.service;

import com.nexops.entity.SysNotice;
import com.nexops.mapper.SysNoticeMapper;
import com.nexops.ws.NoticeWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class NoticeService {

    private final SysNoticeMapper noticeMapper;
    private final NoticeWebSocketHandler webSocketHandler;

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
}
