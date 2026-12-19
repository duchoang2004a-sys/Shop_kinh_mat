package com.eyestore.ui.orders;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.eyestore.data.model.OrderDto;
import com.eyestore.data.model.OrderHistoryDto;
import com.eyestore.data.repository.OrderRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.ui.common.UiState;

import java.util.List;

public class OrdersViewModel extends AndroidViewModel {
    private final OrderRepository repository = new OrderRepository();
    private final MutableLiveData<UiState<List<OrderDto>>> ordersState = new MutableLiveData<>();
    private final MutableLiveData<UiState<OrderDto>> detailState = new MutableLiveData<>();
    private final MutableLiveData<List<OrderHistoryDto>> historyState = new MutableLiveData<>();

    public OrdersViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<UiState<List<OrderDto>>> getOrdersState() { return ordersState; }
    public LiveData<UiState<OrderDto>> getDetailState() { return detailState; }
    public LiveData<List<OrderHistoryDto>> getHistoryState() { return historyState; }

    public void loadMyOrders() {
        ordersState.setValue(UiState.loading());
        repository.listOrders(null, new RepoCallback<>() {
            @Override
            public void onSuccess(List<OrderDto> data) {
                if (data == null || data.isEmpty()) {
                    ordersState.postValue(UiState.empty("Bạn chưa có đơn hàng nào."));
                } else {
                    ordersState.postValue(UiState.success(data));
                }
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                ordersState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }

    public void loadTracking(String orderId) {
        detailState.setValue(UiState.loading());
        repository.getOrderDetail(orderId, new RepoCallback<>() {
            @Override
            public void onSuccess(OrderDto data) {
                detailState.postValue(UiState.success(data));
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                detailState.postValue(UiState.error(errorCode, message, offline));
            }
        });
        repository.getOrderHistory(orderId, new RepoCallback<>() {
            @Override
            public void onSuccess(List<OrderHistoryDto> data) {
                historyState.postValue(data);
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {}
        });
    }

    public void cancelOrder(String orderId) {
        repository.cancelOrder(orderId, "Khách hàng hủy từ ứng dụng", new RepoCallback<>() {
            @Override
            public void onSuccess(OrderDto data) {
                detailState.postValue(UiState.success(data));
                loadTracking(orderId);
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                detailState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }
}
