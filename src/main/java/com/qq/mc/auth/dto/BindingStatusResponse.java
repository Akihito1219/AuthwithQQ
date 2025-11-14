package com.qq.mc.auth.dto;

import lombok.Builder;
import lombok.Data;

/**
 * GET /api/getBindingStatus 接口的响应
 */
@Data
@Builder
public class BindingStatusResponse {
    /**
     * 是否已永久绑定
     */
    private boolean isBound;

    /**
     * 临时绑定码 (如果未绑定)
     */
    private String bindingCode;

    /**
     * 绑定码过期时间 (如果未绑定)
     */
    private String expiresAt;
}