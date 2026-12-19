package com.eyestore.ui.checkout;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.eyestore.data.model.AddressDto;
import com.eyestore.data.model.CartItemDto;
import com.eyestore.data.model.OrderDto;
import com.eyestore.data.model.PaymentDto;
import com.eyestore.data.model.ShippingQuoteDto;
import com.eyestore.data.repository.AuthRepository;
import com.eyestore.data.repository.CartRepository;
import com.eyestore.data.repository.OrderRepository;
import com.eyestore.data.repository.PaymentRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.data.repository.ShippingRepository;
import com.eyestore.domain.rules.VietnamAddressCatalog;
import com.eyestore.domain.usecase.ValidateCheckoutUseCase;
import com.eyestore.ui.common.UiState;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class CheckoutViewModel extends AndroidViewModel {
    private final CartRepository cartRepository = new CartRepository();
    private final ShippingRepository shippingRepository = new ShippingRepository();
    private final OrderRepository orderRepository = new OrderRepository();
    private final PaymentRepository paymentRepository = new PaymentRepository();
    private final AuthRepository authRepository;
    private final ValidateCheckoutUseCase validateUseCase = new ValidateCheckoutUseCase();

    private final MutableLiveData<UiState<CartItemDto.CartPayload>> cartState = new MutableLiveData<>();
    private final MutableLiveData<UiState<ShippingQuoteDto>> quoteState = new MutableLiveData<>();
    private final MutableLiveData<UiState<OrderDto>> orderState = new MutableLiveData<>();
    private final MutableLiveData<List<AddressDto>> savedAddressesState = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<PaymentDto.PaymentConfigDto> paymentConfigState = new MutableLiveData<>();
    private final MutableLiveData<String> addressActionMessage = new MutableLiveData<>();

    private String idempotencyKey = UUID.randomUUID().toString();

    public CheckoutViewModel(@NonNull Application application) {
        super(application);
        this.authRepository = new AuthRepository(application.getApplicationContext());
    }

    public LiveData<UiState<CartItemDto.CartPayload>> getCartState() { return cartState; }
    public LiveData<UiState<ShippingQuoteDto>> getQuoteState() { return quoteState; }
    public LiveData<UiState<OrderDto>> getOrderState() { return orderState; }
    public LiveData<List<AddressDto>> getSavedAddressesState() { return savedAddressesState; }
    public LiveData<PaymentDto.PaymentConfigDto> getPaymentConfigState() { return paymentConfigState; }
    public LiveData<String> getAddressActionMessage() { return addressActionMessage; }

    public void loadInitialData() {
        loadCartForCheckout();
        loadSavedAddresses();
        loadPaymentConfig();
        syncRemoteVietnamCatalog();
    }

    public void loadCartForCheckout() {
        cartState.setValue(UiState.loading());
        cartRepository.getCart(new RepoCallback<>() {
            @Override
            public void onSuccess(CartItemDto.CartPayload data) {
                cartState.postValue(UiState.success(data));
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                cartState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }

    public void loadSavedAddresses() {
        authRepository.listSavedAddresses(new RepoCallback<>() {
            @Override
            public void onSuccess(List<AddressDto> data) {
                savedAddressesState.postValue(data != null ? data : new ArrayList<>());
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                // Keep existing list silently when offline
            }
        });
    }

    public void loadPaymentConfig() {
        paymentRepository.getPaymentConfig(new RepoCallback<>() {
            @Override
            public void onSuccess(PaymentDto.PaymentConfigDto data) {
                if (data != null) paymentConfigState.postValue(data);
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {}
        });
    }

    public void syncRemoteVietnamCatalog() {
        shippingRepository.getProvinces(new RepoCallback<>() {
            @Override
            public void onSuccess(List<AddressDto.VnProvinceDto> provinces) {
                if (provinces == null || provinces.isEmpty()) return;
                List<VietnamAddressCatalog.ProvinceItem> mappedProvs = new ArrayList<>();
                for (AddressDto.VnProvinceDto p : provinces) {
                    if (p.code == null || p.name == null) continue;
                    mappedProvs.add(new VietnamAddressCatalog.ProvinceItem(
                            p.code,
                            p.name,
                            p.regionZone != null ? p.regionZone : "OTHER",
                            p.centerLat != null ? p.centerLat.doubleValue() : 10.7769,
                            p.centerLng != null ? p.centerLng.doubleValue() : 106.7009,
                            p.isActive
                    ));
                }
                if (!mappedProvs.isEmpty()) {
                    // Preserve bundled wards when updating active province statuses
                    List<VietnamAddressCatalog.WardItem> currentWards = new ArrayList<>();
                    for (VietnamAddressCatalog.ProvinceItem prov : mappedProvs) {
                        currentWards.addAll(VietnamAddressCatalog.getWardsByProvince(prov.code));
                    }
                    if (!currentWards.isEmpty()) {
                        VietnamAddressCatalog.replaceFromRemote(mappedProvs, currentWards);
                    }
                }
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {}
        });
    }

    public void saveAddressToProfile(String editingAddressId, Map<String, Object> body) {
        if (editingAddressId != null && !editingAddressId.isBlank()) {
            authRepository.updateAddress(editingAddressId, body, new RepoCallback<>() {
                @Override
                public void onSuccess(Map<String, Object> data) {
                    addressActionMessage.postValue("Đã cập nhật địa chỉ giao hàng.");
                    loadSavedAddresses();
                }

                @Override
                public void onError(String errorCode, String message, boolean offline) {
                    addressActionMessage.postValue(message);
                }
            });
        } else {
            authRepository.addAddress(body, new RepoCallback<>() {
                @Override
                public void onSuccess(Map<String, Object> data) {
                    addressActionMessage.postValue("Đã lưu địa chỉ giao hàng mới.");
                    loadSavedAddresses();
                }

                @Override
                public void onError(String errorCode, String message, boolean offline) {
                    addressActionMessage.postValue(message);
                }
            });
        }
    }

    public void setDefaultAddress(String addressId) {
        authRepository.setDefaultAddress(addressId, new RepoCallback<>() {
            @Override
            public void onSuccess(List<AddressDto> data) {
                savedAddressesState.postValue(data != null ? data : new ArrayList<>());
                addressActionMessage.postValue("Đã đặt làm địa chỉ mặc định.");
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                addressActionMessage.postValue(message);
            }
        });
    }

    public void deleteAddress(String addressId) {
        authRepository.deleteAddress(addressId, new RepoCallback<>() {
            @Override
            public void onSuccess(List<AddressDto> data) {
                savedAddressesState.postValue(data != null ? data : new ArrayList<>());
                addressActionMessage.postValue("Đã xóa địa chỉ đã lưu.");
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                addressActionMessage.postValue(message);
            }
        });
    }

    public void calculateShipping(String province, Double lat, Double lng, BigDecimal subtotal, boolean manualFallback) {
        calculateShipping(null, province, lat, lng, subtotal, manualFallback);
    }

    public void calculateShipping(String provinceCode, String province, Double lat, Double lng,
                                  BigDecimal subtotal, boolean manualFallback) {
        quoteState.setValue(UiState.loading());
        shippingRepository.calculateQuote(provinceCode, province, lat, lng, subtotal, manualFallback,
                new RepoCallback<>() {
                    @Override
                    public void onSuccess(ShippingQuoteDto data) {
                        quoteState.postValue(UiState.success(data));
                    }

                    @Override
                    public void onError(String errorCode, String message, boolean offline) {
                        quoteState.postValue(UiState.error(errorCode, message, offline));
                    }
                });
    }

    public void placeOrder(
            String recipientName,
            String recipientPhone,
            String recipientEmail,
            String provinceCode,
            String province,
            String district,
            String wardCode,
            String ward,
            String streetAddress,
            String deliveryNote,
            Double latitude,
            Double longitude,
            boolean manualFallback,
            boolean saveToAddressBook,
            String paymentMethod,
            BigDecimal expectedTotalAmount,
            List<CartItemDto> items
    ) {
        ValidateCheckoutUseCase.ValidationResult validation = validateUseCase.validate(
                recipientName, recipientPhone, recipientEmail, province, district, ward,
                streetAddress, latitude, longitude, manualFallback, paymentMethod, items
        );
        if (!validation.valid) {
            orderState.setValue(UiState.error("VALIDATION_ERROR", validation.message, false));
            return;
        }

        orderState.setValue(UiState.loading());
        List<Map<String, Object>> orderItems = new ArrayList<>();
        for (CartItemDto ci : items) {
            Map<String, Object> itemMap = new HashMap<>();
            itemMap.put("productId", ci.productId);
            itemMap.put("quantity", ci.quantity);
            itemMap.put("lensOption", ci.lensOption != null ? ci.lensOption : "Standard");
            itemMap.put("expectedUnitPrice", ci.unitPrice);
            orderItems.add(itemMap);
        }

        Map<String, Object> addr = new HashMap<>();
        addr.put("recipientName", recipientName.trim());
        addr.put("recipientPhone", recipientPhone.trim());
        addr.put("recipientEmail", recipientEmail.trim());
        addr.put("country", "Vietnam");
        if (provinceCode != null && !provinceCode.isBlank()) addr.put("provinceCode", provinceCode.trim());
        addr.put("province", province.trim());
        addr.put("district", district != null ? district.trim() : "");
        if (wardCode != null && !wardCode.isBlank()) addr.put("wardCode", wardCode.trim());
        addr.put("ward", ward.trim());
        addr.put("streetAddress", streetAddress.trim());
        addr.put("deliveryNote", deliveryNote != null ? deliveryNote.trim() : "");
        if (!manualFallback && latitude != null && longitude != null) {
            addr.put("latitude", latitude);
            addr.put("longitude", longitude);
        }
        addr.put("manualFallback", manualFallback);

        if (saveToAddressBook) {
            Map<String, Object> saveBody = new HashMap<>(addr);
            saveBody.put("isDefault", false);
            authRepository.addAddress(saveBody, new RepoCallback<>() {
                @Override public void onSuccess(Map<String, Object> data) {}
                @Override public void onError(String errorCode, String message, boolean offline) {}
            });
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("items", orderItems);
        payload.put("shippingAddress", addr);
        payload.put("paymentMethod", paymentMethod);
        payload.put("idempotencyKey", idempotencyKey);
        payload.put("clearCartAfterOrder", true);
        if (expectedTotalAmount != null) {
            payload.put("expectedTotalAmount", expectedTotalAmount);
        }

        orderRepository.createOrder(idempotencyKey, payload, new RepoCallback<>() {
            @Override
            public void onSuccess(OrderDto data) {
                orderState.postValue(UiState.success(data));
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                orderState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }
}
