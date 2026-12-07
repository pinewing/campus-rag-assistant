package com.school.rag.common;

/** 业务异常：由全局异常处理器统一转成响应。 */
public class BusinessException extends RuntimeException {

    private final int code;

    public BusinessException(String message) {
        this(1, message);
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
