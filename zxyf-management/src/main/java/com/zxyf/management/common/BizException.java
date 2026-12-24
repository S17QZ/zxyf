package com.zxyf.management.common;

/**
 * 业务异常，由 GlobalExceptionHandler 统一转换为 code=0 的响应。
 */
public class BizException extends RuntimeException {

    public BizException(String message) {
        super(message);
    }
}
