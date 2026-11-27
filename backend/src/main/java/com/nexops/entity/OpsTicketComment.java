package com.nexops.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ops_ticket_comment")
public class OpsTicketComment {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ticketId;
    private Long authorId;
    private String authorName;
    private String actionType;
    private String content;
    private LocalDateTime createTime;
}
