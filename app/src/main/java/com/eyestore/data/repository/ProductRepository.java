package com.eyestore.data.repository;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import com.eyestore.core.logging.Logger;
import com.eyestore.core.network.ApiClient;
import com.eyestore.data.local.CachedProductDao;
import com.eyestore.data.local.CachedProductEntity;
import com.eyestore.data.local.EyeStoreDatabase;
import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.CatalogMetadataDto;
import com.eyestore.data.model.ProductClassificationDto;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.model.UploadedImageDto;
import com.eyestore.data.remote.ProductApi;
import com.eyestore.domain.rules.ProductSearchRules;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ProductRepository {
    private final ProductApi productApi;
    private final CachedProductDao cachedProductDao;
    private final ExecutorService diskExecutor = Executors.newSingleThreadExecutor();

    public ProductRepository(Context context) {
        this.productApi = ApiClient.create(ProductApi.class);
        this.cachedProductDao = EyeStoreDatabase.getInstance(context).cachedProductDao();
    }

    public void getProducts(
            String query,
            String categoryId,
            String brandId,
            String material,
            String frameStyle,
            String color,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean inStockOnly,
            Boolean onSaleOnly,
            Boolean deepDiscountToday,
            String sort,
            boolean includeInactive,
            RepoCallback<ProductDto.PagedProducts> callback
    ) {
        getProducts(query, categoryId, brandId, material, frameStyle, color,
                minPrice, maxPrice, inStockOnly, onSaleOnly, deepDiscountToday,
                sort, includeInactive, 1, 20, callback);
    }

    public void getProducts(
            String query,
            String categoryId,
            String brandId,
            String material,
            String frameStyle,
            String color,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean inStockOnly,
            Boolean onSaleOnly,
            Boolean deepDiscountToday,
            String sort,
            boolean includeInactive,
            int page,
            int pageSize,
            RepoCallback<ProductDto.PagedProducts> callback
    ) {
        productApi.getProducts(
                query, categoryId, brandId, material, frameStyle, color,
                minPrice, maxPrice, inStockOnly, onSaleOnly, deepDiscountToday,
                sort, includeInactive, page, pageSize
        ).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<ProductDto.PagedProducts>> call,
                                   Response<ApiResponse<ProductDto.PagedProducts>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    ProductDto.PagedProducts paged = response.body().getData();
                    if (paged != null && paged.items != null && (query == null || query.isBlank()) && page == 1) {
                        cacheProductsAsync(paged.items);
                    }
                    callback.onSuccess(paged);
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<ProductDto.PagedProducts>> call, Throwable t) {
                Logger.w("NETWORK", "Loading products from Room offline cache: " + t.getMessage());
                diskExecutor.execute(() -> {
                    List<CachedProductEntity> cached = cachedProductDao.getAllCached();
                    if (!cached.isEmpty()) {
                        List<ProductDto> filtered = ProductSearchRules.filterOffline(
                                mapFromCache(cached),
                                query,
                                null,
                                null,
                                material,
                                frameStyle,
                                color,
                                minPrice,
                                maxPrice,
                                Boolean.TRUE.equals(inStockOnly),
                                Boolean.TRUE.equals(onSaleOnly),
                                sort
                        );
                        ProductDto.PagedProducts offline = new ProductDto.PagedProducts();
                        offline.items = filtered;
                        offline.total = filtered.size();
                        offline.page = 1;
                        offline.pageSize = Math.max(1, filtered.size());
                        callback.onSuccess(offline);
                    } else {
                        callback.onError("OFFLINE", "Không có kết nối mạng và chưa có dữ liệu lưu tạm.", true);
                    }
                });
            }
        });
    }

    public void getSuggestions(String query, RepoCallback<List<String>> callback) {
        productApi.getSuggestions(query).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<List<String>>> call, Response<ApiResponse<List<String>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    callback.onSuccess(Collections.emptyList());
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<List<String>>> call, Throwable t) {
                callback.onSuccess(Collections.emptyList());
            }
        });
    }

    public void getProductDetail(String productId, RepoCallback<ProductDto> callback) {
        getProductDetail(productId, true, callback);
    }

    public void getProductDetail(String productId, boolean incrementView, RepoCallback<ProductDto> callback) {
        productApi.getProductDetail(productId, incrementView).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<ProductDto>> call, Response<ApiResponse<ProductDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<ProductDto>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Không thể tải chi tiết sản phẩm.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void getCatalogMetadata(RepoCallback<CatalogMetadataDto> callback) {
        productApi.getCatalogMetadata().enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<CatalogMetadataDto>> call,
                                   Response<ApiResponse<CatalogMetadataDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<CatalogMetadataDto>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Không thể tải danh mục.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void classifyProduct(Map<String, Object> body, RepoCallback<ProductClassificationDto> callback) {
        productApi.classifyProduct(body).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<ProductClassificationDto>> call,
                                   Response<ApiResponse<ProductClassificationDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<ProductClassificationDto>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Không thể phân loại tự động sản phẩm.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void uploadProductImage(Context context, Uri imageUri, RepoCallback<UploadedImageDto> callback) {
        if (context == null || imageUri == null) {
            callback.onError("VALIDATION_ERROR", "Không tìm thấy tệp ảnh được chọn.", false);
            return;
        }
        diskExecutor.execute(() -> {
            try {
                ContentResolver resolver = context.getContentResolver();
                String mimeType = resolver.getType(imageUri);
                String fileName = resolveFileName(resolver, imageUri);
                if (mimeType == null || !mimeType.startsWith("image/")) {
                    mimeType = inferMimeFromName(fileName);
                }
                if (mimeType == null) {
                    callback.onError("VALIDATION_ERROR", "Chỉ hỗ trợ tệp ảnh JPG, PNG hoặc WEBP.", false);
                    return;
                }
                byte[] bytes;
                try (InputStream in = resolver.openInputStream(imageUri)) {
                    if (in == null) {
                        callback.onError("READ_ERROR", "Không thể đọc dữ liệu ảnh từ thiết bị.", false);
                        return;
                    }
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int total = 0;
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        total += n;
                        if (total > 5 * 1024 * 1024) {
                            callback.onError("VALIDATION_ERROR", "Dung lượng ảnh vượt quá giới hạn tối đa 5MB.", false);
                            return;
                        }
                        out.write(buf, 0, n);
                    }
                    bytes = out.toByteArray();
                }
                if (bytes.length == 0) {
                    callback.onError("VALIDATION_ERROR", "Tệp ảnh rỗng, vui lòng chọn ảnh khác.", false);
                    return;
                }

                RequestBody body = RequestBody.create(bytes, MediaType.parse(mimeType));
                MultipartBody.Part part = MultipartBody.Part.createFormData("file", fileName, body);
                productApi.uploadProductImage(part).enqueue(new Callback<>() {
                    @Override
                    public void onResponse(Call<ApiResponse<UploadedImageDto>> call,
                                           Response<ApiResponse<UploadedImageDto>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            callback.onSuccess(response.body().getData());
                        } else {
                            ApiErrorParser.dispatchError(response, callback);
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<UploadedImageDto>> call, Throwable t) {
                        callback.onError("NETWORK_ERROR", "Không thể tải ảnh lên máy chủ.",
                                ApiErrorParser.isOfflineThrowable(t));
                    }
                });
            } catch (Exception ex) {
                callback.onError("READ_ERROR", "Lỗi đọc tệp ảnh: " + ex.getMessage(), false);
            }
        });
    }

    private static String resolveFileName(ContentResolver resolver, Uri uri) {
        String name = null;
        try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) name = cursor.getString(idx);
            }
        } catch (Exception ignored) {}
        if (name == null || name.isBlank()) {
            String last = uri.getLastPathSegment();
            name = (last != null && !last.isBlank()) ? last : "product_image.jpg";
        }
        return name;
    }

    private static String inferMimeFromName(String name) {
        String lower = name != null ? name.toLowerCase(java.util.Locale.US) : "";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        return "image/jpeg";
    }

    public void createProduct(Map<String, Object> body, RepoCallback<ProductDto> callback) {
        productApi.createProduct(body).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<ProductDto>> call, Response<ApiResponse<ProductDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<ProductDto>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi tạo sản phẩm.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void updateProduct(String id, Map<String, Object> body, RepoCallback<ProductDto> callback) {
        productApi.updateProduct(id, body).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<ProductDto>> call, Response<ApiResponse<ProductDto>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<ProductDto>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi cập nhật sản phẩm.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void deleteProduct(String id, RepoCallback<Boolean> callback) {
        productApi.deleteProduct(id).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<Map<String, Boolean>>> call,
                                   Response<ApiResponse<Map<String, Boolean>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(Boolean.TRUE);
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<Map<String, Boolean>>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi xóa sản phẩm.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void createCategory(String slug, String name, RepoCallback<CatalogMetadataDto.CategoryItem> callback) {
        productApi.createCategory(Map.of("slug", slug, "name", name)).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<CatalogMetadataDto.CategoryItem>> call,
                                   Response<ApiResponse<CatalogMetadataDto.CategoryItem>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<CatalogMetadataDto.CategoryItem>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi tạo danh mục.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void updateCategory(String id, String slug, String name,
                               RepoCallback<CatalogMetadataDto.CategoryItem> callback) {
        productApi.updateCategory(id, Map.of("slug", slug, "name", name)).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<CatalogMetadataDto.CategoryItem>> call,
                                   Response<ApiResponse<CatalogMetadataDto.CategoryItem>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<CatalogMetadataDto.CategoryItem>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi cập nhật danh mục.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void createBrand(String name, String originCountry, RepoCallback<CatalogMetadataDto.BrandItem> callback) {
        productApi.createBrand(Map.of(
                "name", name,
                "originCountry", originCountry != null ? originCountry : ""
        )).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<CatalogMetadataDto.BrandItem>> call,
                                   Response<ApiResponse<CatalogMetadataDto.BrandItem>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<CatalogMetadataDto.BrandItem>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi tạo thương hiệu.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    public void updateBrand(String id, String name, String originCountry,
                            RepoCallback<CatalogMetadataDto.BrandItem> callback) {
        productApi.updateBrand(id, Map.of(
                "name", name,
                "originCountry", originCountry != null ? originCountry : ""
        )).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<ApiResponse<CatalogMetadataDto.BrandItem>> call,
                                   Response<ApiResponse<CatalogMetadataDto.BrandItem>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getData());
                } else {
                    ApiErrorParser.dispatchError(response, callback);
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<CatalogMetadataDto.BrandItem>> call, Throwable t) {
                callback.onError("NETWORK_ERROR", "Lỗi cập nhật thương hiệu.", ApiErrorParser.isOfflineThrowable(t));
            }
        });
    }

    private void cacheProductsAsync(List<ProductDto> items) {
        diskExecutor.execute(() -> {
            List<CachedProductEntity> entities = new ArrayList<>();
            long now = System.currentTimeMillis();
            for (ProductDto dto : items) {
                CachedProductEntity e = new CachedProductEntity();
                e.id = dto.id;
                e.sku = dto.sku;
                e.name = dto.name;
                e.brandName = dto.brandName;
                e.categoryName = dto.categoryName;
                e.salePrice = dto.salePrice != null ? dto.salePrice.toPlainString() : "0";
                e.originalPrice = dto.originalPrice != null ? dto.originalPrice.toPlainString() : "0";
                e.material = dto.material;
                e.frameStyle = dto.frameStyle;
                e.color = dto.color;
                e.availableQuantity = dto.availableQuantity;
                e.primaryImageUrl = (dto.images != null && !dto.images.isEmpty()) ? dto.images.get(0) : "";
                e.cachedAtEpochMs = now;
                entities.add(e);
            }
            cachedProductDao.upsertAll(entities);
        });
    }

    private List<ProductDto> mapFromCache(List<CachedProductEntity> cached) {
        List<ProductDto> result = new ArrayList<>();
        for (CachedProductEntity e : cached) {
            ProductDto p = new ProductDto();
            p.id = e.id;
            p.sku = e.sku;
            p.name = e.name;
            p.brandName = e.brandName;
            p.categoryName = e.categoryName;
            p.salePrice = new BigDecimal(e.salePrice != null ? e.salePrice : "0");
            p.originalPrice = new BigDecimal(e.originalPrice != null ? e.originalPrice : "0");
            p.material = e.material;
            p.frameStyle = e.frameStyle;
            p.color = e.color;
            p.availableQuantity = e.availableQuantity;
            p.images = e.primaryImageUrl != null && !e.primaryImageUrl.isBlank()
                    ? Collections.singletonList(e.primaryImageUrl)
                    : Collections.emptyList();
            p.status = "ACTIVE";
            result.add(p);
        }
        return result;
    }
}
