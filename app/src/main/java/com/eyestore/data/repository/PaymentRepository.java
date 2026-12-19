package com.eyestore.data.repository;

import com.eyestore.core.network.ApiClient;
import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.PaymentDto;
import com.eyestore.data.remote.PaymentApi;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PaymentRepository {
    private final PaymentApi paymentApi = ApiClient.create(PaymentApi.class);

    public void getPaymentConfig(RepoCallback<PaymentDto.PaymentConfigDto> callback) {
        paymentApi.getPaymentConfig().enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<PaymentDto.PaymentConfigDto>> call,
                                   Response<ApiResponse<PaymentDto.PaymentConfigDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<PaymentDto.PaymentConfigDto>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Không thể tải cấu hình thanh toán.",
                        ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void createPayment(String idempotencyKey, String orderId, String provider,
                              String simulateOutcome, RepoCallback<PaymentDto> callback) {
        createPayment(idempotencyKey, orderId, provider, simulateOutcome, null, false, callback);
    }

    public void createPayment(String idempotencyKey, String orderId, String provider,
                              String simulateOutcome, BigDecimal expectedAmount,
                              boolean regenerateQr, RepoCallback<PaymentDto> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("orderId", orderId);
        body.put("provider", provider);
        if (simulateOutcome != null) {
            body.put("simulateOutcome", simulateOutcome);
        }
        if (expectedAmount != null) {
            body.put("expectedAmount", expectedAmount);
        }
        if (regenerateQr) {
            body.put("regenerateQr", true);
        }
        paymentApi.createPayment(idempotencyKey, body).enqueue(wrap(callback));
    }

    public void getMyPayments(RepoCallback<List<PaymentDto>> callback) {
        paymentApi.getMyPayments().enqueue(wrapList(callback, "Không thể tải lịch sử thanh toán của bạn."));
    }

    public void getPayment(String paymentId, RepoCallback<PaymentDto> callback) {
        paymentApi.getPayment(paymentId).enqueue(wrap(callback));
    }

    public void getPaymentsByOrder(String orderId, RepoCallback<List<PaymentDto>> callback) {
        paymentApi.getPaymentsByOrder(orderId).enqueue(
                wrapList(callback, "Không thể tải lịch sử giao dịch thanh toán."));
    }

    public void reconcilePayment(String paymentId, RepoCallback<PaymentDto> callback) {
        paymentApi.reconcilePayment(paymentId).enqueue(wrap(callback));
    }

    public void confirmManualBankTransfer(
            String paymentId,
            String bankTransactionRef,
            BigDecimal verifiedAmount,
            String note,
            RepoCallback<PaymentDto> callback
    ) {
        Map<String, Object> body = new HashMap<>();
        body.put("bankTransactionRef", bankTransactionRef);
        if (verifiedAmount != null) body.put("verifiedAmount", verifiedAmount);
        if (note != null) body.put("note", note);
        paymentApi.confirmManualBankTransfer(paymentId, body).enqueue(wrap(callback));
    }

    private Callback<ApiResponse<List<PaymentDto>>> wrapList(RepoCallback<List<PaymentDto>> callback, String errMsg) {
        return new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<List<PaymentDto>>> call,
                                   Response<ApiResponse<List<PaymentDto>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<List<PaymentDto>>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", errMsg, ApiErrorParser.isOfflineThrowable(t));
            }
        };
    }

    private Callback<ApiResponse<PaymentDto>> wrap(RepoCallback<PaymentDto> callback) {
        return new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<PaymentDto>> call, Response<ApiResponse<PaymentDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<PaymentDto>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi giao dịch thanh toán.", ApiErrorParser.isOfflineThrowable(t));
            }
        };
    }
}
