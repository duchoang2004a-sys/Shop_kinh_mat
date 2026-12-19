package com.eyestore.data.remote;

import com.eyestore.data.model.AddressDto;
import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.UserDto;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;

import java.util.List;
import java.util.Map;

public interface AuthApi {
    @POST("/api/auth/login")
    Call<ApiResponse<UserDto.AuthPayload>> login(@Body Map<String, String> body);

    @POST("/api/auth/register")
    Call<ApiResponse<UserDto.AuthPayload>> register(@Body Map<String, Object> body);

    @POST("/api/auth/refresh")
    Call<ApiResponse<UserDto.AuthPayload>> refresh(@Body Map<String, String> body);

    @POST("/api/auth/logout")
    Call<ApiResponse<Map<String, Boolean>>> logout(@Body Map<String, String> body);

    @POST("/api/auth/forgot-password")
    Call<ApiResponse<Map<String, String>>> forgotPassword(@Body Map<String, String> body);

    @POST("/api/auth/reset-password")
    Call<ApiResponse<Map<String, Boolean>>> resetPassword(@Body Map<String, String> body);

    @POST("/api/auth/change-password")
    Call<ApiResponse<Map<String, Boolean>>> changePassword(@Body Map<String, String> body);

    @GET("/api/auth/me")
    Call<ApiResponse<UserDto>> me();

    @GET("/api/profile")
    Call<ApiResponse<Map<String, Object>>> getProfile();

    @PATCH("/api/profile")
    Call<ApiResponse<UserDto>> updateProfile(@Body Map<String, String> body);

    @GET("/api/profile/addresses")
    Call<ApiResponse<List<AddressDto>>> listSavedAddresses();

    @POST("/api/profile/addresses")
    Call<ApiResponse<Map<String, Object>>> addAddress(@Body Map<String, Object> body);

    @PUT("/api/profile/addresses/{id}")
    Call<ApiResponse<Map<String, Object>>> updateAddress(@Path("id") String addressId, @Body Map<String, Object> body);

    @PATCH("/api/profile/addresses/{id}/default")
    Call<ApiResponse<List<AddressDto>>> setDefaultAddress(@Path("id") String addressId);

    @DELETE("/api/profile/addresses/{id}")
    Call<ApiResponse<List<AddressDto>>> deleteAddress(@Path("id") String addressId);
}
