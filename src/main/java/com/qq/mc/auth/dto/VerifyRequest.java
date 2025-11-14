package com.qq.mc.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * POST /api/verifyAndBind 接口的请求体
 */
@Data
public class VerifyRequest {

    /**
     * 6位数字绑定码
     */
    @NotBlank(message = "Binding code is required")
    @Pattern(regexp = "^\\d{6}$", message = "Binding code must be 6 digits")
    private String code;

    /**
     * QQ ID
     */
    @NotBlank(message = "QQ ID is required")
    private String qqId;
}