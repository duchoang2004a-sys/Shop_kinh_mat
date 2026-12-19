package com.eyestore.data.repository;

import com.eyestore.core.network.ApiClient;
import com.eyestore.data.model.AddressDto;
import com.eyestore.data.model.AnalyticsDto;
import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.AuditLogDto;
import com.eyestore.data.model.NotificationDto;
import com.eyestore.data.model.PaymentDto;
import com.eyestore.data.model.UserDetailDto;
import com.eyestore.data.model.UserDto;
import com.eyestore.data.remote.AdminApi;
import com.eyestore.data.remote.InventoryApi;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.util.List;
import java.util.Map;

public class AdminRepository {
    private final AdminApi adminApi = ApiClient.create(AdminApi.class);
    private final InventoryApi inventoryApi = ApiClient.create(InventoryApi.class);

    public void getOverview(RepoCallback<Map<String, Object>> callback) {
        adminApi.getOverview().enqueue(wrapMap(callback, "Lỗi tải tổng quan."));
    }

    public void getAnalytics(int days, RepoCallback<AnalyticsDto> callback) {
        adminApi.getAnalytics(days).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<AnalyticsDto>> call, Response<ApiResponse<AnalyticsDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<AnalyticsDto>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi tải biểu đồ phân tích.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void searchUsers(String query, RepoCallback<List<UserDto>> callback) {
        searchUsers(query, null, null, callback);
    }

    public void searchUsers(String query, String role, String status, RepoCallback<List<UserDto>> callback) {
        adminApi.searchUsers(query, role, status).enqueue(wrapTypedList(callback, "Lỗi tải danh sách người dùng."));
    }

    public void getUserDetail(String userId, RepoCallback<UserDetailDto> callback) {
        adminApi.getUserDetail(userId).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<UserDetailDto>> call, Response<ApiResponse<UserDetailDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<UserDetailDto>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi tải chi tiết tài khoản.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void updateUserInfo(String userId, String fullName, String phone, RepoCallback<UserDto> callback) {
        adminApi.updateUserInfo(userId, Map.of("fullName", fullName, "phone", phone))
                .enqueue(wrapUser(callback));
    }

    public void grantRole(String userId, String role, RepoCallback<UserDto> callback) {
        adminApi.grantRole(userId, Map.of("role", role)).enqueue(wrapUser(callback));
    }

    public void revokeRole(String userId, String role, RepoCallback<UserDto> callback) {
        adminApi.revokeRole(userId, role).enqueue(wrapUser(callback));
    }

    public void updateUserStatus(String userId, String status, RepoCallback<UserDto> callback) {
        adminApi.updateUserStatus(userId, Map.of("status", status)).enqueue(wrapUser(callback));
    }

    public void deleteUser(String userId, String reason, RepoCallback<UserDto> callback) {
        adminApi.deleteUser(userId, reason != null ? reason : "Admin deletion").enqueue(wrapUser(callback));
    }

    public void getAuditLogs(RepoCallback<List<AuditLogDto>> callback) {
        adminApi.getAuditLogs().enqueue(wrapTypedList(callback, "Lỗi tải nhật ký kiểm toán."));
    }

    public void getSettings(RepoCallback<List<Map<String, Object>>> callback) {
        adminApi.getSettings().enqueue(wrapMapList(callback, "Lỗi tải cấu hình hệ thống."));
    }

    public void updateSetting(String key, String value, RepoCallback<Map<String, Object>> callback) {
        adminApi.updateSetting(Map.of("key", key, "value", value))
                .enqueue(wrapMap(callback, "Lỗi cập nhật cấu hình."));
    }

    public void getBankConfig(RepoCallback<Map<String, Object>> callback) {
        adminApi.getBankConfig().enqueue(wrapMap(callback, "Lỗi tải cấu hình ngân hàng."));
    }

    public void updateBankConfig(Map<String, Object> body, RepoCallback<Map<String, Object>> callback) {
        adminApi.updateBankConfig(body).enqueue(wrapMap(callback, "Lỗi cập nhật tài khoản ngân hàng."));
    }

    public void getShippingRule(RepoCallback<Map<String, Object>> callback) {
        adminApi.getShippingRule().enqueue(wrapMap(callback, "Lỗi tải cấu hình phí vận chuyển."));
    }

    public void updateShippingRule(Map<String, Object> body, RepoCallback<Map<String, Object>> callback) {
        adminApi.updateShippingRule(body).enqueue(wrapMap(callback, "Lỗi cập nhật cấu hình phí vận chuyển."));
    }

    public void getAdminProvinces(RepoCallback<List<AddressDto.VnProvinceDto>> callback) {
        adminApi.getAdminProvinces().enqueue(wrapTypedList(callback, "Lỗi tải danh sách vùng giao hàng."));
    }

    public void updateProvinceZone(String code, boolean active, Double surcharge,
                                   RepoCallback<Map<String, Object>> callback) {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("active", active);
        if (surcharge != null) body.put("surcharge", surcharge);
        adminApi.updateProvinceZone(code, body).enqueue(wrapMap(callback, "Lỗi cập nhật vùng giao hàng."));
    }

    public void getAdminPayments(RepoCallback<List<PaymentDto>> callback) {
        adminApi.getAdminPayments().enqueue(wrapTypedList(callback, "Lỗi tải danh sách giao dịch thanh toán."));
    }

    public void getAnomalyPayments(RepoCallback<List<PaymentDto>> callback) {
        adminApi.getAnomalyPayments().enqueue(wrapTypedList(callback, "Lỗi tải cảnh báo thanh toán bất thường."));
    }

    public void getWebhookEvents(RepoCallback<List<Map<String, Object>>> callback) {
        adminApi.getWebhookEvents().enqueue(wrapMapList(callback, "Lỗi tải nhật ký webhook."));
    }

    public void getInventoryList(RepoCallback<List<Map<String, Object>>> callback) {
        inventoryApi.listAll().enqueue(wrapMapList(callback, "Lỗi tải tồn kho."));
    }

    public void getInventoryMovements(RepoCallback<List<Map<String, Object>>> callback) {
        inventoryApi.getMovements().enqueue(wrapMapList(callback, "Lỗi tải lịch sử xuất nhập kho."));
    }

    public void adjustStock(String productId, int newStock, String reason, RepoCallback<Map<String, Object>> callback) {
        inventoryApi.adjustStock(Map.of(
                "productId", productId,
                "newStockOnHand", newStock,
                "reason", reason != null && !reason.isBlank() ? reason : "Seller adjustment"
        )).enqueue(wrapMap(callback, "Lỗi điều chỉnh tồn kho."));
    }

    public void getNotifications(RepoCallback<List<NotificationDto>> callback) {
        adminApi.getNotifications().enqueue(wrapTypedList(callback, "Lỗi tải thông báo."));
    }

    public void getUnreadNotificationCount(RepoCallback<Long> callback) {
        adminApi.getUnreadNotificationCount().enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<Map<String, Long>>> call,
                                   Response<ApiResponse<Map<String, Long>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    Map<String, Long> data = response.body().getData();
                    long unread = (data != null && data.get("unreadCount") != null) ? data.get("unreadCount") : 0L;
                    callback.onSuccess(unread);
                } else {
                    callback.onSuccess(0L);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<Map<String, Long>>> call, Throwable t) {
                callback.onSuccess(0L);
            }
        });
    }

    public void markNotificationRead(String id, RepoCallback<Boolean> callback) {
        adminApi.markNotificationRead(id).enqueue(new Callback<>() {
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
                callback.onError("NETWORK_ERROR", "Lỗi cập nhật thông báo.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void markAllNotificationsRead(RepoCallback<Boolean> callback) {
        adminApi.markAllNotificationsRead().enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                   Response<ApiResponse<Map<String, Object>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(Boolean.TRUE);
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi đánh dấu đã đọc tất cả.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    private <T> Callback<ApiResponse<List<T>>> wrapTypedList(RepoCallback<List<T>> callback, String errMsg) {
        return new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<List<T>>> call, Response<ApiResponse<List<T>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<List<T>>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", errMsg, ApiErrorParser.isOfflineThrowable(t));
            }
        };
    }

    private Callback<ApiResponse<UserDto>> wrapUser(RepoCallback<UserDto> callback) {
        return new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<UserDto>> call, Response<ApiResponse<UserDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<UserDto>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi cập nhật phân quyền.", ApiErrorParser.isOfflineThrowable(t));
            }
        };
    }

    private Callback<ApiResponse<Map<String, Object>>> wrapMap(
            RepoCallback<Map<String, Object>> callback, String errorMsg) {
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
                callback.onError("NETWORK_ERROR", errorMsg, ApiErrorParser.isOfflineThrowable(t));
            }
        };
    }

    private Callback<ApiResponse<List<Map<String, Object>>>> wrapMapList(
            RepoCallback<List<Map<String, Object>>> callback, String errorMsg) {
        return new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<List<Map<String, Object>>>> call,
                                   Response<ApiResponse<List<Map<String, Object>>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<List<Map<String, Object>>>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", errorMsg, ApiErrorParser.isOfflineThrowable(t));
            }
        };
    }
}
