package com.qq.mc.auth.dto;

import lombok.Builder;
import lombok.Data;

/**
 * POST /api/verifyAndBind 接口的响应
 */
@Data
@Builder
public class VerifyAndBindResponse {
    /**
     * 操作是否成功
     */
    private boolean success;

    /**
     * 错误码 (如果 success 为 false)
     */
    private String errorCode;

    /**
     * 错误信息 (如果 success 为 false)
     */
    private String errorMessage;
}