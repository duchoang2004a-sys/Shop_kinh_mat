package com.eyestore.data.model;

public class ApiResponse<T> {
    private boolean success;
    private String errorCode;
    private String message;
    private T data;

    public boolean isSuccess() { return success; }
    public String getErrorCode() { return errorCode; }
    public String getMessage() { return message; }
    public T getData() { return data; }
}
