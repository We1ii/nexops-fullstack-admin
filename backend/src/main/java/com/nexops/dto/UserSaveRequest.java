package com.nexops.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.util.List;

@Data
public class UserSaveRequest {
    private Long id;

    @NotBlank(message = "用户名不能为空")
    private String username;

    private String password;

    @NotBlank(message = "姓名不能为空")
    private String nickname;

    private String email;
    private String phone;
    private String department;
    private Integer status = 1;
    private List<Long> roleIds;
}
