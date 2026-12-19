package com.eyestore.consultation;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "consultation_sessions")
public class ConsultationSession {
    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "user_id", length = 64)
    private String userId;

    @Column(name = "query_text", nullable = false)
    private String queryText;

    @Column(name = "extracted_json", nullable = false)
    private String extractedJson;

    @Column(name = "recommended_product_ids", nullable = false)
    private String recommendedProductIds;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getQueryText() { return queryText; }
    public void setQueryText(String queryText) { this.queryText = queryText; }
    public String getExtractedJson() { return extractedJson; }
    public void setExtractedJson(String extractedJson) { this.extractedJson = extractedJson; }
    public String getRecommendedProductIds() { return recommendedProductIds; }
    public void setRecommendedProductIds(String recommendedProductIds) { this.recommendedProductIds = recommendedProductIds; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
