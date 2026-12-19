package com.eyestore.data.remote;

import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.ProductDto;
import retrofit2.Call;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;

import java.util.List;
import java.util.Map;

public interface FavoriteApi {
    @GET("/api/favorites")
    Call<ApiResponse<List<ProductDto>>> getFavorites();

    @POST("/api/favorites/{productId}")
    Call<ApiResponse<Map<String, Object>>> addFavorite(@Path("productId") String productId);

    @DELETE("/api/favorites/{productId}")
    Call<ApiResponse<Map<String, Object>>> removeFavorite(@Path("productId") String productId);
}
