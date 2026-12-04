package com.nexops.service;

import com.nexops.common.PageResult;
import com.nexops.entity.OpsRelease;

public interface OpsReleaseService {
    PageResult<OpsRelease> page(long current, long size, String status, String env, String keyword);

    OpsRelease create(OpsRelease req);

    OpsRelease approve(Long id, boolean approved, String comment);

    OpsRelease markDeployed(Long id, boolean rollback);
}
