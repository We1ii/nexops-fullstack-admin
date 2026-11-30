package com.nexops.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ops_ticket")
public class OpsTicket {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String ticketNo;
    private String title;
    private String description;
    private String category;
    private String priority;
    private String status;
    private Long assetId;
    private String assetCode;
    private Long requesterId;
    private String requesterName;
    private Long assigneeId;
    private String assigneeName;
    private String resolution;
    private Integer slaHours;
    private Integer overdue;
    private Integer rating;
    private String feedback;
    private LocalDateTime resolvedTime;
    private LocalDateTime closedTime;
    @TableLogic
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
