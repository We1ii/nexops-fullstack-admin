package com.nexops.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

@Data
public class ProfileUpdateRequest {
    @NotBlank(message = "姓名不能为空")
    private String nickname;
    private String email;
    private String phone;
    private String department;
}
