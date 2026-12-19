package com.eyestore.ui.cart;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.eyestore.data.model.CartItemDto;
import com.eyestore.data.repository.CartRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.ui.common.UiState;

public class CartViewModel extends AndroidViewModel {
    private final CartRepository repository = new CartRepository();
    private final MutableLiveData<UiState<CartItemDto.CartPayload>> cartState = new MutableLiveData<>();

    public CartViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<UiState<CartItemDto.CartPayload>> getCartState() { return cartState; }

    public void loadCart() {
        cartState.setValue(UiState.loading());
        repository.getCart(callback());
    }

    public void updateQuantity(String itemId, int quantity) {
        repository.updateItemQuantity(itemId, quantity, callback());
    }

    public void removeItem(String itemId) {
        repository.removeItem(itemId, callback());
    }

    private RepoCallback<CartItemDto.CartPayload> callback() {
        return new RepoCallback<>() {
            @Override
            public void onSuccess(CartItemDto.CartPayload data) {
                if (data == null || data.items == null || data.items.isEmpty()) {
                    cartState.postValue(UiState.empty("Giỏ hàng đang trống."));
                } else {
                    cartState.postValue(UiState.success(data));
                }
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                cartState.postValue(UiState.error(errorCode, message, offline));
            }
        };
    }
}
