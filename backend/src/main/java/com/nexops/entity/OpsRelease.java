package com.nexops.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.RequiredArgsConstructor;

import java.time.LocalDateTime;

@Data
@TableName("ops_release")
public class OpsRelease {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String releaseNo;
    private String appName;
    private String versionTag;
    private String env;             // TEST, STAGING, PROD
    private String changeSummary;
    private String rollbackPlan;
    private String status;          // PENDING, APPROVED, REJECTED, DEPLOYED, ROLLBACK
    private Long applicantId;
    private String applicantName;
    private String approverName;
    private String approveComment;
    private LocalDateTime approveTime;
    private LocalDateTime deployTime;
    private LocalDateTime createTime;
}
