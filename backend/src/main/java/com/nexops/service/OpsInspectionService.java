package com.nexops.service;

import com.nexops.common.PageResult;
import com.nexops.entity.OpsInspection;

import java.util.Map;

public interface OpsInspectionService {

    PageResult<OpsInspection> page(long current, long size, String keyword, String result);

    OpsInspection submitInspection(OpsInspection req);

    Map<String, Long> getStats();
}
