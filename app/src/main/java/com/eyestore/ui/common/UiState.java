package com.eyestore.ui.common;

public class UiState<T> {
    public enum Status {
        LOADING,
        SUCCESS,
        EMPTY,
        ERROR,
        OFFLINE,
        PERMISSION_DENIED,
        VALIDATION_ERROR
    }

    public final Status status;
    public final T data;
    public final String message;
    public final String errorCode;

    private UiState(Status status, T data, String message, String errorCode) {
        this.status = status;
        this.data = data;
        this.message = message;
        this.errorCode = errorCode;
    }

    public static <T> UiState<T> loading() {
        return new UiState<>(Status.LOADING, null, null, null);
    }

    public static <T> UiState<T> success(T data) {
        return new UiState<>(Status.SUCCESS, data, null, null);
    }

    public static <T> UiState<T> empty(String message) {
        return new UiState<>(Status.EMPTY, null, message, null);
    }

    public static <T> UiState<T> error(String errorCode, String message, boolean offline) {
        if ("FORBIDDEN".equals(errorCode)) {
            return new UiState<>(Status.PERMISSION_DENIED, null, message, errorCode);
        }
        if ("VALIDATION_ERROR".equals(errorCode)) {
            return new UiState<>(Status.VALIDATION_ERROR, null, message, errorCode);
        }
        if (offline || "OFFLINE".equals(errorCode)) {
            return new UiState<>(Status.OFFLINE, null, message, errorCode);
        }
        return new UiState<>(Status.ERROR, null, message, errorCode);
    }
}
