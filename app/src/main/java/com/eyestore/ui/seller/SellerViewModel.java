package com.eyestore.ui.seller;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.eyestore.data.model.AnalyticsDto;
import com.eyestore.data.model.OrderDto;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.repository.AdminRepository;
import com.eyestore.data.repository.OrderRepository;
import com.eyestore.data.repository.ProductRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.ui.common.UiState;

import java.util.List;
import java.util.Map;

public class SellerViewModel extends AndroidViewModel {
    private final OrderRepository orderRepository = new OrderRepository();
    private final AdminRepository adminRepository = new AdminRepository();
    private final ProductRepository productRepository;

    private final MutableLiveData<UiState<AnalyticsDto>> analyticsState = new MutableLiveData<>();
    private final MutableLiveData<UiState<List<OrderDto>>> ordersState = new MutableLiveData<>();
    private final MutableLiveData<UiState<List<ProductDto>>> productsState = new MutableLiveData<>();
    private final MutableLiveData<UiState<List<Map<String, Object>>>> inventoryState = new MutableLiveData<>();
    private final MutableLiveData<UiState<List<Map<String, Object>>>> movementsState = new MutableLiveData<>();
    private final MutableLiveData<String> actionMessage = new MutableLiveData<>();

    private int analyticsDays = 7;

    public SellerViewModel(@NonNull Application application) {
        super(application);
        this.productRepository = new ProductRepository(application);
    }

    public LiveData<UiState<AnalyticsDto>> getAnalyticsState() { return analyticsState; }
    public LiveData<UiState<List<OrderDto>>> getOrdersState() { return ordersState; }
    public LiveData<UiState<List<ProductDto>>> getProductsState() { return productsState; }
    public LiveData<UiState<List<Map<String, Object>>>> getInventoryState() { return inventoryState; }
    public LiveData<UiState<List<Map<String, Object>>>> getMovementsState() { return movementsState; }
    public LiveData<String> getActionMessage() { return actionMessage; }

    public void loadAnalytics(int days) {
        this.analyticsDays = days;
        analyticsState.setValue(UiState.loading());
        adminRepository.getAnalytics(days, new RepoCallback<>() {
            @Override
            public void onSuccess(AnalyticsDto data) {
                analyticsState.postValue(UiState.success(data));
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                analyticsState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }

    public void loadOverview() {
        loadAnalytics(analyticsDays);
    }

    public void loadAllOrders() {
        ordersState.setValue(UiState.loading());
        orderRepository.listOrders("all", new RepoCallback<>() {
            @Override
            public void onSuccess(List<OrderDto> data) {
                if (data == null || data.isEmpty()) {
                    ordersState.postValue(UiState.empty("Chưa có đơn hàng nào cần xử lý."));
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

    public void loadSellerProducts() {
        productsState.setValue(UiState.loading());
        productRepository.getProducts(
                null, null, null, null, null, null,
                null, null, null, null, null, "newest", true, 1, 50,
                new RepoCallback<>() {
                    @Override
                    public void onSuccess(ProductDto.PagedProducts data) {
                        List<ProductDto> list = data != null ? data.items : List.of();
                        productsState.postValue(UiState.success(list));
                    }

                    @Override
                    public void onError(String errorCode, String message, boolean offline) {
                        productsState.postValue(UiState.error(errorCode, message, offline));
                    }
                }
        );
    }

    public void loadInventory() {
        inventoryState.setValue(UiState.loading());
        adminRepository.getInventoryList(new RepoCallback<>() {
            @Override
            public void onSuccess(List<Map<String, Object>> data) {
                inventoryState.postValue(UiState.success(data));
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                inventoryState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }

    public void loadInventoryMovements() {
        movementsState.setValue(UiState.loading());
        adminRepository.getInventoryMovements(new RepoCallback<>() {
            @Override
            public void onSuccess(List<Map<String, Object>> data) {
                movementsState.postValue(UiState.success(data));
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                movementsState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }

    public void approveOrder(String orderId) {
        orderRepository.approveOrder(orderId, new RepoCallback<>() {
            @Override
            public void onSuccess(OrderDto data) {
                actionMessage.postValue("Đã duyệt đơn #" + data.orderCode);
                loadAllOrders();
                loadOverview();
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                actionMessage.postValue(message);
            }
        });
    }

    public void rejectOrder(String orderId, String reason) {
        orderRepository.rejectOrder(orderId, reason, new RepoCallback<>() {
            @Override
            public void onSuccess(OrderDto data) {
                actionMessage.postValue("Đã từ chối đơn #" + data.orderCode + " và hoàn tồn kho.");
                loadAllOrders();
                loadOverview();
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                actionMessage.postValue(message);
            }
        });
    }

    public void advanceFulfillment(String orderId, String targetStatus) {
        orderRepository.advanceFulfillment(orderId, targetStatus, new RepoCallback<>() {
            @Override
            public void onSuccess(OrderDto data) {
                actionMessage.postValue("Đã cập nhật đơn #" + data.orderCode + " -> " + data.orderStatus);
                loadAllOrders();
                loadOverview();
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                actionMessage.postValue(message);
            }
        });
    }

    public void deleteProduct(String productId) {
        productRepository.deleteProduct(productId, new RepoCallback<>() {
            @Override
            public void onSuccess(Boolean data) {
                actionMessage.postValue("Đã ẩn sản phẩm " + productId);
                loadSellerProducts();
                loadOverview();
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                actionMessage.postValue(message);
            }
        });
    }

    public void adjustStock(String productId, int newStock, String reason) {
        adminRepository.adjustStock(productId, newStock, reason, new RepoCallback<>() {
            @Override
            public void onSuccess(Map<String, Object> data) {
                actionMessage.postValue("Đã điều chỉnh tồn kho " + productId + " -> " + newStock);
                loadInventory();
                loadOverview();
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                actionMessage.postValue(message);
            }
        });
    }
}
