package com.nexops.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

@Data
public class TicketCreateRequest {
    @NotBlank(message = "工单标题不能为空")
    private String title;

    @NotBlank(message = "问题描述不能为空")
    private String description;

    @NotBlank(message = "工单类型不能为空")
    private String category;

    @NotBlank(message = "优先级不能为空")
    private String priority;

    private Long assetId;
    private Long assigneeId;
    private Integer slaHours;
}
