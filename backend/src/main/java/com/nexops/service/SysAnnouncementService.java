package com.nexops.service;

import com.nexops.common.PageResult;
import com.nexops.entity.SysAnnouncement;

public interface SysAnnouncementService {

    PageResult<SysAnnouncement> page(long current, long size, String keyword, String level);

    SysAnnouncement create(SysAnnouncement req);

    SysAnnouncement update(Long id, SysAnnouncement req);

    void delete(Long id);
}
