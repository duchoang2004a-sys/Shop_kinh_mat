package com.eyestore.product;

import com.eyestore.audit.AuditService;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.inventory.Inventory;
import com.eyestore.inventory.InventoryRepository;
import com.eyestore.inventory.InventoryService;
import com.eyestore.order.Order;
import com.eyestore.order.OrderItem;
import com.eyestore.order.OrderItemRepository;
import com.eyestore.order.OrderRepository;
import com.eyestore.order.OrderStatus;
import com.eyestore.product.dto.ProductDtos.*;
import com.eyestore.shipping.VietnamGeoCatalogService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

@Service
public class ProductService {
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final ProductImageRepository imageRepository;
    private final ProductFeatureRepository featureRepository;
    private final PromotionRepository promotionRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryService inventoryService;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final AuditService auditService;

    public ProductService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            BrandRepository brandRepository,
            ProductImageRepository imageRepository,
            ProductFeatureRepository featureRepository,
            PromotionRepository promotionRepository,
            InventoryRepository inventoryRepository,
            InventoryService inventoryService,
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            AuditService auditService
    ) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
        this.imageRepository = imageRepository;
        this.featureRepository = featureRepository;
        this.promotionRepository = promotionRepository;
        this.inventoryRepository = inventoryRepository;
        this.inventoryService = inventoryService;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.auditService = auditService;
    }

    public PagedProducts filterProducts(ProductFilterRequest filter) {
        Instant now = Instant.now();
        Set<String> activePromoProductIds = new HashSet<>();
        for (Promotion pr : promotionRepository.findByIsActiveTrueAndStartsAtBeforeAndEndsAtAfter(now, now)) {
            activePromoProductIds.add(pr.getProductId());
        }

        Map<String, Category> categories = new HashMap<>();
        categoryRepository.findAll().forEach(c -> categories.put(c.getId(), c));
        Map<String, Brand> brands = new HashMap<>();
        brandRepository.findAll().forEach(b -> brands.put(b.getId(), b));
        Map<String, Inventory> invMap = new HashMap<>();
        inventoryRepository.findAll().forEach(i -> invMap.put(i.getProductId(), i));
        Map<String, Integer> soldMap = "bestseller".equalsIgnoreCase(filter.sort())
                ? computeSoldCounts() : Collections.emptyMap();

        List<Product> baseProducts = (filter.includeInactive() || "DELETED".equalsIgnoreCase(filter.statusFilter()))
                ? productRepository.findAll()
                : productRepository.findByIsDeletedFalse();

        List<ProductView> filtered = baseProducts.stream()
                .filter(p -> {
                    if (filter.statusFilter() != null && !filter.statusFilter().isBlank() && !"ALL".equalsIgnoreCase(filter.statusFilter())) {
                        String st = filter.statusFilter().trim().toUpperCase(Locale.ROOT);
                        if ("DELETED".equals(st)) return p.isDeleted() || p.getStatus() == ProductStatus.DELETED;
                        if ("HIDDEN".equals(st) || "INACTIVE".equals(st)) return !p.isDeleted() && (p.getStatus() == ProductStatus.HIDDEN || p.getStatus() == ProductStatus.INACTIVE);
                        if ("ACTIVE".equals(st)) return !p.isDeleted() && p.getStatus() == ProductStatus.ACTIVE;
                    }
                    if (filter.includeInactive()) {
                        return true;
                    }
                    return !p.isDeleted() && p.getStatus() == ProductStatus.ACTIVE;
                })
                .map(p -> toView(p, categories.get(p.getCategoryId()), brands.get(p.getBrandId()),
                        invMap.get(p.getId()), activePromoProductIds.contains(p.getId())))
                .filter(v -> matchesFilter(v, filter))
                .sorted(getComparator(filter.sort(), soldMap))
                .toList();

        int page = Math.max(1, filter.page());
        int pageSize = Math.max(1, Math.min(50, filter.pageSize()));
        int fromIndex = Math.min((page - 1) * pageSize, filtered.size());
        int toIndex = Math.min(fromIndex + pageSize, filtered.size());
        return new PagedProducts(filtered.subList(fromIndex, toIndex), filtered.size(), page, pageSize);
    }

    public List<String> getSearchSuggestions(String q) {
        String norm = VietnamGeoCatalogService.normalizeText(q);
        LinkedHashSet<String> suggestions = new LinkedHashSet<>();
        Map<String, Category> categories = new HashMap<>();
        categoryRepository.findAll().forEach(c -> categories.put(c.getId(), c));
        Map<String, Brand> brands = new HashMap<>();
        brandRepository.findAll().forEach(b -> brands.put(b.getId(), b));

        for (Product p : productRepository.findByIsDeletedFalse()) {
            if (p.getStatus() != ProductStatus.ACTIVE) continue;
            if (norm.isEmpty() || VietnamGeoCatalogService.normalizeText(p.getName()).contains(norm)) {
                suggestions.add(p.getName());
            }
            Brand b = brands.get(p.getBrandId());
            if (b != null && (norm.isEmpty() || VietnamGeoCatalogService.normalizeText(b.getName()).contains(norm))) {
                suggestions.add(b.getName());
            }
            Category c = categories.get(p.getCategoryId());
            if (c != null && (norm.isEmpty() || VietnamGeoCatalogService.normalizeText(c.getName()).contains(norm))) {
                suggestions.add(c.getName());
            }
            if (suggestions.size() >= 10) break;
        }
        return new ArrayList<>(suggestions).subList(0, Math.min(8, suggestions.size()));
    }

    private Map<String, Integer> computeSoldCounts() {
        Map<String, Integer> sold = new HashMap<>();
        Set<String> validOrderIds = new HashSet<>();
        for (Order o : orderRepository.findAll()) {
            if (o.getOrderStatus() != OrderStatus.REJECTED
                    && o.getOrderStatus() != OrderStatus.CANCELLED
                    && o.getOrderStatus() != OrderStatus.EXPIRED) {
                validOrderIds.add(o.getId());
            }
        }
        for (OrderItem item : orderItemRepository.findAll()) {
            if (validOrderIds.contains(item.getOrderId())) {
                sold.merge(item.getProductId(), item.getQuantity(), Integer::sum);
            }
        }
        return sold;
    }

    @Transactional
    public ProductView getProductDetail(String id, boolean incrementView) {
        Product p = productRepository.findById(id)
                .filter(prod -> !prod.isDeleted())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy sản phẩm."));
        if (incrementView) {
            p.setViewCount(p.getViewCount() + 1);
            productRepository.save(p);
        }
        Instant now = Instant.now();
        boolean hasPromo = promotionRepository.findByIsActiveTrueAndStartsAtBeforeAndEndsAtAfter(now, now)
                .stream().anyMatch(pr -> pr.getProductId().equals(p.getId()));

        return toView(p,
                categoryRepository.findById(p.getCategoryId()).orElse(null),
                brandRepository.findById(p.getBrandId()).orElse(null),
                inventoryRepository.findById(p.getId()).orElse(null),
                hasPromo);
    }

    @Transactional
    public ProductView createProduct(UpsertProductRequest req, String actorId, String actorRole) {
        validateUpsertRequest(req);
        if (productRepository.findBySku(req.sku().trim()).isPresent()) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.VALIDATION_ERROR,
                    "Mã SKU đã tồn tại trong hệ thống.");
        }

        Product p = new Product();
        p.setId("P" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase());
        applyFields(p, req);
        productRepository.save(p);

        Inventory inv = new Inventory();
        inv.setProductId(p.getId());
        inv.setStockOnHand(req.stockOnHand());
        inv.setReservedQuantity(0);
        inventoryRepository.save(inv);

        saveImagesAndFeatures(p.getId(), req);
        auditService.log(actorId, actorRole, "CREATE_PRODUCT", "PRODUCT", p.getId(),
                null, p.getSku(), "Tạo sản phẩm mới");
        return getProductDetail(p.getId(), false);
    }

    @Transactional
    public ProductView updateProduct(String id, UpsertProductRequest req, String actorId, String actorRole) {
        validateUpsertRequest(req);
        Product p = productRepository.findById(id)
                .filter(prod -> !prod.isDeleted())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy sản phẩm."));

        if (productRepository.existsBySkuAndIdNot(req.sku().trim(), id)) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.VALIDATION_ERROR,
                    "Mã SKU đã thuộc về sản phẩm khác.");
        }

        String oldPrice = p.getSalePrice().toPlainString();
        applyFields(p, req);
        p.setUpdatedAt(Instant.now());
        productRepository.save(p);

        Inventory inv = inventoryRepository.findById(id).orElse(null);
        if (inv == null) {
            Inventory createdInv = new Inventory();
            createdInv.setProductId(id);
            createdInv.setStockOnHand(req.stockOnHand());
            createdInv.setReservedQuantity(0);
            inventoryRepository.save(createdInv);
        } else if (inv.getStockOnHand() != req.stockOnHand()) {
            inventoryService.adjustStock(id, req.stockOnHand(),
                    "Cập nhật tồn kho từ form sửa sản phẩm", actorId, actorRole);
        }

        imageRepository.deleteByProductId(id);
        featureRepository.deleteByProductId(id);
        imageRepository.flush();
        featureRepository.flush();
        saveImagesAndFeatures(id, req);

        auditService.log(actorId, actorRole, "UPDATE_PRODUCT", "PRODUCT", p.getId(),
                oldPrice, p.getSalePrice().toPlainString(), "Cập nhật thông tin sản phẩm");
        return getProductDetail(id, false);
    }

    @Transactional
    public ProductView hideProduct(String id, String actorId, String actorRole) {
        Product p = productRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy sản phẩm."));
        p.setStatus(ProductStatus.HIDDEN);
        p.setUpdatedAt(Instant.now());
        productRepository.save(p);
        auditService.log(actorId, actorRole, "HIDE_PRODUCT", "PRODUCT", id, "ACTIVE", "HIDDEN", "Ẩn sản phẩm khỏi danh mục công khai");
        return getProductDetail(id, false);
    }

    @Transactional
    public ProductView unhideProduct(String id, String actorId, String actorRole) {
        Product p = productRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy sản phẩm."));
        p.setStatus(ProductStatus.ACTIVE);
        p.setDeleted(false);
        p.setUpdatedAt(Instant.now());
        productRepository.save(p);
        auditService.log(actorId, actorRole, "UNHIDE_PRODUCT", "PRODUCT", id, "HIDDEN", "ACTIVE", "Hiện sản phẩm lại công khai");
        return getProductDetail(id, false);
    }

    @Transactional
    public void softDelete(String id, String actorId, String actorRole) {
        Product p = productRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy sản phẩm."));
        p.setDeleted(true);
        p.setStatus(ProductStatus.DELETED);
        p.setUpdatedAt(Instant.now());
        productRepository.save(p);
        auditService.log(actorId, actorRole, "SOFT_DELETE_PRODUCT", "PRODUCT", id, "ACTIVE", "DELETED", "Ngừng kinh doanh");
    }

    @Transactional
    public ProductView restoreProduct(String id, String actorId, String actorRole) {
        Product p = productRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy sản phẩm."));
        p.setDeleted(false);
        p.setStatus(ProductStatus.ACTIVE);
        p.setUpdatedAt(Instant.now());
        productRepository.save(p);
        auditService.log(actorId, actorRole, "RESTORE_PRODUCT", "PRODUCT", id, "DELETED", "ACTIVE", "Khôi phục sản phẩm");
        return getProductDetail(id, false);
    }

    @Transactional
    public Category createCategory(UpsertCategoryRequest req, String actorId, String actorRole) {
        String slug = req.slug().trim().toLowerCase();
        String name = req.name().trim();
        if (categoryRepository.findBySlugIgnoreCase(slug).isPresent()) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.VALIDATION_ERROR,
                    "Slug danh mục đã tồn tại.");
        }
        if (categoryRepository.findByNameIgnoreCase(name).isPresent()) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.VALIDATION_ERROR,
                    "Tên danh mục đã tồn tại.");
        }
        Category cat = new Category("cat_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8), slug, name);
        categoryRepository.save(cat);
        auditService.log(actorId, actorRole, "CREATE_CATEGORY", "CATEGORY", cat.getId(), null, name, "Tạo danh mục mới");
        return cat;
    }

    @Transactional
    public Category updateCategory(String id, UpsertCategoryRequest req, String actorId, String actorRole) {
        Category cat = categoryRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy danh mục."));
        String slug = req.slug().trim().toLowerCase();
        String name = req.name().trim();
        categoryRepository.findBySlugIgnoreCase(slug).ifPresent(other -> {
            if (!other.getId().equals(id)) {
                throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.VALIDATION_ERROR, "Slug danh mục đã tồn tại.");
            }
        });
        String oldName = cat.getName();
        cat.setSlug(slug);
        cat.setName(name);
        categoryRepository.save(cat);
        auditService.log(actorId, actorRole, "UPDATE_CATEGORY", "CATEGORY", id, oldName, name, "Cập nhật danh mục");
        return cat;
    }

    @Transactional
    public Brand createBrand(UpsertBrandRequest req, String actorId, String actorRole) {
        String name = req.name().trim();
        if (brandRepository.findByNameIgnoreCase(name).isPresent()) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.VALIDATION_ERROR,
                    "Tên thương hiệu đã tồn tại.");
        }
        String origin = req.originCountry() != null ? req.originCountry().trim() : "";
        Brand brand = new Brand("brand_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8), name, origin);
        brandRepository.save(brand);
        auditService.log(actorId, actorRole, "CREATE_BRAND", "BRAND", brand.getId(), null, name, "Tạo thương hiệu mới");
        return brand;
    }

    @Transactional
    public Brand updateBrand(String id, UpsertBrandRequest req, String actorId, String actorRole) {
        Brand brand = brandRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy thương hiệu."));
        String name = req.name().trim();
        brandRepository.findByNameIgnoreCase(name).ifPresent(other -> {
            if (!other.getId().equals(id)) {
                throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.VALIDATION_ERROR, "Tên thương hiệu đã tồn tại.");
            }
        });
        String oldName = brand.getName();
        brand.setName(name);
        brand.setOriginCountry(req.originCountry() != null ? req.originCountry().trim() : brand.getOriginCountry());
        brandRepository.save(brand);
        auditService.log(actorId, actorRole, "UPDATE_BRAND", "BRAND", id, oldName, name, "Cập nhật thương hiệu");
        return brand;
    }

    private void validateUpsertRequest(UpsertProductRequest req) {
        if (req.originalPrice().compareTo(BigDecimal.ZERO) <= 0 || req.salePrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Giá gốc và giá bán phải lớn hơn 0.");
        }
        if (req.salePrice().compareTo(req.originalPrice()) > 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Giá khuyến mãi không được lớn hơn giá gốc.");
        }
        if (!categoryRepository.existsById(req.categoryId().trim())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Danh mục sản phẩm không tồn tại trong hệ thống.");
        }
        if (!brandRepository.existsById(req.brandId().trim())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Thương hiệu sản phẩm không tồn tại trong hệ thống.");
        }
        if (req.images() != null) {
            for (String url : req.images()) {
                if (url != null && !url.isBlank()
                        && !(url.trim().startsWith("/") || url.trim().startsWith("http://") || url.trim().startsWith("https://"))) {
                    throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                            "Định dạng đường dẫn ảnh không hợp lệ (cần /... hoặc http(s)://...).");
                }
            }
        }
    }

    private void applyFields(Product p, UpsertProductRequest req) {
        p.setSku(req.sku().trim());
        p.setName(req.name().trim());
        p.setBrandId(req.brandId().trim());
        p.setCategoryId(req.categoryId().trim());
        p.setOriginalPrice(req.originalPrice());
        p.setSalePrice(req.salePrice());
        p.setCurrency(req.currency() != null && !req.currency().isBlank() ? req.currency().trim().toUpperCase() : "VND");
        p.setDescription(req.description().trim());
        p.setMaterial(req.material().trim());
        p.setFrameStyle(req.frameStyle().trim());
        p.setColor(req.color().trim());
        p.setFrameSize(req.frameSize().trim());
        p.setWeightGrams(req.weightGrams() > 0 ? req.weightGrams() : 18);
        p.setLensType(req.lensType().trim());
        if (req.highlightBadge() != null) {
            String badge = req.highlightBadge().trim();
            p.setHighlightBadge(badge.isEmpty() ? null : badge);
        } else if (p.getHighlightBadge() == null) {
            p.setHighlightBadge(req.salePrice().compareTo(req.originalPrice()) < 0 ? "Hot" : "New");
        }
        if ("HIDDEN".equalsIgnoreCase(req.status()) || "INACTIVE".equalsIgnoreCase(req.status())) {
            p.setStatus(ProductStatus.HIDDEN);
        } else if ("DELETED".equalsIgnoreCase(req.status())) {
            p.setStatus(ProductStatus.DELETED);
            p.setDeleted(true);
        } else {
            p.setStatus(ProductStatus.ACTIVE);
            p.setDeleted(false);
        }
    }

    private void saveImagesAndFeatures(String productId, UpsertProductRequest req) {
        if (req.images() != null) {
            Set<String> seenUrls = new LinkedHashSet<>();
            for (String raw : req.images()) {
                if (raw != null && !raw.isBlank()) {
                    seenUrls.add(raw.trim());
                }
            }
            int idx = 0;
            for (String url : seenUrls) {
                imageRepository.save(new ProductImage(UUID.randomUUID().toString(), productId, url, idx++));
            }
        }
        if (req.features() != null) {
            Set<String> seenFeatures = new LinkedHashSet<>();
            for (String f : req.features()) {
                if (f != null && !f.isBlank()) {
                    seenFeatures.add(f.trim());
                }
            }
            for (String f : seenFeatures) {
                featureRepository.save(new ProductFeature(UUID.randomUUID().toString(), productId, f));
            }
        }
    }

    private ProductView toView(Product p, Category cat, Brand brand, Inventory inv, boolean deepDiscountToday) {
        int stockOnHand = inv != null ? inv.getStockOnHand() : 0;
        int reserved = inv != null ? inv.getReservedQuantity() : 0;
        int available = Math.max(0, stockOnHand - reserved);
        int discountPercent = 0;
        if (p.getOriginalPrice().compareTo(BigDecimal.ZERO) > 0 && p.getSalePrice().compareTo(p.getOriginalPrice()) < 0) {
            discountPercent = p.getOriginalPrice().subtract(p.getSalePrice())
                    .multiply(BigDecimal.valueOf(100))
                    .divide(p.getOriginalPrice(), 0, RoundingMode.HALF_UP)
                    .intValue();
        }
        List<String> images = imageRepository.findByProductIdOrderBySortOrderAsc(p.getId())
                .stream().map(ProductImage::getUrl).toList();
        List<String> features = featureRepository.findByProductId(p.getId())
                .stream().map(ProductFeature::getFeatureName).toList();

        return new ProductView(
                p.getId(), p.getSku(), p.getName(),
                p.getBrandId(), brand != null ? brand.getName() : "",
                p.getCategoryId(), cat != null ? cat.getName() : "", cat != null ? cat.getSlug() : "",
                p.getOriginalPrice(), p.getSalePrice(), discountPercent, p.getCurrency(),
                p.getDescription(), p.getMaterial(), p.getFrameStyle(), p.getColor(),
                p.getFrameSize(), p.getWeightGrams(), p.getLensType(), p.getHighlightBadge(),
                p.getViewCount(), stockOnHand, reserved, available, p.getStatus().name(),
                deepDiscountToday, features, images
        );
    }

    private boolean matchesFilter(ProductView v, ProductFilterRequest f) {
        if (f.q() != null && !f.q().isBlank()) {
            String needle = VietnamGeoCatalogService.normalizeText(f.q());
            StringBuilder haystack = new StringBuilder();
            haystack.append(v.name()).append(' ')
                    .append(v.sku()).append(' ')
                    .append(v.brandName()).append(' ')
                    .append(v.categoryName()).append(' ')
                    .append(v.material()).append(' ')
                    .append(v.frameStyle()).append(' ')
                    .append(v.color()).append(' ')
                    .append(v.lensType()).append(' ')
                    .append(v.description());
            if (v.features() != null) {
                for (String feat : v.features()) haystack.append(' ').append(feat);
            }
            String normHaystack = VietnamGeoCatalogService.normalizeText(haystack.toString());
            if (!needle.isEmpty() && !normHaystack.contains(needle)) {
                return false;
            }
        }
        if (f.categoryId() != null && !f.categoryId().isBlank() && !v.categoryId().equals(f.categoryId())) return false;
        if (f.brandId() != null && !f.brandId().isBlank() && !v.brandId().equals(f.brandId())) return false;
        if (f.material() != null && !f.material().isBlank()
                && !VietnamGeoCatalogService.normalizeText(v.material()).contains(VietnamGeoCatalogService.normalizeText(f.material()))) {
            return false;
        }
        if (f.frameStyle() != null && !f.frameStyle().isBlank()
                && !VietnamGeoCatalogService.normalizeText(v.frameStyle()).contains(VietnamGeoCatalogService.normalizeText(f.frameStyle()))) {
            return false;
        }
        if (f.color() != null && !f.color().isBlank()
                && !VietnamGeoCatalogService.normalizeText(v.color()).contains(VietnamGeoCatalogService.normalizeText(f.color()))) {
            return false;
        }
        if (f.minPrice() != null && v.salePrice().compareTo(f.minPrice()) < 0) return false;
        if (f.maxPrice() != null && v.salePrice().compareTo(f.maxPrice()) > 0) return false;
        if (Boolean.TRUE.equals(f.inStockOnly()) && v.availableQuantity() <= 0) return false;
        if (Boolean.TRUE.equals(f.onSaleOnly()) && v.salePrice().compareTo(v.originalPrice()) >= 0) return false;
        if (Boolean.TRUE.equals(f.deepDiscountToday()) && !v.deepDiscountToday()) return false;
        return true;
    }

    private Comparator<ProductView> getComparator(String sort, Map<String, Integer> soldMap) {
        if (sort == null || "featured".equalsIgnoreCase(sort)) {
            return Comparator.comparingLong(ProductView::viewCount).reversed();
        }
        return switch (sort) {
            case "bestseller" -> Comparator.<ProductView>comparingInt(v -> soldMap.getOrDefault(v.id(), 0))
                    .reversed()
                    .thenComparing(Comparator.comparingLong(ProductView::viewCount).reversed());
            case "price_asc" -> Comparator.comparing(ProductView::salePrice);
            case "price_desc" -> Comparator.comparing(ProductView::salePrice).reversed();
            case "oldest" -> Comparator.comparing(ProductView::id);
            case "most_viewed" -> Comparator.comparingLong(ProductView::viewCount).reversed();
            case "deep_discount_today", "on_sale" -> Comparator.comparingInt(ProductView::discountPercent).reversed();
            case "stock_high" -> Comparator.comparingInt(ProductView::availableQuantity).reversed();
            case "stock_low" -> Comparator.comparingInt(ProductView::availableQuantity);
            default -> Comparator.comparing(ProductView::id).reversed();
        };
    }
}
