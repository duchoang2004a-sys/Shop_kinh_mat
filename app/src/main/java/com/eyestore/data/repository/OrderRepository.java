package com.eyestore.data.repository;

import com.eyestore.core.network.ApiClient;
import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.OrderDto;
import com.eyestore.data.model.OrderHistoryDto;
import com.eyestore.data.remote.OrderApi;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.util.List;
import java.util.Map;

public class OrderRepository {
    private final OrderApi orderApi = ApiClient.create(OrderApi.class);

    public void createOrder(String idempotencyKey, Map<String, Object> payload, RepoCallback<OrderDto> callback) {
        orderApi.createOrder(idempotencyKey, payload).enqueue(wrapSingle(callback));
    }

    public void listOrders(String scope, RepoCallback<List<OrderDto>> callback) {
        orderApi.listOrders(scope).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<List<OrderDto>>> call,
                                   Response<ApiResponse<List<OrderDto>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<List<OrderDto>>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Không thể tải danh sách đơn hàng.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void getOrderDetail(String orderId, RepoCallback<OrderDto> callback) {
        orderApi.getOrderDetail(orderId).enqueue(wrapSingle(callback));
    }

    public void approveOrder(String orderId, RepoCallback<OrderDto> callback) {
        orderApi.approveOrder(orderId).enqueue(wrapSingle(callback));
    }

    public void rejectOrder(String orderId, String reason, RepoCallback<OrderDto> callback) {
        orderApi.rejectOrder(orderId, Map.of("reason", reason)).enqueue(wrapSingle(callback));
    }

    public void cancelOrder(String orderId, String reason, RepoCallback<OrderDto> callback) {
        orderApi.cancelOrder(orderId, Map.of("reason", reason != null ? reason : "Khách hủy đơn")).enqueue(wrapSingle(callback));
    }

    public void advanceFulfillment(String orderId, String status, RepoCallback<OrderDto> callback) {
        orderApi.advanceFulfillment(orderId, Map.of("status", status)).enqueue(wrapSingle(callback));
    }

    public void getOrderHistory(String orderId, RepoCallback<List<OrderHistoryDto>> callback) {
        orderApi.getOrderHistory(orderId).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<List<OrderHistoryDto>>> call,
                                   Response<ApiResponse<List<OrderHistoryDto>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<List<OrderHistoryDto>>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Không thể tải lịch sử đơn hàng.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    private Callback<ApiResponse<OrderDto>> wrapSingle(RepoCallback<OrderDto> callback) {
        return new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<OrderDto>> call, Response<ApiResponse<OrderDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<OrderDto>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi kết nối đơn hàng.", ApiErrorParser.isOfflineThrowable(t));
            }
        };
    }
}
