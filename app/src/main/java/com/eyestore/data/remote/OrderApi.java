package com.eyestore.data.remote;

import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.OrderDto;
import com.eyestore.data.model.OrderHistoryDto;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

import java.util.List;
import java.util.Map;

public interface OrderApi {
    @POST("/api/orders")
    Call<ApiResponse<OrderDto>> createOrder(
            @Header("Idempotency-Key") String idempotencyKey,
            @Body Map<String, Object> body
    );

    @GET("/api/orders")
    Call<ApiResponse<List<OrderDto>>> listOrders(@Query("scope") String scope);

    @GET("/api/orders/{id}")
    Call<ApiResponse<OrderDto>> getOrderDetail(@Path("id") String orderId);

    @POST("/api/orders/{id}/approve")
    Call<ApiResponse<OrderDto>> approveOrder(@Path("id") String orderId);

    @POST("/api/orders/{id}/reject")
    Call<ApiResponse<OrderDto>> rejectOrder(@Path("id") String orderId, @Body Map<String, String> body);

    @POST("/api/orders/{id}/cancel")
    Call<ApiResponse<OrderDto>> cancelOrder(@Path("id") String orderId, @Body Map<String, String> body);

    @GET("/api/orders/{id}/history")
    Call<ApiResponse<List<OrderHistoryDto>>> getOrderHistory(@Path("id") String orderId);

    @PATCH("/api/shipping/{orderId}/status")
    Call<ApiResponse<OrderDto>> advanceFulfillment(@Path("orderId") String orderId, @Body Map<String, String> body);
}
