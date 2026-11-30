package com.nexops.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

@Data
public class TicketAcceptRequest {
    @NotNull(message = "请选择验收结果")
    private Boolean approved;

    @Min(value = 1, message = "评分最低为 1 星")
    @Max(value = 5, message = "评分最高为 5 星")
    private Integer rating;

    private String feedback;
}
