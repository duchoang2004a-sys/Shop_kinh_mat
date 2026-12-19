package com.eyestore.data.remote;

import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.PaymentDto;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Path;

import java.util.List;
import java.util.Map;

public interface PaymentApi {
    @GET("/api/payments/config")
    Call<ApiResponse<PaymentDto.PaymentConfigDto>> getPaymentConfig();

    @POST("/api/payments/create")
    Call<ApiResponse<PaymentDto>> createPayment(
            @Header("Idempotency-Key") String idempotencyKey,
            @Body Map<String, Object> body
    );

    @GET("/api/payments/my")
    Call<ApiResponse<List<PaymentDto>>> getMyPayments();

    @GET("/api/payments/{id}")
    Call<ApiResponse<PaymentDto>> getPayment(@Path("id") String paymentId);

    @GET("/api/payments/order/{orderId}")
    Call<ApiResponse<List<PaymentDto>>> getPaymentsByOrder(@Path("orderId") String orderId);

    @POST("/api/payments/{id}/reconcile")
    Call<ApiResponse<PaymentDto>> reconcilePayment(@Path("id") String paymentId);

    @POST("/api/payments/{id}/confirm-manual")
    Call<ApiResponse<PaymentDto>> confirmManualBankTransfer(
            @Path("id") String paymentId,
            @Body Map<String, Object> body
    );

    @POST("/api/payments/{id}/refund")
    Call<ApiResponse<Map<String, Object>>> refundPayment(
            @Path("id") String paymentId,
            @Body Map<String, String> body
    );
}
