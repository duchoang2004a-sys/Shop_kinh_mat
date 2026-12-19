package com.eyestore.data.remote;

import com.eyestore.data.model.AddressDto;
import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.ShippingQuoteDto;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

import java.util.List;
import java.util.Map;

public interface ShippingApi {
    @POST("/api/shipping/quote")
    Call<ApiResponse<ShippingQuoteDto>> calculateQuote(@Body Map<String, Object> body);

    @GET("/api/shipping/vietnam-divisions")
    Call<ApiResponse<Map<String, Object>>> getVietnamDivisions();

    @GET("/api/shipping/vietnam-divisions/provinces")
    Call<ApiResponse<List<AddressDto.VnProvinceDto>>> getProvinces();

    @GET("/api/shipping/vietnam-divisions/wards")
    Call<ApiResponse<List<AddressDto.VnWardDto>>> getWards(@Query("provinceCode") String provinceCode);

    @GET("/api/shipping/vietnam-divisions/search")
    Call<ApiResponse<List<AddressDto.VnDivisionSearchDto>>> searchDivisions(
            @Query("q") String query,
            @Query("provinceCode") String provinceCode
    );

    @GET("/api/shipping/{orderId}")
    Call<ApiResponse<Map<String, Object>>> getShipment(@Path("orderId") String orderId);
}
