package com.eyestore.ui.product;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.repository.ProductRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.ui.common.UiState;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class ProductViewModel extends AndroidViewModel {
    private static final int PAGE_SIZE = 12;

    private final ProductRepository repository;
    private final MutableLiveData<UiState<List<ProductDto>>> catalogState = new MutableLiveData<>();
    private final MutableLiveData<UiState<ProductDto>> detailState = new MutableLiveData<>();
    private final MutableLiveData<List<String>> suggestions = new MutableLiveData<>(List.of());
    private final MutableLiveData<Boolean> hasMorePages = new MutableLiveData<>(false);

    public String currentQuery;
    public String currentCategoryId;
    public String currentCategoryName;
    public String currentBrandId;
    public String currentBrandName;
    public String currentMaterial;
    public String currentFrameStyle;
    public String currentColor;
    public BigDecimal currentMinPrice;
    public BigDecimal currentMaxPrice;
    public Boolean currentInStockOnly;
    public Boolean currentOnSaleOnly;
    public String currentSort = "featured";

    private int currentPage = 1;
    private final List<ProductDto> loadedItems = new ArrayList<>();

    public ProductViewModel(@NonNull Application application) {
        super(application);
        this.repository = new ProductRepository(application);
    }

    public LiveData<UiState<List<ProductDto>>> getCatalogState() { return catalogState; }
    public LiveData<UiState<ProductDto>> getDetailState() { return detailState; }
    public LiveData<List<String>> getSuggestions() { return suggestions; }
    public LiveData<Boolean> getHasMorePages() { return hasMorePages; }

    public void resetFilters() {
        currentQuery = null;
        currentCategoryId = null;
        currentCategoryName = null;
        currentBrandId = null;
        currentBrandName = null;
        currentMaterial = null;
        currentFrameStyle = null;
        currentColor = null;
        currentMinPrice = null;
        currentMaxPrice = null;
        currentInStockOnly = null;
        currentOnSaleOnly = null;
        currentSort = "featured";
    }

    public void loadCatalog() {
        currentPage = 1;
        loadedItems.clear();
        catalogState.setValue(UiState.loading());
        fetchPage(1);
    }

    public void loadNextPage() {
        fetchPage(currentPage + 1);
    }

    private void fetchPage(int targetPage) {
        repository.getProducts(
                currentQuery, currentCategoryId, currentBrandId,
                currentMaterial, currentFrameStyle, currentColor,
                currentMinPrice, currentMaxPrice,
                currentInStockOnly, currentOnSaleOnly, null,
                currentSort, false, targetPage, PAGE_SIZE,
                new RepoCallback<>() {
                    @Override
                    public void onSuccess(ProductDto.PagedProducts data) {
                        List<ProductDto> pageItems = data != null && data.items != null ? data.items : List.of();
                        if (targetPage == 1) {
                            loadedItems.clear();
                        }
                        loadedItems.addAll(pageItems);
                        currentPage = targetPage;
                        int total = data != null ? data.total : loadedItems.size();
                        hasMorePages.postValue(loadedItems.size() < total);

                        if (loadedItems.isEmpty()) {
                            catalogState.postValue(UiState.empty("Không tìm thấy mẫu kính phù hợp."));
                        } else {
                            catalogState.postValue(UiState.success(new ArrayList<>(loadedItems)));
                        }
                    }

                    @Override
                    public void onError(String errorCode, String message, boolean offline) {
                        hasMorePages.postValue(false);
                        catalogState.postValue(UiState.error(errorCode, message, offline));
                    }
                }
        );
    }

    public void fetchSuggestions(String query) {
        repository.getSuggestions(query, new RepoCallback<>() {
            @Override
            public void onSuccess(List<String> data) {
                suggestions.postValue(data != null ? data : List.of());
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                suggestions.postValue(List.of());
            }
        });
    }

    public void loadDetail(String productId) {
        detailState.setValue(UiState.loading());
        repository.getProductDetail(productId, new RepoCallback<>() {
            @Override
            public void onSuccess(ProductDto data) {
                detailState.postValue(UiState.success(data));
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                detailState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }
}
