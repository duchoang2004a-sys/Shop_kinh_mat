package com.eyestore.data.remote;

import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.CartItemDto;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Path;

import java.util.Map;

public interface CartApi {
    @GET("/api/cart")
    Call<ApiResponse<CartItemDto.CartPayload>> getCart();

    @POST("/api/cart/items")
    Call<ApiResponse<CartItemDto.CartPayload>> addItem(@Body Map<String, Object> body);

    @PATCH("/api/cart/items/{id}")
    Call<ApiResponse<CartItemDto.CartPayload>> updateItemQuantity(@Path("id") String itemId, @Body Map<String, Object> body);

    @DELETE("/api/cart/items/{id}")
    Call<ApiResponse<CartItemDto.CartPayload>> removeItem(@Path("id") String itemId);
}
