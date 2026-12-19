package com.eyestore.data.repository;

import com.eyestore.data.model.ApiResponse;
import com.google.gson.Gson;
import okhttp3.ResponseBody;
import retrofit2.Response;

import java.io.IOException;

public final class ApiErrorParser {
    private static final Gson GSON = new Gson();

    private ApiErrorParser() {}

    public static <T> void dispatchError(Response<ApiResponse<T>> response, RepoCallback<?> callback) {
        try (ResponseBody err = response.errorBody()) {
            if (err != null) {
                String raw = err.string();
                ApiResponse<?> parsed = GSON.fromJson(raw, ApiResponse.class);
                if (parsed != null && parsed.getMessage() != null && !parsed.getMessage().isBlank()) {
                    String code = (parsed.getErrorCode() != null && !parsed.getErrorCode().isBlank())
                            ? parsed.getErrorCode()
                            : (response.code() == 403 ? "FORBIDDEN" : "HTTP_" + response.code());
                    callback.onError(code, parsed.getMessage(), false);
                    return;
                }
            }
        } catch (Exception ignored) {
        }
        if (response.code() == 403) {
            callback.onError("FORBIDDEN", "Bạn không có quyền thực hiện thao tác này.", false);
            return;
        }
        callback.onError("HTTP_" + response.code(), "Yêu cầu không thành công (mã " + response.code() + ").", false);
    }

    public static boolean isOfflineThrowable(Throwable t) {
        return t instanceof IOException;
    }
}
