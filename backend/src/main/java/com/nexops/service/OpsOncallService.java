package com.nexops.service;

import com.nexops.common.PageResult;
import com.nexops.entity.OpsOncallSchedule;

public interface OpsOncallService {

    PageResult<OpsOncallSchedule> page(long current, long size, String startDate, String endDate, String keyword);

    OpsOncallSchedule today();

    OpsOncallSchedule create(OpsOncallSchedule req);

    OpsOncallSchedule update(Long id, OpsOncallSchedule req);

    void delete(Long id);
}
