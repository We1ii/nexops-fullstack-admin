package com.nexops.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ops_service_probe")
public class OpsServiceProbe {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String serviceName;
    private String env;          // PROD / STAGING / DEV
    private String targetUrl;
    private Integer timeoutMs;
    private Integer enabled;     // 1 启用 / 0 停用
    private String lastStatus;   // UP / DOWN / UNKNOWN
    private Integer lastHttpCode;
    private Long lastLatencyMs;
    private String lastError;
    private LocalDateTime lastCheckTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
