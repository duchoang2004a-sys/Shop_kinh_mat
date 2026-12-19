package com.eyestore.data.repository;

import com.eyestore.core.network.ApiClient;
import com.eyestore.data.model.AddressDto;
import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.ShippingQuoteDto;
import com.eyestore.data.remote.ShippingApi;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ShippingRepository {
    private final ShippingApi shippingApi = ApiClient.create(ShippingApi.class);

    public void calculateQuote(String province, Double lat, Double lng, BigDecimal subtotal,
                               boolean simulateMapFailure, RepoCallback<ShippingQuoteDto> callback) {
        calculateQuote(null, province, lat, lng, subtotal, simulateMapFailure, callback);
    }

    public void calculateQuote(String provinceCode, String province, Double lat, Double lng, BigDecimal subtotal,
                               boolean manualFallback, RepoCallback<ShippingQuoteDto> callback) {
        Map<String, Object> body = new HashMap<>();
        if (provinceCode != null && !provinceCode.isBlank()) {
            body.put("provinceCode", provinceCode);
        }
        body.put("province", province != null ? province : "");
        if (lat != null) body.put("latitude", lat);
        if (lng != null) body.put("longitude", lng);
        body.put("subtotal", subtotal != null ? subtotal : BigDecimal.ZERO);
        body.put("manualFallback", manualFallback);
        body.put("simulateMapFailure", manualFallback);

        shippingApi.calculateQuote(body).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<ShippingQuoteDto>> call,
                                   Response<ApiResponse<ShippingQuoteDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<ShippingQuoteDto>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Không thể tính phí vận chuyển.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void getProvinces(RepoCallback<List<AddressDto.VnProvinceDto>> callback) {
        shippingApi.getProvinces().enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<List<AddressDto.VnProvinceDto>>> call,
                                   Response<ApiResponse<List<AddressDto.VnProvinceDto>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<List<AddressDto.VnProvinceDto>>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Không thể tải danh mục tỉnh/thành.",
                        ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void getWards(String provinceCode, RepoCallback<List<AddressDto.VnWardDto>> callback) {
        shippingApi.getWards(provinceCode).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<List<AddressDto.VnWardDto>>> call,
                                   Response<ApiResponse<List<AddressDto.VnWardDto>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<List<AddressDto.VnWardDto>>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Không thể tải danh mục phường/xã.",
                        ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }
}
