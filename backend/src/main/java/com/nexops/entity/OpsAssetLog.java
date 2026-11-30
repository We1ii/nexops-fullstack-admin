package com.nexops.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ops_asset_log")
public class OpsAssetLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long assetId;
    private String assetCode;
    private String actionType;
    private String fromStatus;
    private String toStatus;
    private String fromOwner;
    private String toOwner;
    private String operatorName;
    private String ticketNo;
    private String remark;
    private LocalDateTime createTime;
}
