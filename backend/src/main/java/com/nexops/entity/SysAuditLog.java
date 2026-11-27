package com.nexops.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sys_audit_log")
public class SysAuditLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String module;
    private String action;
    private String method;
    private String requestUri;
    private String requestParams;
    private String ipAddress;
    private Integer status;
    private String errorMsg;
    private Long costMs;
    private LocalDateTime createTime;
}
