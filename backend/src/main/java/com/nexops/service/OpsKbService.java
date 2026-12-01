package com.nexops.service;

import com.nexops.common.PageResult;
import com.nexops.entity.OpsKbArticle;

public interface OpsKbService {

    PageResult<OpsKbArticle> page(long current, long size, String keyword, String category);

    OpsKbArticle detail(Long id);

    OpsKbArticle create(OpsKbArticle req);

    OpsKbArticle update(Long id, OpsKbArticle req);

    void delete(Long id);

    OpsKbArticle createFromTicket(Long ticketId);
}
