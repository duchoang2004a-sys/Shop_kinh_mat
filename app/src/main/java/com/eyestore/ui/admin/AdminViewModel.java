package com.eyestore.ui.admin;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.eyestore.data.model.AddressDto;
import com.eyestore.data.model.AnalyticsDto;
import com.eyestore.data.model.AuditLogDto;
import com.eyestore.data.model.CatalogMetadataDto;
import com.eyestore.data.model.OrderDto;
import com.eyestore.data.model.PaymentDto;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.model.UserDetailDto;
import com.eyestore.data.model.UserDto;
import com.eyestore.data.repository.AdminRepository;
import com.eyestore.data.repository.OrderRepository;
import com.eyestore.data.repository.PaymentRepository;
import com.eyestore.data.repository.ProductRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.ui.common.UiState;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class AdminViewModel extends AndroidViewModel {
    private final AdminRepository repository = new AdminRepository();
    private final PaymentRepository paymentRepository = new PaymentRepository();
    private final OrderRepository orderRepository = new OrderRepository();
    private final ProductRepository productRepository;

    private final MutableLiveData<UiState<AnalyticsDto>> analyticsState = new MutableLiveData<>();
    private final MutableLiveData<UiState<List<OrderDto>>> ordersState = new MutableLiveData<>();
    private final MutableLiveData<UiState<List<ProductDto>>> productsState = new MutableLiveData<>();
    private final MutableLiveData<UiState<List<UserDto>>> usersState = new MutableLiveData<>();
    private final MutableLiveData<UiState<UserDetailDto>> userDetailState = new MutableLiveData<>();
    private final MutableLiveData<UiState<List<AuditLogDto>>> auditState = new MutableLiveData<>();
    private final MutableLiveData<UiState<List<Map<String, Object>>>> settingsState = new MutableLiveData<>();
    private final MutableLiveData<UiState<CatalogMetadataDto>> catalogState = new MutableLiveData<>();
    private final MutableLiveData<Map<String, Object>> bankConfigState = new MutableLiveData<>();
    private final MutableLiveData<Map<String, Object>> shippingRuleState = new MutableLiveData<>();
    private final MutableLiveData<List<AddressDto.VnProvinceDto>> adminProvincesState = new MutableLiveData<>();
    private final MutableLiveData<List<PaymentDto>> adminPaymentsState = new MutableLiveData<>();
    private final MutableLiveData<List<PaymentDto>> anomalyPaymentsState = new MutableLiveData<>();
    private final MutableLiveData<List<Map<String, Object>>> webhookEventsState = new MutableLiveData<>();
    private final MutableLiveData<String> statusMessage = new MutableLiveData<>();

    private String lastUserQuery = null;
    private String lastUserRole = null;
    private String lastUserStatus = null;

    public AdminViewModel(@NonNull Application application) {
        super(application);
        this.productRepository = new ProductRepository(application);
    }

    public LiveData<UiState<AnalyticsDto>> getAnalyticsState() { return analyticsState; }
    public LiveData<UiState<List<OrderDto>>> getOrdersState() { return ordersState; }
    public LiveData<UiState<List<ProductDto>>> getProductsState() { return productsState; }
    public LiveData<UiState<List<UserDto>>> getUsersState() { return usersState; }
    public LiveData<UiState<UserDetailDto>> getUserDetailState() { return userDetailState; }
    public LiveData<UiState<List<AuditLogDto>>> getAuditState() { return auditState; }
    public LiveData<UiState<List<Map<String, Object>>>> getSettingsState() { return settingsState; }
    public LiveData<UiState<CatalogMetadataDto>> getCatalogState() { return catalogState; }
    public LiveData<Map<String, Object>> getBankConfigState() { return bankConfigState; }
    public LiveData<Map<String, Object>> getShippingRuleState() { return shippingRuleState; }
    public LiveData<List<AddressDto.VnProvinceDto>> getAdminProvincesState() { return adminProvincesState; }
    public LiveData<List<PaymentDto>> getAdminPaymentsState() { return adminPaymentsState; }
    public LiveData<List<PaymentDto>> getAnomalyPaymentsState() { return anomalyPaymentsState; }
    public LiveData<List<Map<String, Object>>> getWebhookEventsState() { return webhookEventsState; }
    public LiveData<String> getStatusMessage() { return statusMessage; }

    public void loadAnalytics(int days) {
        analyticsState.setValue(UiState.loading());
        repository.getAnalytics(days, new RepoCallback<>() {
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

    public void loadOrders() {
        ordersState.setValue(UiState.loading());
        orderRepository.listOrders("all", new RepoCallback<>() {
            @Override
            public void onSuccess(List<OrderDto> data) {
                if (data == null || data.isEmpty()) {
                    ordersState.postValue(UiState.empty("Chưa có đơn hàng nào."));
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

    public void approveOrder(String orderId) {
        orderRepository.approveOrder(orderId, new RepoCallback<>() {
            @Override
            public void onSuccess(OrderDto data) {
                statusMessage.postValue("Đã duyệt đơn #" + data.orderCode);
                loadOrders();
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) {
                statusMessage.postValue(message);
            }
        });
    }

    public void rejectOrder(String orderId, String reason) {
        orderRepository.rejectOrder(orderId, reason, new RepoCallback<>() {
            @Override
            public void onSuccess(OrderDto data) {
                statusMessage.postValue("Đã từ chối đơn #" + data.orderCode);
                loadOrders();
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) {
                statusMessage.postValue(message);
            }
        });
    }

    public void advanceFulfillment(String orderId, String targetStatus) {
        orderRepository.advanceFulfillment(orderId, targetStatus, new RepoCallback<>() {
            @Override
            public void onSuccess(OrderDto data) {
                statusMessage.postValue("Đã cập nhật đơn #" + data.orderCode + " -> " + data.orderStatus);
                loadOrders();
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) {
                statusMessage.postValue(message);
            }
        });
    }

    public void loadProducts() {
        productsState.setValue(UiState.loading());
        productRepository.getProducts(
                null, null, null, null, null, null,
                null, null, null, null, null, "newest", true, 1, 50,
                new RepoCallback<>() {
                    @Override
                    public void onSuccess(ProductDto.PagedProducts data) {
                        productsState.postValue(UiState.success(data != null ? data.items : List.of()));
                    }
                    @Override
                    public void onError(String errorCode, String message, boolean offline) {
                        productsState.postValue(UiState.error(errorCode, message, offline));
                    }
                }
        );
    }

    public void deleteProduct(String productId) {
        productRepository.deleteProduct(productId, new RepoCallback<>() {
            @Override
            public void onSuccess(Boolean data) {
                statusMessage.postValue("Đã ẩn sản phẩm " + productId);
                loadProducts();
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) {
                statusMessage.postValue(message);
            }
        });
    }

    public void loadUsers() {
        searchUsers(lastUserQuery, lastUserRole, lastUserStatus);
    }

    public void searchUsers(String query, String role, String status) {
        this.lastUserQuery = (query != null && !query.isBlank()) ? query.trim() : null;
        this.lastUserRole = (role != null && !role.isBlank()) ? role : null;
        this.lastUserStatus = (status != null && !status.isBlank()) ? status : null;
        usersState.setValue(UiState.loading());
        repository.searchUsers(this.lastUserQuery, this.lastUserRole, this.lastUserStatus, new RepoCallback<>() {
            @Override
            public void onSuccess(List<UserDto> data) { usersState.postValue(UiState.success(data)); }
            @Override
            public void onError(String errorCode, String message, boolean offline) {
                usersState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }

    public void loadUserDetail(String userId) {
        userDetailState.setValue(UiState.loading());
        repository.getUserDetail(userId, new RepoCallback<>() {
            @Override
            public void onSuccess(UserDetailDto data) {
                userDetailState.postValue(UiState.success(data));
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) {
                userDetailState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }

    public void updateUserInfo(String userId, String fullName, String phone) {
        repository.updateUserInfo(userId, fullName, phone, new RepoCallback<>() {
            @Override
            public void onSuccess(UserDto data) {
                statusMessage.postValue("Đã cập nhật thông tin tài khoản: " + data.fullName);
                loadUsers();
                loadUserDetail(userId);
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) {
                statusMessage.postValue(message);
            }
        });
    }

    public void loadCatalog() {
        catalogState.setValue(UiState.loading());
        productRepository.getCatalogMetadata(new RepoCallback<>() {
            @Override
            public void onSuccess(CatalogMetadataDto data) { catalogState.postValue(UiState.success(data)); }
            @Override
            public void onError(String errorCode, String message, boolean offline) {
                catalogState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }

    public void saveCategory(String id, String slug, String name) {
        RepoCallback<CatalogMetadataDto.CategoryItem> cb = new RepoCallback<>() {
            @Override
            public void onSuccess(CatalogMetadataDto.CategoryItem data) {
                statusMessage.postValue("Đã lưu danh mục: " + data.name + " (" + data.slug + ")");
                loadCatalog();
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) { statusMessage.postValue(message); }
        };
        if (id == null || id.isBlank()) productRepository.createCategory(slug, name, cb);
        else productRepository.updateCategory(id, slug, name, cb);
    }

    public void saveBrand(String id, String name, String originCountry) {
        RepoCallback<CatalogMetadataDto.BrandItem> cb = new RepoCallback<>() {
            @Override
            public void onSuccess(CatalogMetadataDto.BrandItem data) {
                statusMessage.postValue("Đã lưu thương hiệu: " + data.name);
                loadCatalog();
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) { statusMessage.postValue(message); }
        };
        if (id == null || id.isBlank()) productRepository.createBrand(name, originCountry, cb);
        else productRepository.updateBrand(id, name, originCountry, cb);
    }

    public void loadAuditLogs() {
        auditState.setValue(UiState.loading());
        repository.getAuditLogs(new RepoCallback<>() {
            @Override
            public void onSuccess(List<AuditLogDto> data) { auditState.postValue(UiState.success(data)); }
            @Override
            public void onError(String errorCode, String message, boolean offline) {
                auditState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }

    public void loadSettings() {
        settingsState.setValue(UiState.loading());
        repository.getSettings(new RepoCallback<>() {
            @Override
            public void onSuccess(List<Map<String, Object>> data) { settingsState.postValue(UiState.success(data)); }
            @Override
            public void onError(String errorCode, String message, boolean offline) {
                settingsState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }

    public void updateSetting(String key, String value) {
        repository.updateSetting(key, value, new RepoCallback<>() {
            @Override
            public void onSuccess(Map<String, Object> data) {
                statusMessage.postValue("Đã lưu cấu hình: " + key + " = " + value);
                loadSettings();
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) { statusMessage.postValue(message); }
        });
    }

    public void loadBankConfig() {
        repository.getBankConfig(new RepoCallback<>() {
            @Override
            public void onSuccess(Map<String, Object> data) { bankConfigState.postValue(data); }
            @Override
            public void onError(String errorCode, String message, boolean offline) { statusMessage.postValue(message); }
        });
    }

    public void updateBankConfig(Map<String, Object> body) {
        repository.updateBankConfig(body, new RepoCallback<>() {
            @Override
            public void onSuccess(Map<String, Object> data) {
                bankConfigState.postValue(data);
                statusMessage.postValue("Đã cập nhật tài khoản ngân hàng nhận VietQR.");
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) { statusMessage.postValue(message); }
        });
    }

    public void loadShippingAndZones() {
        repository.getShippingRule(new RepoCallback<>() {
            @Override
            public void onSuccess(Map<String, Object> data) { shippingRuleState.postValue(data); }
            @Override
            public void onError(String errorCode, String message, boolean offline) { statusMessage.postValue(message); }
        });
        repository.getAdminProvinces(new RepoCallback<>() {
            @Override
            public void onSuccess(List<AddressDto.VnProvinceDto> data) { adminProvincesState.postValue(data); }
            @Override
            public void onError(String errorCode, String message, boolean offline) { statusMessage.postValue(message); }
        });
    }

    public void updateShippingRule(Map<String, Object> body) {
        repository.updateShippingRule(body, new RepoCallback<>() {
            @Override
            public void onSuccess(Map<String, Object> data) {
                shippingRuleState.postValue(data);
                statusMessage.postValue("Đã cập nhật quy tắc tính phí vận chuyển.");
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) { statusMessage.postValue(message); }
        });
    }

    public void updateProvinceZone(String code, boolean active, Double surcharge) {
        repository.updateProvinceZone(code, active, surcharge, new RepoCallback<>() {
            @Override
            public void onSuccess(Map<String, Object> data) {
                statusMessage.postValue("Đã cập nhật vùng giao hàng " + code + " (active=" + active + ")");
                loadShippingAndZones();
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) { statusMessage.postValue(message); }
        });
    }

    public void loadPaymentMonitoring() {
        repository.getAdminPayments(new RepoCallback<>() {
            @Override
            public void onSuccess(List<PaymentDto> data) { adminPaymentsState.postValue(data); }
            @Override
            public void onError(String errorCode, String message, boolean offline) { statusMessage.postValue(message); }
        });
        repository.getAnomalyPayments(new RepoCallback<>() {
            @Override
            public void onSuccess(List<PaymentDto> data) { anomalyPaymentsState.postValue(data); }
            @Override
            public void onError(String errorCode, String message, boolean offline) {}
        });
        repository.getWebhookEvents(new RepoCallback<>() {
            @Override
            public void onSuccess(List<Map<String, Object>> data) { webhookEventsState.postValue(data); }
            @Override
            public void onError(String errorCode, String message, boolean offline) {}
        });
    }

    public void confirmManualPayment(String paymentId, String bankRef, BigDecimal verifiedAmount, String note) {
        paymentRepository.confirmManualBankTransfer(paymentId, bankRef, verifiedAmount, note, new RepoCallback<>() {
            @Override
            public void onSuccess(PaymentDto data) {
                statusMessage.postValue("Super Admin đã xác nhận thanh toán #" + data.id);
                loadPaymentMonitoring();
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) { statusMessage.postValue(message); }
        });
    }

    public void toggleSellerRole(UserDto user) { toggleRole(user, "SELLER"); }
    public void toggleAdminRole(UserDto user) { toggleRole(user, "SUPER_ADMIN"); }

    public void toggleRoleForUser(String userId, boolean currentlyHasRole, String roleName) {
        RepoCallback<UserDto> cb = new RepoCallback<>() {
            @Override
            public void onSuccess(UserDto data) {
                statusMessage.postValue("Đã cập nhật quyền " + roleName + " cho " + data.email);
                loadUsers();
                loadUserDetail(userId);
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) { statusMessage.postValue(message); }
        };
        if (currentlyHasRole) repository.revokeRole(userId, roleName, cb);
        else repository.grantRole(userId, roleName, cb);
    }

    private void toggleRole(UserDto user, String roleName) {
        boolean hasRole = user.roles != null && user.roles.contains(roleName);
        toggleRoleForUser(user.id, hasRole, roleName);
    }

    public void toggleLockStatus(UserDto user) {
        String nextStatus = "LOCKED".equals(user.status) ? "ACTIVE" : "LOCKED";
        updateLockStatusById(user.id, nextStatus);
    }

    public void updateLockStatusById(String userId, String nextStatus) {
        repository.updateUserStatus(userId, nextStatus, new RepoCallback<>() {
            @Override
            public void onSuccess(UserDto data) {
                statusMessage.postValue("Đã chuyển trạng thái " + data.email + " -> " + data.status);
                loadUsers();
                loadUserDetail(userId);
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) { statusMessage.postValue(message); }
        });
    }

    public void demoteToCustomer(UserDto user) {
        RepoCallback<UserDto> cb = new RepoCallback<>() {
            @Override
            public void onSuccess(UserDto data) {
                statusMessage.postValue("Đã hạ quyền tài khoản " + data.email + " xuống Customer");
                loadUsers();
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) { statusMessage.postValue(message); }
        };
        if (user.roles != null && user.roles.contains("SUPER_ADMIN")) {
            repository.revokeRole(user.id, "SUPER_ADMIN", new RepoCallback<>() {
                @Override public void onSuccess(UserDto d) {
                    repository.revokeRole(user.id, "SELLER", cb);
                }
                @Override public void onError(String c, String m, boolean o) { statusMessage.postValue(m); }
            });
        } else if (user.roles != null && user.roles.contains("SELLER")) {
            repository.revokeRole(user.id, "SELLER", cb);
        } else {
            statusMessage.postValue("Tài khoản đã là Customer.");
        }
    }

    public void deleteUser(UserDto user, String reason) {
        repository.deleteUser(user.id, reason, new RepoCallback<>() {
            @Override
            public void onSuccess(UserDto data) {
                statusMessage.postValue("Đã xóa tài khoản " + (data != null ? data.email : user.email));
                loadUsers();
            }
            @Override
            public void onError(String errorCode, String message, boolean offline) { statusMessage.postValue(message); }
        });
    }
}
