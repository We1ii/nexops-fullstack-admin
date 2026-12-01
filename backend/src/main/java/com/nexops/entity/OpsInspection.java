package com.nexops.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ops_inspection")
public class OpsInspection {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long assetId;
    private String assetCode;
    private String assetName;
    private Integer cpuUsage;
    private Integer memUsage;
    private Integer diskUsage;
    private String result;          // NORMAL, ABNORMAL
    private String remark;
    private String inspectorName;
    private String ticketNo;
    private LocalDateTime inspectTime;
    // 非数据库字段：仅用于接收前端「异常时自动创建故障工单」开关
    @TableField(exist = false)
    private Boolean autoCreateTicket;
}
