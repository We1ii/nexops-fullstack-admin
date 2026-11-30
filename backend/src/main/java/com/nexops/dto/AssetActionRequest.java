package com.nexops.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

@Data
public class AssetActionRequest {
    @NotBlank(message = "操作类型不能为空")
    private String actionType; // ASSIGN, RETURN, REPAIR, FINISH_REPAIR, SCRAP

    private Long targetOwnerId;
    private String targetLocation;
    private String remark;
}
