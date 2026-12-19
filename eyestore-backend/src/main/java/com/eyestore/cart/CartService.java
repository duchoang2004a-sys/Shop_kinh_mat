package com.eyestore.cart;

import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.inventory.Inventory;
import com.eyestore.inventory.InventoryRepository;
import com.eyestore.product.Product;
import com.eyestore.product.ProductImage;
import com.eyestore.product.ProductImageRepository;
import com.eyestore.product.ProductRepository;
import com.eyestore.product.ProductStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
public class CartService {
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final ProductImageRepository imageRepository;
    private final InventoryRepository inventoryRepository;

    public CartService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            ProductImageRepository imageRepository,
            InventoryRepository inventoryRepository
    ) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.imageRepository = imageRepository;
        this.inventoryRepository = inventoryRepository;
    }

    @Transactional
    public CartView getCart(String userId) {
        Cart cart = getOrCreateCart(userId);
        List<CartItem> items = cartItemRepository.findByCartId(cart.getId());
        List<CartItemView> views = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        for (CartItem ci : items) {
            Product p = productRepository.findById(ci.getProductId()).orElse(null);
            if (p == null || p.isDeleted()) continue;
            Inventory inv = inventoryRepository.findById(p.getId()).orElse(null);
            int available = inv != null ? inv.getAvailableQuantity() : 0;
            String img = imageRepository.findByProductIdOrderBySortOrderAsc(p.getId())
                    .stream().findFirst().map(ProductImage::getUrl).orElse(null);
            boolean priceChanged = ci.getUnitPriceSnapshot().compareTo(p.getSalePrice()) != 0;
            BigDecimal lineTotal = p.getSalePrice().multiply(BigDecimal.valueOf(ci.getQuantity()));
            total = total.add(lineTotal);

            views.add(new CartItemView(
                    ci.getId(), p.getId(), p.getName(), img, ci.getLensOption(),
                    p.getSalePrice(), ci.getUnitPriceSnapshot(), priceChanged,
                    ci.getQuantity(), lineTotal, available, p.getStatus() == ProductStatus.ACTIVE
            ));
        }
        return new CartView(cart.getId(), views, total);
    }

    @Transactional
    public CartView addItem(String userId, String productId, int quantity, String lensOption) {
        if (quantity <= 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Số lượng phải lớn hơn 0.");
        }
        Product p = productRepository.findById(productId)
                .filter(prod -> !prod.isDeleted() && prod.getStatus() == ProductStatus.ACTIVE)
                .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                        "Sản phẩm không tồn tại hoặc đã ngừng kinh doanh."));
        Inventory inv = inventoryRepository.findById(productId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Thiếu tồn kho."));

        Cart cart = getOrCreateCart(userId);
        String option = (lensOption == null || lensOption.isBlank()) ? "Standard" : lensOption.trim();
        Optional<CartItem> existing = cartItemRepository.findByCartIdAndProductIdAndLensOption(cart.getId(), productId, option);
        int targetQty = existing.map(ci -> ci.getQuantity() + quantity).orElse(quantity);

        if (targetQty > inv.getAvailableQuantity()) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.OUT_OF_STOCK,
                    "Sản phẩm hiện chỉ còn " + inv.getAvailableQuantity() + " sản phẩm có thể đặt mua.",
                    Map.of("productId", productId, "requestedQuantity", targetQty, "availableQuantity", inv.getAvailableQuantity()));
        }

        CartItem item = existing.orElseGet(() -> {
            CartItem ci = new CartItem();
            ci.setId(UUID.randomUUID().toString());
            ci.setCartId(cart.getId());
            ci.setProductId(productId);
            ci.setLensOption(option);
            return ci;
        });
        item.setQuantity(targetQty);
        item.setUnitPriceSnapshot(p.getSalePrice());
        item.setUpdatedAt(Instant.now());
        cartItemRepository.save(item);
        return getCart(userId);
    }

    @Transactional
    public CartView updateItemQuantity(String userId, String itemId, int quantity) {
        if (quantity <= 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Số lượng phải lớn hơn 0.");
        }
        Cart cart = getOrCreateCart(userId);
        CartItem item = cartItemRepository.findById(itemId)
                .filter(ci -> ci.getCartId().equals(cart.getId()))
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy sản phẩm trong giỏ."));
        Inventory inv = inventoryRepository.findById(item.getProductId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Thiếu tồn kho."));

        if (quantity > inv.getAvailableQuantity()) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.OUT_OF_STOCK,
                    "Số lượng khả dụng chỉ còn " + inv.getAvailableQuantity() + ".");
        }
        item.setQuantity(quantity);
        item.setUpdatedAt(Instant.now());
        cartItemRepository.save(item);
        return getCart(userId);
    }

    @Transactional
    public CartView removeItem(String userId, String itemId) {
        Cart cart = getOrCreateCart(userId);
        cartItemRepository.findById(itemId)
                .filter(ci -> ci.getCartId().equals(cart.getId()))
                .ifPresent(cartItemRepository::delete);
        return getCart(userId);
    }

    @Transactional
    public void clearPurchasedProducts(String userId, List<String> productIds) {
        Cart cart = getOrCreateCart(userId);
        for (String pid : productIds) {
            cartItemRepository.deleteByCartIdAndProductId(cart.getId(), pid);
        }
    }

    private Cart getOrCreateCart(String userId) {
        return cartRepository.findByUserId(userId).orElseGet(() -> {
            Cart c = new Cart();
            c.setId(UUID.randomUUID().toString());
            c.setUserId(userId);
            return cartRepository.save(c);
        });
    }

    public record CartItemView(
            String id, String productId, String name, String imageUrl, String lensOption,
            BigDecimal unitPrice, BigDecimal unitPriceSnapshot, boolean priceChanged,
            int quantity, BigDecimal lineTotal, int availableQuantity, boolean active
    ) {}

    public record CartView(String id, List<CartItemView> items, BigDecimal subtotal) {}
}
