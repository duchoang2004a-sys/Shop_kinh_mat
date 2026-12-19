package com.eyestore.data.repository;

import com.eyestore.core.network.ApiClient;
import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.CartItemDto;
import com.eyestore.data.remote.CartApi;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.util.HashMap;
import java.util.Map;

public class CartRepository {
    private final CartApi cartApi = ApiClient.create(CartApi.class);

    public void getCart(RepoCallback<CartItemDto.CartPayload> callback) {
        cartApi.getCart().enqueue(wrap(callback));
    }

    public void addItem(String productId, int quantity, String lensOption, RepoCallback<CartItemDto.CartPayload> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("productId", productId);
        body.put("quantity", quantity);
        body.put("lensOption", lensOption != null ? lensOption : "Standard");
        cartApi.addItem(body).enqueue(wrap(callback));
    }

    public void updateItemQuantity(String itemId, int quantity, RepoCallback<CartItemDto.CartPayload> callback) {
        cartApi.updateItemQuantity(itemId, Map.of("quantity", quantity)).enqueue(wrap(callback));
    }

    public void removeItem(String itemId, RepoCallback<CartItemDto.CartPayload> callback) {
        cartApi.removeItem(itemId).enqueue(wrap(callback));
    }

    private Callback<ApiResponse<CartItemDto.CartPayload>> wrap(RepoCallback<CartItemDto.CartPayload> callback) {
        return new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<CartItemDto.CartPayload>> call,
                                   Response<ApiResponse<CartItemDto.CartPayload>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<CartItemDto.CartPayload>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Không thể đồng bộ giỏ hàng.", ApiErrorParser.isOfflineThrowable(t));
            }
        };
    }
}
