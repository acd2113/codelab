package com.oj.ojcopilot.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

/**
 * 重置密码请求 DTO — 用于 Bean Validation 手动校验
 * 在 UserController.resetPassword() 中由 Validator 校验
 */
@Data
public class ResetPasswordRequest {

    /** 邮箱可选（邮箱或手机号二选一）；提供时必须格式正确 */
    @Email(message = "邮箱格式不正确")
    private String email;

    /** 手机号可选（邮箱或手机号二选一）；提供时必须为中国大陆手机号格式 */
    @Pattern(regexp = "^(|1[3-9]\\d{9})$", message = "手机号格式不正确")
    private String phone;

    @NotBlank(message = "新密码不能为空")
    @Size(min = 8, message = "密码长度至少8位")
    @Pattern(regexp = "^(?=.*[a-zA-Z])(?=.*[0-9]).+$", message = "密码需包含字母和数字")
    private String newPassword;

    @NotBlank(message = "验证码不能为空")
    private String code;
}
