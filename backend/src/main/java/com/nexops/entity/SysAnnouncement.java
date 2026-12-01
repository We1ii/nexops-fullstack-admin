package com.nexops.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
@Data
@TableName("sys_announcement")
public class SysAnnouncement {
        @TableId(type = IdType.AUTO)
        private Long id;
        private String title;
        private String content;
        private String level;
        private Integer pinned;
        private Integer status;
        private String authorName;
        @TableLogic
        private Integer deleted;
        private LocalDateTime createTime;
}
