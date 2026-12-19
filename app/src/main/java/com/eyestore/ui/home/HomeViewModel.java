package com.eyestore.ui.home;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.repository.AdminRepository;
import com.eyestore.data.repository.ProductRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.ui.common.UiState;

import java.util.List;

public class HomeViewModel extends AndroidViewModel {
    private final ProductRepository repository;
    private final AdminRepository adminRepository;
    private final MutableLiveData<UiState<List<ProductDto>>> productsState = new MutableLiveData<>();
    private final MutableLiveData<Long> unreadNotifCount = new MutableLiveData<>(0L);

    public HomeViewModel(@NonNull Application application) {
        super(application);
        this.repository = new ProductRepository(application);
        this.adminRepository = new AdminRepository();
    }

    public LiveData<UiState<List<ProductDto>>> getProductsState() { return productsState; }
    public LiveData<Long> getUnreadNotifCount() { return unreadNotifCount; }

    public void loadHomeSection(String sortMode, Boolean deepDiscountOnly) {
        productsState.setValue(UiState.loading());
        repository.getProducts(
                null, null, null, null, null, null,
                null, null, true, null, deepDiscountOnly,
                sortMode, false, 1, 12,
                new RepoCallback<>() {
                    @Override
                    public void onSuccess(ProductDto.PagedProducts data) {
                        List<ProductDto> items = data != null ? data.items : List.of();
                        if (items.isEmpty()) {
                            productsState.postValue(UiState.empty("Chưa có sản phẩm phù hợp."));
                        } else {
                            productsState.postValue(UiState.success(items));
                        }
                    }

                    @Override
                    public void onError(String errorCode, String message, boolean offline) {
                        productsState.postValue(UiState.error(errorCode, message, offline));
                    }
                }
        );
    }

    public void loadUnreadNotificationCount() {
        adminRepository.getUnreadNotificationCount(new RepoCallback<>() {
            @Override
            public void onSuccess(Long data) {
                unreadNotifCount.postValue(data != null ? data : 0L);
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                unreadNotifCount.postValue(0L);
            }
        });
    }
}
