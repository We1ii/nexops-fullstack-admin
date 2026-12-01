package com.nexops.service;

import com.nexops.entity.SysNotice;

import java.util.Map;

public interface NoticeService {

    SysNotice sendNotice(Long userId, String title, String content, String noticeType, Long relatedTicketId);

    Map<String, Object> listMyNotices();

    void markRead(Long id);

    void markAllRead();
}
