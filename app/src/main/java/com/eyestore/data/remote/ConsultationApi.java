package com.eyestore.data.remote;

import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.ConsultationDto;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;

import java.util.Map;

public interface ConsultationApi {
    @POST("/api/consultation/analyze")
    Call<ApiResponse<ConsultationDto>> analyze(@Body Map<String, String> body);
}
