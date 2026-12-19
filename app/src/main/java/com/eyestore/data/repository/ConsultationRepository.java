package com.eyestore.data.repository;

import com.eyestore.core.network.ApiClient;
import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.ConsultationDto;
import com.eyestore.data.remote.ConsultationApi;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.util.Map;

public class ConsultationRepository {
    private final ConsultationApi consultationApi = ApiClient.create(ConsultationApi.class);

    public void analyze(String query, RepoCallback<ConsultationDto> callback) {
        consultationApi.analyze(Map.of("query", query)).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<ConsultationDto>> call,
                                   Response<ApiResponse<ConsultationDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<ConsultationDto>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi kết nối máy chủ tư vấn.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }
}
