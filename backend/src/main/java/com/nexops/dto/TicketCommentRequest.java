package com.nexops.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

@Data
public class TicketCommentRequest {
    @NotBlank(message = "评论内容不能为空")
    private String content;
}
