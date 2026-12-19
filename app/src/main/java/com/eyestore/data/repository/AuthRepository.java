package com.eyestore.data.repository;

import android.content.Context;
import com.eyestore.core.logging.Logger;
import com.eyestore.core.network.ApiClient;
import com.eyestore.core.network.SessionManager;
import com.eyestore.data.model.AddressDto;
import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.UserDto;
import com.eyestore.data.remote.AuthApi;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AuthRepository {
    private final AuthApi authApi;
    private final SessionManager sessionManager;

    public AuthRepository(Context context) {
        this.authApi = ApiClient.create(AuthApi.class);
        this.sessionManager = SessionManager.getInstance(context);
    }

    public void login(String identifier, String password, RepoCallback<UserDto.AuthPayload> callback) {
        Map<String, String> body = new HashMap<>();
        body.put("identifier", identifier);
        body.put("password", password);
        authApi.login(body).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<UserDto.AuthPayload>> call,
                                   Response<ApiResponse<UserDto.AuthPayload>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    UserDto.AuthPayload payload = response.body().getData();
                    sessionManager.saveSession(
                            payload.user.id,
                            payload.user.fullName,
                            payload.user.email,
                            payload.user.roles,
                            payload.accessToken,
                            payload.refreshToken
                    );
                    callback.onSuccess(payload);
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<UserDto.AuthPayload>> call, Throwable t) {
                Logger.w("AUTH", "Login network failure: " + t.getMessage());
                callback.onError("NETWORK_ERROR", "Không thể kết nối máy chủ. Kiểm tra mạng của bạn.",
                        ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void register(String fullName, String email, String phone, String password,
                         String confirmPassword, boolean agreedToTerms,
                         RepoCallback<UserDto.AuthPayload> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("fullName", fullName);
        body.put("email", email);
        body.put("phone", phone);
        body.put("password", password);
        body.put("confirmPassword", confirmPassword);
        body.put("agreedToTerms", agreedToTerms);
        authApi.register(body).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<UserDto.AuthPayload>> call,
                                   Response<ApiResponse<UserDto.AuthPayload>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    UserDto.AuthPayload payload = response.body().getData();
                    sessionManager.saveSession(
                            payload.user.id,
                            payload.user.fullName,
                            payload.user.email,
                            payload.user.roles,
                            payload.accessToken,
                            payload.refreshToken
                    );
                    callback.onSuccess(payload);
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<UserDto.AuthPayload>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Không thể kết nối máy chủ.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void forgotPassword(String email, RepoCallback<Map<String, String>> callback) {
        Map<String, String> body = Map.of("email", email);
        authApi.forgotPassword(body).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<Map<String, String>>> call,
                                   Response<ApiResponse<Map<String, String>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<Map<String, String>>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi kết nối mạng.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void resetPassword(String email, String code, String newPassword, RepoCallback<Boolean> callback) {
        Map<String, String> body = Map.of("email", email, "code", code, "newPassword", newPassword);
        authApi.resetPassword(body).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<Map<String, Boolean>>> call,
                                   Response<ApiResponse<Map<String, Boolean>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(Boolean.TRUE);
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<Map<String, Boolean>>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi kết nối mạng.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void changePassword(String currentPassword, String newPassword, RepoCallback<Boolean> callback) {
        Map<String, String> body = Map.of("currentPassword", currentPassword, "newPassword", newPassword);
        authApi.changePassword(body).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<Map<String, Boolean>>> call,
                                   Response<ApiResponse<Map<String, Boolean>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(Boolean.TRUE);
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<Map<String, Boolean>>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi kết nối mạng.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void getProfile(RepoCallback<Map<String, Object>> callback) {
        authApi.getProfile().enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                   Response<ApiResponse<Map<String, Object>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Không thể tải hồ sơ.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void updateProfile(String fullName, String phone, RepoCallback<UserDto> callback) {
        authApi.updateProfile(Map.of("fullName", fullName, "phone", phone)).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<UserDto>> call, Response<ApiResponse<UserDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    UserDto updated = response.body().getData();
                    if (updated != null) {
                        sessionManager.saveSession(
                                updated.id,
                                updated.fullName,
                                updated.email,
                                updated.roles,
                                sessionManager.getAccessToken(),
                                sessionManager.getRefreshToken()
                        );
                    }
                    callback.onSuccess(updated);
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<UserDto>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Không thể cập nhật hồ sơ.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void listSavedAddresses(RepoCallback<List<AddressDto>> callback) {
        authApi.listSavedAddresses().enqueue(wrapAddressList(callback, "Không thể tải danh sách địa chỉ đã lưu."));
    }

    public void addAddress(Map<String, Object> body, RepoCallback<Map<String, Object>> callback) {
        authApi.addAddress(body).enqueue(wrapAddressMap(callback, "Không thể lưu địa chỉ."));
    }

    public void updateAddress(String addressId, Map<String, Object> body, RepoCallback<Map<String, Object>> callback) {
        authApi.updateAddress(addressId, body).enqueue(wrapAddressMap(callback, "Không thể cập nhật địa chỉ."));
    }

    public void setDefaultAddress(String addressId, RepoCallback<List<AddressDto>> callback) {
        authApi.setDefaultAddress(addressId).enqueue(wrapAddressList(callback, "Không thể đặt địa chỉ mặc định."));
    }

    public void deleteAddress(String addressId, RepoCallback<List<AddressDto>> callback) {
        authApi.deleteAddress(addressId).enqueue(wrapAddressList(callback, "Không thể xóa địa chỉ."));
    }

    private Callback<ApiResponse<Map<String, Object>>> wrapAddressMap(
            RepoCallback<Map<String, Object>> callback, String errMsg) {
        return new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                   Response<ApiResponse<Map<String, Object>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", errMsg, ApiErrorParser.isOfflineThrowable(t));
            }
        };
    }

    private Callback<ApiResponse<List<AddressDto>>> wrapAddressList(
            RepoCallback<List<AddressDto>> callback, String errMsg) {
        return new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<List<AddressDto>>> call,
                                   Response<ApiResponse<List<AddressDto>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<List<AddressDto>>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", errMsg, ApiErrorParser.isOfflineThrowable(t));
            }
        };
    }

    public void logout() {
        String rt = sessionManager.getRefreshToken();
        if (rt != null) {
            authApi.logout(Map.of("refreshToken", rt)).enqueue(new Callback<>() {
                @Override
                public void onResponse(Call<ApiResponse<Map<String, Boolean>>> call,
                                       Response<ApiResponse<Map<String, Boolean>>> response) {}
                @Override
                public void onFailure(Call<ApiResponse<Map<String, Boolean>>> call, Throwable t) {}
            });
        }
        sessionManager.clearSession();
    }
}
