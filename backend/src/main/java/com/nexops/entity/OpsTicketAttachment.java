package com.nexops.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ops_ticket_attachment")
public class OpsTicketAttachment {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ticketId;
    private String fileName;
    private String storedName;
    private String contentType;
    private Long fileSize;
    private String uploaderName;
    private LocalDateTime createTime;
}
