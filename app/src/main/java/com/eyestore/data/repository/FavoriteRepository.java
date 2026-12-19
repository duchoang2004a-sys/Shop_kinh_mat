package com.eyestore.data.repository;

import android.content.Context;
import com.eyestore.core.network.ApiClient;
import com.eyestore.core.network.SessionManager;
import com.eyestore.data.local.EyeStoreDatabase;
import com.eyestore.data.local.FavoriteDao;
import com.eyestore.data.local.FavoriteEntity;
import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.remote.FavoriteApi;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FavoriteRepository {
    private static final String GUEST_OWNER = "guest_local";
    private final FavoriteApi favoriteApi = ApiClient.create(FavoriteApi.class);
    private final FavoriteDao favoriteDao;
    private final SessionManager sessionManager;
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    public FavoriteRepository(Context context) {
        this.favoriteDao = EyeStoreDatabase.getInstance(context).favoriteDao();
        this.sessionManager = SessionManager.getInstance(context);
    }

    private String currentOwnerId() {
        String uid = sessionManager.getUserId();
        return (uid != null && !uid.isBlank()) ? uid : GUEST_OWNER;
    }

    public void getFavorites(RepoCallback<List<ProductDto>> callback) {
        String owner = currentOwnerId();
        if (!sessionManager.isLoggedIn()) {
            io.execute(() -> callback.onSuccess(mapEntities(favoriteDao.getActiveFavoritesForUser(owner))));
            return;
        }
        syncPendingThenFetch(owner, callback);
    }

    public void getFavoriteIds(RepoCallback<Set<String>> callback) {
        io.execute(() -> {
            String owner = currentOwnerId();
            Set<String> ids = new HashSet<>();
            for (FavoriteEntity e : favoriteDao.getActiveFavoritesForUser(owner)) {
                ids.add(e.productId);
            }
            callback.onSuccess(ids);
        });
    }

    public void toggleFavorite(ProductDto product, boolean currentlyFavorite, RepoCallback<Boolean> callback) {
        if (product == null || product.id == null || product.id.isBlank()) {
            callback.onError("VALIDATION_ERROR", "Sản phẩm không hợp lệ.", false);
            return;
        }
        String owner = currentOwnerId();
        boolean nextState = !currentlyFavorite;

        io.execute(() -> {
            FavoriteEntity entity = toEntity(owner, product,
                    sessionManager.isLoggedIn() ? (nextState ? "PENDING_ADD" : "PENDING_REMOVE") : "SYNCED");
            if (!sessionManager.isLoggedIn()) {
                if (nextState) favoriteDao.upsert(entity);
                else favoriteDao.deleteByUserAndProduct(owner, product.id);
                callback.onSuccess(nextState);
                return;
            }
            favoriteDao.upsert(entity);
            if (nextState) {
                favoriteApi.addFavorite(product.id).enqueue(new Callback<>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            io.execute(() -> {
                                entity.syncState = "SYNCED";
                                favoriteDao.upsert(entity);
                            });
                            callback.onSuccess(Boolean.TRUE);
                        } else {
                            ApiErrorParser.dispatchError(response, callback);
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        callback.onSuccess(Boolean.TRUE);
                    }
                });
            } else {
                favoriteApi.removeFavorite(product.id).enqueue(new Callback<>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            io.execute(() -> favoriteDao.deleteByUserAndProduct(owner, product.id));
                            callback.onSuccess(Boolean.FALSE);
                        } else {
                            ApiErrorParser.dispatchError(response, callback);
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        callback.onSuccess(Boolean.FALSE);
                    }
                });
            }
        });
    }

    private void syncPendingThenFetch(String owner, RepoCallback<List<ProductDto>> callback) {
        io.execute(() -> {
            List<FavoriteEntity> pending = favoriteDao.getPendingSyncForUser(owner);
            for (FavoriteEntity item : pending) {
                try {
                    if ("PENDING_ADD".equals(item.syncState)) {
                        Response<ApiResponse<Map<String, Object>>> res = favoriteApi.addFavorite(item.productId).execute();
                        if (res.isSuccessful()) {
                            item.syncState = "SYNCED";
                            favoriteDao.upsert(item);
                        }
                    } else if ("PENDING_REMOVE".equals(item.syncState)) {
                        Response<ApiResponse<Map<String, Object>>> res = favoriteApi.removeFavorite(item.productId).execute();
                        if (res.isSuccessful()) {
                            favoriteDao.deleteByUserAndProduct(owner, item.productId);
                        }
                    }
                } catch (Exception ignored) {
                    // Keep pending for next online reconnect
                }
            }

            favoriteApi.getFavorites().enqueue(new Callback<>() {
                @Override
                public void onResponse(Call<ApiResponse<List<ProductDto>>> call,
                                       Response<ApiResponse<List<ProductDto>>> response) {
                    if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                        List<ProductDto> remote = response.body().getData();
                        if (remote == null) remote = Collections.emptyList();
                        final List<ProductDto> finalRemote = remote;
                        io.execute(() -> {
                            favoriteDao.clearSyncedForUser(owner);
                            List<FavoriteEntity> entities = new ArrayList<>();
                            for (ProductDto p : finalRemote) {
                                entities.add(toEntity(owner, p, "SYNCED"));
                            }
                            favoriteDao.upsertAll(entities);
                        });
                        callback.onSuccess(finalRemote);
                    } else {
                        ApiErrorParser.dispatchError(response, callback);
                    }
                }

                @Override
                public void onFailure(Call<ApiResponse<List<ProductDto>>> call, Throwable t) {
                    io.execute(() -> {
                        List<FavoriteEntity> cached = favoriteDao.getActiveFavoritesForUser(owner);
                        if (!cached.isEmpty()) {
                            callback.onSuccess(mapEntities(cached));
                        } else {
                            callback.onError("OFFLINE", "Không thể tải danh sách yêu thích.",
                                    ApiErrorParser.isOfflineThrowable(t));
                        }
                    });
                }
            });
        });
    }

    private FavoriteEntity toEntity(String owner, ProductDto p, String syncState) {
        FavoriteEntity e = new FavoriteEntity();
        e.productId = p.id;
        e.userId = owner;
        e.sku = p.sku;
        e.name = p.name;
        e.brandName = p.brandName;
        e.categoryName = p.categoryName;
        e.salePrice = p.salePrice != null ? p.salePrice.toPlainString() : "0";
        e.originalPrice = p.originalPrice != null ? p.originalPrice.toPlainString() : "0";
        e.discountPercent = p.discountPercent;
        e.material = p.material;
        e.frameStyle = p.frameStyle;
        e.color = p.color;
        e.frameSize = p.frameSize;
        e.weightGrams = p.weightGrams;
        e.lensType = p.lensType;
        e.availableQuantity = p.availableQuantity;
        e.status = p.status != null ? p.status : "ACTIVE";
        e.primaryImageUrl = (p.images != null && !p.images.isEmpty()) ? p.images.get(0) : "";
        e.syncState = syncState;
        e.updatedAtEpochMs = System.currentTimeMillis();
        return e;
    }

    private List<ProductDto> mapEntities(List<FavoriteEntity> list) {
        List<ProductDto> out = new ArrayList<>();
        for (FavoriteEntity e : list) {
            ProductDto p = new ProductDto();
            p.id = e.productId;
            p.sku = e.sku;
            p.name = e.name;
            p.brandName = e.brandName;
            p.categoryName = e.categoryName;
            p.salePrice = new BigDecimal(e.salePrice != null ? e.salePrice : "0");
            p.originalPrice = new BigDecimal(e.originalPrice != null ? e.originalPrice : "0");
            p.discountPercent = e.discountPercent;
            p.material = e.material;
            p.frameStyle = e.frameStyle;
            p.color = e.color;
            p.frameSize = e.frameSize;
            p.weightGrams = e.weightGrams;
            p.lensType = e.lensType;
            p.availableQuantity = e.availableQuantity;
            p.status = e.status;
            p.images = (e.primaryImageUrl != null && !e.primaryImageUrl.isBlank())
                    ? Collections.singletonList(e.primaryImageUrl)
                    : Collections.emptyList();
            out.add(p);
        }
        return out;
    }
}
