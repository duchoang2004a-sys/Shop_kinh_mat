package com.eyestore.common;

import org.springframework.http.HttpStatus;

public class BusinessException extends RuntimeException {
    private final HttpStatus status;
    private final ErrorCode errorCode;
    private final Object data;

    public BusinessException(HttpStatus status, ErrorCode errorCode, String message) {
        this(status, errorCode, message, null);
    }

    public BusinessException(HttpStatus status, ErrorCode errorCode, String message, Object data) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
        this.data = data;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public Object getData() {
        return data;
    }
}
