package com.nexops.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ops_kb_article")
public class OpsKbArticle {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String title;
    private String category;
    private String tags;
    private String content;
    private Long authorId;
    private String authorName;
    private Long sourceTicketId;
    private String sourceTicketNo;
    private Integer viewCount;
    @TableLogic
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
