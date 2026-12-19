package com.eyestore.data.model;

import java.util.List;

public class ProductClassificationDto {
    public String suggestedCategoryId;
    public String suggestedCategoryName;
    public int categoryConfidence;
    public String categoryReason;
    public String suggestedBrandId;
    public String suggestedBrandName;
    public int brandConfidence;
    public String brandReason;
    public String suggestedMaterial;
    public String suggestedFrameStyle;
    public String suggestedColor;
    public String suggestedLensType;
    public String suggestedHighlightBadge;
    public String suggestedPriceSegment;
    public List<String> suggestedFeatures;
    public int overallConfidence;
    public boolean needsManualReview;
    public List<String> reasons;
}
