package com.eyestore.data.remote;

import com.eyestore.data.model.AddressDto;
import com.eyestore.data.model.AnalyticsDto;
import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.AuditLogDto;
import com.eyestore.data.model.NotificationDto;
import com.eyestore.data.model.PaymentDto;
import com.eyestore.data.model.UserDetailDto;
import com.eyestore.data.model.UserDto;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

import java.util.List;
import java.util.Map;

public interface AdminApi {
    @GET("/api/users")
    Call<ApiResponse<List<UserDto>>> searchUsers(
            @Query("q") String query,
            @Query("role") String role,
            @Query("status") String status
    );

    @GET("/api/users/{id}")
    Call<ApiResponse<UserDetailDto>> getUserDetail(@Path("id") String userId);

    @PUT("/api/users/{id}")
    Call<ApiResponse<UserDto>> updateUserInfo(@Path("id") String userId, @Body Map<String, String> body);

    @POST("/api/users/{id}/roles")
    Call<ApiResponse<UserDto>> grantRole(@Path("id") String userId, @Body Map<String, String> body);

    @DELETE("/api/users/{id}/roles/{role}")
    Call<ApiResponse<UserDto>> revokeRole(@Path("id") String userId, @Path("role") String role);

    @PATCH("/api/users/{id}/status")
    Call<ApiResponse<UserDto>> updateUserStatus(@Path("id") String userId, @Body Map<String, String> body);

    @DELETE("/api/users/{id}")
    Call<ApiResponse<UserDto>> deleteUser(@Path("id") String userId, @Query("reason") String reason);

    @GET("/api/admin/overview")
    Call<ApiResponse<Map<String, Object>>> getOverview();

    @GET("/api/admin/analytics")
    Call<ApiResponse<AnalyticsDto>> getAnalytics(@Query("days") int days);

    @GET("/api/admin/audit-logs")
    Call<ApiResponse<List<AuditLogDto>>> getAuditLogs();

    @GET("/api/admin/settings")
    Call<ApiResponse<List<Map<String, Object>>>> getSettings();

    @PATCH("/api/admin/settings")
    Call<ApiResponse<Map<String, Object>>> updateSetting(@Body Map<String, String> body);

    @GET("/api/admin/bank-config")
    Call<ApiResponse<Map<String, Object>>> getBankConfig();

    @PUT("/api/admin/bank-config")
    Call<ApiResponse<Map<String, Object>>> updateBankConfig(@Body Map<String, Object> body);

    @GET("/api/admin/shipping-rule")
    Call<ApiResponse<Map<String, Object>>> getShippingRule();

    @PUT("/api/admin/shipping-rule")
    Call<ApiResponse<Map<String, Object>>> updateShippingRule(@Body Map<String, Object> body);

    @GET("/api/admin/vietnam-provinces")
    Call<ApiResponse<List<AddressDto.VnProvinceDto>>> getAdminProvinces();

    @PATCH("/api/admin/vietnam-provinces/{code}")
    Call<ApiResponse<Map<String, Object>>> updateProvinceZone(
            @Path("code") String code,
            @Body Map<String, Object> body
    );

    @GET("/api/admin/payments")
    Call<ApiResponse<List<PaymentDto>>> getAdminPayments();

    @GET("/api/admin/payments/anomalies")
    Call<ApiResponse<List<PaymentDto>>> getAnomalyPayments();

    @GET("/api/admin/webhooks")
    Call<ApiResponse<List<Map<String, Object>>>> getWebhookEvents();

    @GET("/api/notifications")
    Call<ApiResponse<List<NotificationDto>>> getNotifications();

    @GET("/api/notifications/unread-count")
    Call<ApiResponse<Map<String, Long>>> getUnreadNotificationCount();

    @PATCH("/api/notifications/{id}/read")
    Call<ApiResponse<Map<String, Boolean>>> markNotificationRead(@Path("id") String id);

    @PATCH("/api/notifications/read-all")
    Call<ApiResponse<Map<String, Object>>> markAllNotificationsRead();
}
