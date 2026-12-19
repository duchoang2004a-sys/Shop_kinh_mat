package com.eyestore.product;

import com.eyestore.audit.AppSetting;
import com.eyestore.audit.AppSettingRepository;
import com.eyestore.consultation.KeywordDictionary;
import com.eyestore.product.dto.ProductDtos.ClassifyProductRequest;
import com.eyestore.product.dto.ProductDtos.ProductClassificationSuggestion;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class ProductClassificationService {
    private static final BigDecimal DEFAULT_PREMIUM_THRESHOLD = BigDecimal.valueOf(1_500_000);

    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final AppSettingRepository settingRepository;
    private final KeywordDictionary keywordDictionary;

    public ProductClassificationService(
            CategoryRepository categoryRepository,
            BrandRepository brandRepository,
            AppSettingRepository settingRepository,
            KeywordDictionary keywordDictionary
    ) {
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
        this.settingRepository = settingRepository;
        this.keywordDictionary = keywordDictionary;
    }

    public ProductClassificationSuggestion classify(ClassifyProductRequest req) {
        String nameNorm = keywordDictionary.normalizeVietnamese(req.name());
        String descNorm = keywordDictionary.normalizeVietnamese(req.description());
        String matNorm = keywordDictionary.normalizeVietnamese(req.material());
        String styleNorm = keywordDictionary.normalizeVietnamese(req.frameStyle());
        String colorNorm = keywordDictionary.normalizeVietnamese(req.color());
        String lensNorm = keywordDictionary.normalizeVietnamese(req.lensType());
        String featNorm = req.features() != null
                ? keywordDictionary.normalizeVietnamese(String.join(" ", req.features()))
                : "";
        String combined = (nameNorm + " " + descNorm + " " + matNorm + " " + styleNorm + " "
                + colorNorm + " " + lensNorm + " " + featNorm).trim();

        List<String> reasons = new ArrayList<>();
        List<Category> categories = categoryRepository.findAll();
        List<Brand> brands = brandRepository.findAll();

        // 1. Category rule matching against real DB categories
        Category bestCat = null;
        int bestCatScore = 0;
        boolean catAmbiguous = false;
        String catReason = "Không đủ từ khóa đặc trưng để xác định danh mục. Vui lòng chọn thủ công.";

        for (Category c : categories) {
            int score = scoreCategory(c, nameNorm, combined);
            if (score > bestCatScore) {
                bestCatScore = score;
                bestCat = c;
                catAmbiguous = false;
            } else if (score > 0 && score == bestCatScore) {
                catAmbiguous = true;
            }
        }

        int categoryConfidence = 0;
        String suggestedCatId = null;
        String suggestedCatName = null;
        if (bestCat != null && bestCatScore >= 20 && !catAmbiguous) {
            suggestedCatId = bestCat.getId();
            suggestedCatName = bestCat.getName();
            categoryConfidence = Math.min(95, 50 + bestCatScore);
            catReason = "Khớp từ khóa danh mục '" + bestCat.getName() + "' (điểm khớp " + bestCatScore + ").";
            reasons.add(catReason);
        } else {
            if (catAmbiguous) {
                catReason = "Từ khóa khớp nhiều danh mục cùng lúc, cần Seller xác nhận danh mục phù hợp.";
            }
            reasons.add(catReason);
        }

        // 2. Brand rule matching against real DB brands
        Brand bestBrand = null;
        int bestBrandScore = 0;
        for (Brand b : brands) {
            String bNorm = keywordDictionary.normalizeVietnamese(b.getName());
            int score = 0;
            if (!bNorm.isBlank() && combined.contains(bNorm)) {
                score += 90;
            } else {
                for (String token : bNorm.split("\\s+")) {
                    if (token.length() >= 4 && combined.contains(token)) {
                        score += 60;
                    }
                }
            }
            if (score > bestBrandScore) {
                bestBrandScore = score;
                bestBrand = b;
            }
        }

        String suggestedBrandId = null;
        String suggestedBrandName = null;
        int brandConfidence = 0;
        String brandReason = "Chưa tìm thấy tên thương hiệu trong nội dung nhập; giữ lựa chọn hiện tại hoặc chọn thủ công.";
        if (bestBrand != null && bestBrandScore >= 60) {
            suggestedBrandId = bestBrand.getId();
            suggestedBrandName = bestBrand.getName();
            brandConfidence = Math.min(95, bestBrandScore);
            brandReason = "Nhận diện thương hiệu '" + bestBrand.getName() + "' từ tên/mô tả.";
            reasons.add(brandReason);
        } else {
            reasons.add(brandReason);
        }

        // 3. Optical attributes
        String suggestedMaterial = detectMaterial(combined);
        if (suggestedMaterial != null) reasons.add("Chất liệu gợi ý: " + suggestedMaterial);

        String suggestedStyle = detectStyle(combined);
        if (suggestedStyle != null) reasons.add("Kiểu gọng gợi ý: " + suggestedStyle);

        String suggestedColor = detectColor(combined);
        if (suggestedColor != null) reasons.add("Màu sắc gợi ý: " + suggestedColor);

        String suggestedLens = detectLens(combined, suggestedCatId);
        if (suggestedLens != null) reasons.add("Loại tròng gợi ý: " + suggestedLens);

        // 4. Price & highlight label rules
        BigDecimal premiumThreshold = settingRepository.findById("premium_price_threshold")
                .map(AppSetting::getSettingValue)
                .map(v -> {
                    try {
                        return new BigDecimal(v.trim());
                    } catch (Exception e) {
                        return DEFAULT_PREMIUM_THRESHOLD;
                    }
                })
                .orElse(DEFAULT_PREMIUM_THRESHOLD);

        String priceSegment = "Phổ thông";
        String badge = null;
        Set<String> features = new LinkedHashSet<>();
        if (req.features() != null) {
            for (String f : req.features()) {
                if (f != null && !f.isBlank()) features.add(f.trim());
            }
        }

        if (req.salePrice() != null && req.salePrice().compareTo(premiumThreshold) >= 0) {
            priceSegment = "Cao cấp";
            badge = "Cao cấp";
            reasons.add("Giá bán >= " + premiumThreshold.toPlainString() + " VND -> phân khúc Cao cấp.");
        } else if (req.salePrice() != null && req.salePrice().compareTo(BigDecimal.ZERO) > 0) {
            priceSegment = "Tầm trung";
        }

        if (req.originalPrice() != null && req.salePrice() != null
                && req.originalPrice().compareTo(BigDecimal.ZERO) > 0
                && req.salePrice().compareTo(req.originalPrice()) < 0) {
            int pct = req.originalPrice().subtract(req.salePrice())
                    .multiply(BigDecimal.valueOf(100))
                    .divide(req.originalPrice(), 0, RoundingMode.HALF_UP)
                    .intValue();
            features.add("Đang giảm giá");
            if (pct >= 20) {
                badge = "Hot";
            } else if (badge == null) {
                badge = "Đang giảm giá";
            }
            reasons.add("Giá bán thấp hơn giá gốc (" + pct + "%) -> gắn nhãn '" + badge + "'.");
        }

        if (containsAny(combined, "anh sang xanh", "blue light", "bluelight", "may tinh")) {
            features.add("Chống ánh sáng xanh");
        }
        if (containsAny(combined, "sieu nhe", "titanium", "12g", "11g", "14g", "nhe")) {
            features.add("Siêu nhẹ");
        }
        if (containsAny(combined, "uv400", "chong nang", "tia uv", "kinh ram")) {
            features.add("UV400");
        }
        if (containsAny(combined, "polarized", "phan cuc", "chong choi", "lai xe")) {
            features.add("Polarized chống chói");
        }
        if (containsAny(combined, "kinh can", "cat trong", "trong can", "quang hoc", "vien")) {
            features.add("Hỗ trợ cắt tròng cận");
        }
        if (containsAny(combined, "chong tray", "ben", "acetate")) {
            features.add("Chống trầy");
        }

        int overallConfidence = suggestedCatId != null
                ? Math.min(95, (categoryConfidence + (suggestedMaterial != null ? 15 : 0) + (suggestedStyle != null ? 10 : 0)) / 2 + 20)
                : Math.min(45, (suggestedMaterial != null ? 20 : 0) + (suggestedStyle != null ? 15 : 0));
        boolean needsManualReview = suggestedCatId == null || suggestedBrandId == null || overallConfidence < 65;

        return new ProductClassificationSuggestion(
                suggestedCatId,
                suggestedCatName,
                categoryConfidence,
                catReason,
                suggestedBrandId,
                suggestedBrandName,
                brandConfidence,
                brandReason,
                suggestedMaterial,
                suggestedStyle,
                suggestedColor,
                suggestedLens,
                badge,
                priceSegment,
                new ArrayList<>(features),
                overallConfidence,
                needsManualReview,
                reasons
        );
    }

    private int scoreCategory(Category cat, String nameNorm, String combined) {
        String id = cat.getId();
        String slugNorm = keywordDictionary.normalizeVietnamese(cat.getSlug()).replace("-", " ");
        String catNameNorm = keywordDictionary.normalizeVietnamese(cat.getName());
        int score = 0;

        if (!catNameNorm.isBlank() && nameNorm.contains(catNameNorm)) score += 45;
        else if (!catNameNorm.isBlank() && combined.contains(catNameNorm)) score += 30;
        if (!slugNorm.isBlank() && combined.contains(slugNorm)) score += 25;

        if ("cat_bluelight".equals(id) || slugNorm.contains("anh sang xanh")) {
            if (containsAny(combined, "anh sang xanh", "blue light", "bluelight", "loc anh sang", "may tinh", "man hinh")) {
                score += 40;
            }
        } else if ("cat_sunglasses".equals(id) || slugNorm.contains("kinh ram")) {
            if (containsAny(combined, "kinh ram", "kinh mat", "polarized", "phan cuc", "uv400", "chong nang", "di nang", "aviator")) {
                score += 40;
            }
        } else if ("cat_prescription".equals(id) || slugNorm.contains("kinh can")) {
            if (containsAny(combined, "kinh can", "cat trong can", "lap trong can", "trong can", "quang hoc", "vien thi", "loan thi")) {
                score += 40;
            }
        } else if ("cat_fashion".equals(id) || slugNorm.contains("thoi trang")) {
            if (containsAny(combined, "thoi trang", "fashion", "cat-eye", "cat eye", "mat meo", "phong cach", "champagne")) {
                score += 35;
            }
        }
        return score;
    }

    private String detectMaterial(String text) {
        if (containsAny(text, "titanium", "titan", "beta-titanium")) return "Titanium";
        if (containsAny(text, "acetate", "nhua", "tr90", "ultem")) return "Nhựa Acetate";
        if (containsAny(text, "kim loai", "metal", "hop kim", "thep khong gi")) return "Kim loại";
        return null;
    }

    private String detectStyle(String text) {
        if (containsAny(text, "aviator", "phi cong")) return "Aviator";
        if (containsAny(text, "vuong", "square", "chu nhat", "rectangle")) return "Vuông";
        if (containsAny(text, "oval", "cat-eye", "cat eye", "mat meo")) return "Oval";
        if (containsAny(text, "tron", "round")) return "Tròn";
        return null;
    }

    private String detectColor(String text) {
        if (containsAny(text, "obsidian", "den", "black")) return "Đen";
        if (containsAny(text, "nau", "brown", "tortoise", "doi moi")) return "Nâu";
        if (containsAny(text, "vang", "gold", "champagne")) return "Vàng";
        if (containsAny(text, "bac", "silver", "xam", "gray")) return "Bạc";
        if (containsAny(text, "trong suot", "clear")) return "Trong suốt";
        return null;
    }

    private String detectLens(String text, String suggestedCatId) {
        if (containsAny(text, "polarized", "phan cuc", "uv400") || "cat_sunglasses".equals(suggestedCatId)) {
            return "Tròng phân cực chống UV400";
        }
        if (containsAny(text, "anh sang xanh", "blue light", "bluelight") || "cat_bluelight".equals(suggestedCatId)) {
            return "Tròng lọc ánh sáng xanh";
        }
        if (containsAny(text, "can", "quang hoc") || "cat_prescription".equals(suggestedCatId)) {
            return "Hỗ trợ lắp tròng cận theo đơn";
        }
        return null;
    }

    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) return true;
        }
        return false;
    }
}
