package com.eyestore.data.repository;

import android.content.Context;
import com.eyestore.data.local.CompareDao;
import com.eyestore.data.local.CompareEntity;
import com.eyestore.data.local.EyeStoreDatabase;
import com.eyestore.data.model.ProductDto;
import com.eyestore.domain.rules.CompareManager;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CompareRepository {
    private final CompareDao compareDao;
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    public CompareRepository(Context context) {
        this.compareDao = EyeStoreDatabase.getInstance(context).compareDao();
    }

    public void getItems(RepoCallback<List<ProductDto>> callback) {
        io.execute(() -> callback.onSuccess(mapEntities(compareDao.getAllCompareItems())));
    }

    public void getCompareIds(RepoCallback<Set<String>> callback) {
        io.execute(() -> {
            Set<String> ids = new HashSet<>();
            for (CompareEntity e : compareDao.getAllCompareItems()) {
                ids.add(e.productId);
            }
            callback.onSuccess(ids);
        });
    }

    public void addOrCheckCompare(ProductDto product, RepoCallback<CompareManager.AddResult> callback) {
        io.execute(() -> {
            List<ProductDto> current = mapEntities(compareDao.getAllCompareItems());
            CompareManager manager = new CompareManager();
            manager.setItems(current);
            CompareManager.AddResult res = manager.tryAdd(product);
            if (res.status == CompareManager.AddStatus.ADDED) {
                compareDao.upsert(toEntity(product));
            }
            callback.onSuccess(res);
        });
    }

    public void replaceItem(String oldProductId, ProductDto replacement, RepoCallback<List<ProductDto>> callback) {
        io.execute(() -> {
            compareDao.deleteByProductId(oldProductId);
            compareDao.upsert(toEntity(replacement));
            callback.onSuccess(mapEntities(compareDao.getAllCompareItems()));
        });
    }

    public void removeProduct(String productId, RepoCallback<List<ProductDto>> callback) {
        io.execute(() -> {
            compareDao.deleteByProductId(productId);
            callback.onSuccess(mapEntities(compareDao.getAllCompareItems()));
        });
    }

    public void clearAll(RepoCallback<List<ProductDto>> callback) {
        io.execute(() -> {
            compareDao.clearAll();
            callback.onSuccess(Collections.emptyList());
        });
    }

    private CompareEntity toEntity(ProductDto p) {
        CompareEntity e = new CompareEntity();
        e.productId = p.id;
        e.sku = p.sku;
        e.name = p.name;
        e.brandName = p.brandName;
        e.categoryName = p.categoryName;
        e.salePrice = p.salePrice != null ? p.salePrice.toPlainString() : "0";
        e.originalPrice = p.originalPrice != null ? p.originalPrice.toPlainString() : "0";
        e.material = p.material;
        e.frameStyle = p.frameStyle;
        e.color = p.color;
        e.frameSize = p.frameSize;
        e.weightGrams = p.weightGrams;
        e.lensType = p.lensType;
        e.availableQuantity = p.availableQuantity;
        e.status = p.status != null ? p.status : "ACTIVE";
        e.primaryImageUrl = (p.images != null && !p.images.isEmpty()) ? p.images.get(0) : "";
        e.addedAtEpochMs = System.currentTimeMillis();
        return e;
    }

    private List<ProductDto> mapEntities(List<CompareEntity> entities) {
        List<ProductDto> out = new ArrayList<>();
        for (CompareEntity e : entities) {
            ProductDto p = new ProductDto();
            p.id = e.productId;
            p.sku = e.sku;
            p.name = e.name;
            p.brandName = e.brandName;
            p.categoryName = e.categoryName;
            p.salePrice = new BigDecimal(e.salePrice != null ? e.salePrice : "0");
            p.originalPrice = new BigDecimal(e.originalPrice != null ? e.originalPrice : "0");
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
