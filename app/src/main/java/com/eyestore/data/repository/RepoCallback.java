package com.eyestore.data.repository;

public interface RepoCallback<T> {
    void onSuccess(T data);
    void onError(String errorCode, String message, boolean offline);
}
