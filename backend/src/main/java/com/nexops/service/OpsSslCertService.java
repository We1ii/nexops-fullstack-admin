package com.nexops.service;

import com.nexops.common.PageResult;
import com.nexops.entity.OpsSslCert;

public interface OpsSslCertService {

    PageResult<OpsSslCert> page(long current, long size, String keyword);

    OpsSslCert create(OpsSslCert req);

    OpsSslCert update(Long id, OpsSslCert req);

    OpsSslCert renew(Long id, int extendDays);

    void delete(Long id);
}