package com.nexops.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("ops_ssl_cert")
public class OpsSslCert {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String domain;
    private String issuer;
    private LocalDate expireDate;
    private String ownerName;
    private Integer renewCount;
    private LocalDateTime lastRenewTime;
    private String remark;
    @TableLogic
    private Integer deleted;
    private LocalDateTime createTime;

    // 非数据库字段：后端按当前日期动态计算
    @TableField(exist = false)
    private Long daysLeft;

    @TableField(exist = false)
    private String healthStatus; // EXPIRED, EXPIRING_SOON, HEALTHY
}
