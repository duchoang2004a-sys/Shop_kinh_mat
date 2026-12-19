package com.eyestore.data.remote;

import com.eyestore.data.model.ApiResponse;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;

import java.util.List;
import java.util.Map;

public interface InventoryApi {
    @GET("/api/inventory")
    Call<ApiResponse<List<Map<String, Object>>>> listAll();

    @GET("/api/inventory/{productId}")
    Call<ApiResponse<Map<String, Object>>> getByProduct(@Path("productId") String productId);

    @POST("/api/inventory/adjust")
    Call<ApiResponse<Map<String, Object>>> adjustStock(@Body Map<String, Object> body);

    @GET("/api/inventory/movements")
    Call<ApiResponse<List<Map<String, Object>>>> getMovements();
}
