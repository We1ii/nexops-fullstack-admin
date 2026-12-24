package com.nexops.service;

import com.nexops.common.PageResult;
import com.nexops.entity.OpsServiceProbe;

import java.util.Map;

public interface OpsServiceProbeService {
    PageResult<OpsServiceProbe> page(long current, long size, String keyword, String env, String lastStatus);
    OpsServiceProbe create(OpsServiceProbe req);
    OpsServiceProbe update(Long id, OpsServiceProbe req);
    void delete(Long id);
    OpsServiceProbe checkOne(Long id);
    Map<String, Object> checkAll();
}
