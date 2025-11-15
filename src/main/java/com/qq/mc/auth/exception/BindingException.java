package com.qq.mc.auth.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class BindingException extends RuntimeException {
    private final String errorCode;
    private final HttpStatus httpStatus;

    public BindingException(String errorCode, String message, HttpStatus httpStatus) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

    // 预定义的异常类型
    public static BindingException invalidCode() {
        return new BindingException("INVALID_CODE", "绑定码无效或已过期", HttpStatus.BAD_REQUEST);
    }

    public static BindingException mcidAlreadyBound() {
        return new BindingException("MCID_ALREADY_BOUND", "MC 玩家已被绑定", HttpStatus.CONFLICT);
    }

    public static BindingException qqidAlreadyBound() {
        return new BindingException("QQID_ALREADY_BOUND", "QQ ID 已被绑定", HttpStatus.CONFLICT);
    }

    public static BindingException qqidNotBound() {
        return new BindingException("QQID_NOT_BOUND", "QQ ID 未绑定任何 MC 玩家", HttpStatus.NOT_FOUND);
    }

    public static BindingException invalidData() {
        return new BindingException("INVALID_DATA", "请求数据格式不正确或缺少必要字段", HttpStatus.BAD_REQUEST);
    }
}