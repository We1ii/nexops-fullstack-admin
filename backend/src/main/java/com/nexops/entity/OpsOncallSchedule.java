package com.nexops.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("ops_oncall_schedule")
public class OpsOncallSchedule {
    @TableId(type = IdType.AUTO)
    private Long id;
    private LocalDate dutyDate;
    private String shiftType;
    private Long primaryUserId;
    private String primaryUserName;
    private String primaryPhone;
    private Long backupUserId;
    private String backupUserName;
    private String remark;
    @TableLogic
    private Integer deleted;
    private LocalDateTime createTime;
}
