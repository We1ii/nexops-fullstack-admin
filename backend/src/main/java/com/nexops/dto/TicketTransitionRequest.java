package com.nexops.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

@Data
public class TicketTransitionRequest {
    @NotBlank(message = "目标状态不能为空")
    private String targetStatus;

    private Long assigneeId;
    private String resolution;
    private String comment;
}
