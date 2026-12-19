package com.eyestore.product;

import jakarta.persistence.*;

@Entity
@Table(name = "product_features")
public class ProductFeature {
    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "product_id", nullable = false, length = 64)
    private String productId;

    @Column(name = "feature_name", nullable = false, length = 120)
    private String featureName;

    public ProductFeature() {}
    public ProductFeature(String id, String productId, String featureName) {
        this.id = id;
        this.productId = productId;
        this.featureName = featureName;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }
    public String getFeatureName() { return featureName; }
    public void setFeatureName(String featureName) { this.featureName = featureName; }
}
