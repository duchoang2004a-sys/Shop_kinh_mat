package com.eyestore.product;

import com.eyestore.audit.AuditService;
import com.eyestore.common.ApiResponse;
import com.eyestore.product.dto.ProductDtos.*;
import com.eyestore.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
public class ProductController {
    private final ProductService productService;
    private final ProductClassificationService classificationService;
    private final ProductImageStorageService imageStorageService;
    private final AuditService auditService;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;

    public ProductController(
            ProductService productService,
            ProductClassificationService classificationService,
            ProductImageStorageService imageStorageService,
            AuditService auditService,
            CategoryRepository categoryRepository,
            BrandRepository brandRepository
    ) {
        this.productService = productService;
        this.classificationService = classificationService;
        this.imageStorageService = imageStorageService;
        this.auditService = auditService;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
    }

    @GetMapping("/api/products")
    public ApiResponse<PagedProducts> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String brandId,
            @RequestParam(required = false) String material,
            @RequestParam(required = false) String frameStyle,
            @RequestParam(required = false) String color,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Boolean inStockOnly,
            @RequestParam(required = false) Boolean onSaleOnly,
            @RequestParam(required = false) Boolean deepDiscountToday,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return ApiResponse.ok(productService.filterProducts(new ProductFilterRequest(
                q, categoryId, brandId, material, frameStyle, color,
                minPrice, maxPrice, inStockOnly, onSaleOnly, deepDiscountToday,
                sort, includeInactive, page, pageSize, status
        )));
    }

    @GetMapping("/api/products/suggestions")
    public ApiResponse<List<String>> suggestions(@RequestParam(required = false) String q) {
        return ApiResponse.ok(productService.getSearchSuggestions(q));
    }

    @GetMapping("/api/products/{id}")
    public ApiResponse<ProductView> detail(
            @PathVariable String id,
            @RequestParam(defaultValue = "true") boolean view
    ) {
        return ApiResponse.ok(productService.getProductDetail(id, view));
    }

    @PostMapping(value = "/api/products/upload-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ApiResponse<ProductImageStorageService.StoredImage> uploadImage(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        ProductImageStorageService.StoredImage stored = imageStorageService.store(file);
        auditService.log(actor.getUserId(), String.join(",", actor.getRoles()),
                "UPLOAD_PRODUCT_IMAGE", "PRODUCT_IMAGE", stored.fileName(),
                null, stored.url(), "Tải lên ảnh sản phẩm");
        return ApiResponse.ok(stored);
    }

    @PostMapping("/api/products/classify")
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ApiResponse<ProductClassificationSuggestion> classify(@RequestBody ClassifyProductRequest request) {
        return ApiResponse.ok(classificationService.classify(request));
    }

    @PostMapping("/api/products")
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ProductView>> create(
            @Valid @RequestBody UpsertProductRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(productService.createProduct(
                        request, actor.getUserId(), String.join(",", actor.getRoles()))));
    }

    @PutMapping("/api/products/{id}")
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ApiResponse<ProductView> update(
            @PathVariable String id,
            @Valid @RequestBody UpsertProductRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok(productService.updateProduct(
                id, request, actor.getUserId(), String.join(",", actor.getRoles())));
    }

    @PatchMapping("/api/products/{id}/hide")
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ApiResponse<ProductView> hide(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok(productService.hideProduct(id, actor.getUserId(), String.join(",", actor.getRoles())));
    }

    @PatchMapping("/api/products/{id}/unhide")
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ApiResponse<ProductView> unhide(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok(productService.unhideProduct(id, actor.getUserId(), String.join(",", actor.getRoles())));
    }

    @PatchMapping("/api/products/{id}/restore")
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ApiResponse<ProductView> restore(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok(productService.restoreProduct(id, actor.getUserId(), String.join(",", actor.getRoles())));
    }

    @DeleteMapping("/api/products/{id}")
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ApiResponse<Map<String, Boolean>> delete(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        productService.softDelete(id, actor.getUserId(), String.join(",", actor.getRoles()));
        return ApiResponse.ok(Map.of("deleted", true));
    }

    @GetMapping("/api/categories")
    public ApiResponse<Map<String, Object>> categoriesAndBrands() {
        List<Category> cats = categoryRepository.findAll();
        List<Brand> brands = brandRepository.findAll();
        return ApiResponse.ok(Map.of("categories", cats, "brands", brands));
    }

    @PostMapping("/api/categories")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Category>> createCategory(
            @Valid @RequestBody UpsertCategoryRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(productService.createCategory(
                        request, actor.getUserId(), String.join(",", actor.getRoles()))));
    }

    @PutMapping("/api/categories/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<Category> updateCategory(
            @PathVariable String id,
            @Valid @RequestBody UpsertCategoryRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok(productService.updateCategory(
                id, request, actor.getUserId(), String.join(",", actor.getRoles())));
    }

    @PostMapping("/api/brands")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Brand>> createBrand(
            @Valid @RequestBody UpsertBrandRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(productService.createBrand(
                        request, actor.getUserId(), String.join(",", actor.getRoles()))));
    }

    @PutMapping("/api/brands/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<Brand> updateBrand(
            @PathVariable String id,
            @Valid @RequestBody UpsertBrandRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok(productService.updateBrand(
                id, request, actor.getUserId(), String.join(",", actor.getRoles())));
    }
}
