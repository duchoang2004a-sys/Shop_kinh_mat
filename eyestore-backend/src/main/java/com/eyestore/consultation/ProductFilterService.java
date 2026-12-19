package com.eyestore.consultation;

import com.eyestore.product.ProductService;
import com.eyestore.product.dto.ProductDtos.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class ProductFilterService {
    private final ProductService productService;

    public ProductFilterService(ProductService productService) {
        this.productService = productService;
    }

    public List<ProductView> fetchCandidateProducts(BigDecimal minBudget, BigDecimal maxBudget,
                                                    String materialPreference, String colorPreference,
                                                    boolean onSaleOnly) {
        PagedProducts page = productService.filterProducts(new ProductFilterRequest(
                null, null, null, materialPreference, null, colorPreference,
                minBudget, maxBudget, true, onSaleOnly ? true : null, null,
                "most_viewed", false, 1, 50
        ));
        return page.items();
    }
}
