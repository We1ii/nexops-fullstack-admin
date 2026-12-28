package com.nexops.service;

import com.nexops.common.PageResult;
import com.nexops.entity.OpsKbArticle;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

public interface OpsKbService {

    PageResult<OpsKbArticle> page(long current, long size, String keyword, String category);

    OpsKbArticle detail(Long id);

    OpsKbArticle create(OpsKbArticle req);

    OpsKbArticle update(Long id, OpsKbArticle req);

    void delete(Long id);

    OpsKbArticle createFromTicket(Long ticketId);

    OpsKbArticle importFile(MultipartFile file, String title, String category, String tags);

    Map<String, Object> importFiles(List<MultipartFile> files, String category, String tags);
}
