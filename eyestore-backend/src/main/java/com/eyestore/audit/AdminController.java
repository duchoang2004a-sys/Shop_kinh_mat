package com.eyestore.audit;

import com.eyestore.common.ApiResponse;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.inventory.Inventory;
import com.eyestore.inventory.InventoryRepository;
import com.eyestore.order.Order;
import com.eyestore.order.OrderItem;
import com.eyestore.order.OrderItemRepository;
import com.eyestore.order.OrderRepository;
import com.eyestore.order.OrderStatus;
import com.eyestore.payment.*;
import com.eyestore.product.Product;
import com.eyestore.product.ProductImage;
import com.eyestore.product.ProductImageRepository;
import com.eyestore.product.ProductRepository;
import com.eyestore.product.ProductStatus;
import com.eyestore.role.UserRoleRepository;
import com.eyestore.security.UserPrincipal;
import com.eyestore.shipping.*;
import com.eyestore.user.User;
import com.eyestore.user.UserRepository;
import com.eyestore.user.UserStatus;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AuditLogRepository auditLogRepository;
    private final AppSettingRepository appSettingRepository;
    private final AuditService auditService;
    private final ProductRepository productRepository;
    private final ProductImageRepository productImageRepository;
    private final InventoryRepository inventoryRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final BankTransferConfigRepository bankConfigRepository;
    private final ShippingFeeRuleRepository shippingRuleRepository;
    private final VnProvinceRepository provinceRepository;
    private final VietnamGeoCatalogService geoCatalogService;
    private final PaymentService paymentService;
    private final PaymentRepository paymentRepository;
    private final PaymentWebhookEventRepository webhookEventRepository;

    public AdminController(
            AuditLogRepository auditLogRepository,
            AppSettingRepository appSettingRepository,
            AuditService auditService,
            ProductRepository productRepository,
            ProductImageRepository productImageRepository,
            InventoryRepository inventoryRepository,
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            UserRepository userRepository,
            UserRoleRepository userRoleRepository,
            BankTransferConfigRepository bankConfigRepository,
            ShippingFeeRuleRepository shippingRuleRepository,
            VnProvinceRepository provinceRepository,
            VietnamGeoCatalogService geoCatalogService,
            PaymentService paymentService,
            PaymentRepository paymentRepository,
            PaymentWebhookEventRepository webhookEventRepository
    ) {
        this.auditLogRepository = auditLogRepository;
        this.appSettingRepository = appSettingRepository;
        this.auditService = auditService;
        this.productRepository = productRepository;
        this.productImageRepository = productImageRepository;
        this.inventoryRepository = inventoryRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.bankConfigRepository = bankConfigRepository;
        this.shippingRuleRepository = shippingRuleRepository;
        this.provinceRepository = provinceRepository;
        this.geoCatalogService = geoCatalogService;
        this.paymentService = paymentService;
        this.paymentRepository = paymentRepository;
        this.webhookEventRepository = webhookEventRepository;
    }

    @GetMapping("/overview")
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ApiResponse<Map<String, Object>> overview() {
        List<Product> products = productRepository.findByIsDeletedFalse();
        long activeProducts = products.stream().filter(p -> p.getStatus() == ProductStatus.ACTIVE).count();
        List<Inventory> inventories = inventoryRepository.findAll();
        long outOfStock = inventories.stream().filter(i -> i.getAvailableQuantity() <= 0).count();
        long lowStock = inventories.stream()
                .filter(i -> i.getAvailableQuantity() > 0 && i.getAvailableQuantity() <= 5).count();

        List<Order> orders = orderRepository.findAllByOrderByCreatedAtDesc();
        long pendingOrders = orders.stream().filter(o -> o.getOrderStatus() == OrderStatus.PENDING_APPROVAL).count();
        BigDecimal revenue = orders.stream()
                .filter(o -> o.getOrderStatus() != OrderStatus.REJECTED && o.getOrderStatus() != OrderStatus.CANCELLED)
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return ApiResponse.ok(Map.of(
                "totalProducts", products.size(),
                "activeProducts", activeProducts,
                "outOfStock", outOfStock,
                "lowStock", lowStock,
                "pendingOrders", pendingOrders,
                "totalOrders", orders.size(),
                "revenue", revenue,
                "totalUsers", userRepository.count()
        ));
    }

    @GetMapping("/analytics")
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ApiResponse<Map<String, Object>> analytics(
            @RequestParam(defaultValue = "7") int days,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        int periodDays = Math.max(1, Math.min(30, days));
        ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
        LocalDate today = LocalDate.now(zone);

        List<Product> products = productRepository.findByIsDeletedFalse();
        Map<String, Product> productMap = new HashMap<>();
        products.forEach(p -> productMap.put(p.getId(), p));

        long activeProducts = products.stream().filter(p -> p.getStatus() == ProductStatus.ACTIVE).count();
        List<Inventory> inventories = inventoryRepository.findAll();
        Map<String, Inventory> invMap = new HashMap<>();
        inventories.forEach(i -> invMap.put(i.getProductId(), i));

        long outOfStock = inventories.stream().filter(i -> i.getAvailableQuantity() <= 0).count();
        long lowStock = inventories.stream()
                .filter(i -> i.getAvailableQuantity() > 0 && i.getAvailableQuantity() <= 5).count();

        List<Map<String, Object>> lowStockList = new ArrayList<>();
        for (Product p : products) {
            Inventory inv = invMap.get(p.getId());
            int avail = inv != null ? inv.getAvailableQuantity() : 0;
            int onHand = inv != null ? inv.getStockOnHand() : 0;
            if (avail <= 5) {
                String img = productImageRepository.findByProductIdOrderBySortOrderAsc(p.getId())
                        .stream().findFirst().map(ProductImage::getUrl).orElse(null);
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", p.getId());
                row.put("sku", p.getSku());
                row.put("name", p.getName());
                row.put("availableQuantity", avail);
                row.put("stockOnHand", onHand);
                row.put("imageUrl", img);
                lowStockList.add(row);
            }
        }
        lowStockList.sort(Comparator.comparingInt(m -> ((Number) m.get("availableQuantity")).intValue()));

        List<Order> allOrders = orderRepository.findAllByOrderByCreatedAtDesc();
        Map<OrderStatus, Long> statusCounts = new EnumMap<>(OrderStatus.class);
        for (OrderStatus s : OrderStatus.values()) statusCounts.put(s, 0L);

        Map<LocalDate, BigDecimal> dailyRevenue = new LinkedHashMap<>();
        Map<LocalDate, Long> dailyOrders = new LinkedHashMap<>();
        for (int i = periodDays - 1; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            dailyRevenue.put(d, BigDecimal.ZERO);
            dailyOrders.put(d, 0L);
        }

        BigDecimal totalRevenue = BigDecimal.ZERO;
        BigDecimal periodRevenue = BigDecimal.ZERO;
        Set<String> validOrderIds = new HashSet<>();

        for (Order o : allOrders) {
            statusCounts.merge(o.getOrderStatus(), 1L, Long::sum);
            boolean countedRevenue = o.getOrderStatus() != OrderStatus.REJECTED
                    && o.getOrderStatus() != OrderStatus.CANCELLED
                    && o.getOrderStatus() != OrderStatus.EXPIRED;
            if (countedRevenue) {
                validOrderIds.add(o.getId());
                totalRevenue = totalRevenue.add(o.getTotalAmount());
            }
            if (o.getCreatedAt() != null) {
                LocalDate d = o.getCreatedAt().atZone(zone).toLocalDate();
                if (dailyOrders.containsKey(d)) {
                    dailyOrders.merge(d, 1L, Long::sum);
                    if (countedRevenue) {
                        dailyRevenue.merge(d, o.getTotalAmount(), BigDecimal::add);
                        periodRevenue = periodRevenue.add(o.getTotalAmount());
                    }
                }
            }
        }

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM");
        List<Map<String, Object>> revenueSeries = new ArrayList<>();
        for (LocalDate d : dailyRevenue.keySet()) {
            revenueSeries.add(Map.of(
                    "date", d.toString(),
                    "label", d.format(fmt),
                    "revenue", dailyRevenue.get(d),
                    "orderCount", dailyOrders.getOrDefault(d, 0L)
            ));
        }

        List<Map<String, Object>> ordersByStatus = List.of(
                Map.of("key", "PENDING_APPROVAL", "label", "Chờ duyệt", "count", statusCounts.get(OrderStatus.PENDING_APPROVAL)),
                Map.of("key", "AWAITING_PAYMENT", "label", "Chờ thanh toán", "count",
                        statusCounts.get(OrderStatus.APPROVED_AWAITING_PAYMENT) + statusCounts.get(OrderStatus.PAYMENT_PROCESSING)),
                Map.of("key", "PROCESSING", "label", "Đang chuẩn bị", "count",
                        statusCounts.get(OrderStatus.PAID) + statusCounts.get(OrderStatus.PROCESSING)),
                Map.of("key", "SHIPPING", "label", "Đang giao", "count", statusCounts.get(OrderStatus.SHIPPING)),
                Map.of("key", "DELIVERED", "label", "Hoàn thành", "count", statusCounts.get(OrderStatus.DELIVERED)),
                Map.of("key", "CLOSED", "label", "Hủy / Từ chối", "count",
                        statusCounts.get(OrderStatus.REJECTED) + statusCounts.get(OrderStatus.CANCELLED) + statusCounts.get(OrderStatus.EXPIRED))
        );

        Map<String, Integer> soldQtyMap = new HashMap<>();
        Map<String, BigDecimal> productRevMap = new HashMap<>();
        for (OrderItem item : orderItemRepository.findAll()) {
            if (validOrderIds.contains(item.getOrderId())) {
                soldQtyMap.merge(item.getProductId(), item.getQuantity(), Integer::sum);
                productRevMap.merge(item.getProductId(), item.getLineTotal(), BigDecimal::add);
            }
        }

        List<Map<String, Object>> topProducts = products.stream()
                .sorted(Comparator.<Product>comparingInt(p -> soldQtyMap.getOrDefault(p.getId(), 0))
                        .reversed()
                        .thenComparing(Comparator.comparingLong(Product::getViewCount).reversed()))
                .limit(5)
                .map(p -> {
                    Inventory inv = invMap.get(p.getId());
                    String img = productImageRepository.findByProductIdOrderBySortOrderAsc(p.getId())
                            .stream().findFirst().map(ProductImage::getUrl).orElse(null);
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", p.getId());
                    m.put("sku", p.getSku());
                    m.put("name", p.getName());
                    m.put("salePrice", p.getSalePrice());
                    m.put("soldQuantity", soldQtyMap.getOrDefault(p.getId(), 0));
                    m.put("revenue", productRevMap.getOrDefault(p.getId(), BigDecimal.ZERO));
                    m.put("viewCount", p.getViewCount());
                    m.put("availableQuantity", inv != null ? inv.getAvailableQuantity() : 0);
                    m.put("imageUrl", img != null ? img : "");
                    return m;
                })
                .toList();

        boolean isAdmin = principal != null && principal.hasRole("SUPER_ADMIN");
        long totalUsers = 0, lockedUsers = 0, customerCount = 0, sellerCount = 0, adminCount = 0;
        if (isAdmin) {
            List<User> allUsers = userRepository.findAll();
            totalUsers = allUsers.size();
            for (User u : allUsers) {
                if (u.getStatus() == UserStatus.LOCKED) lockedUsers++;
                List<String> roles = userRoleRepository.findRoleNamesByUserId(u.getId());
                if (roles.contains("SUPER_ADMIN")) adminCount++;
                else if (roles.contains("SELLER")) sellerCount++;
                else customerCount++;
            }
        } else {
            totalUsers = userRepository.count();
        }

        long anomalyPaymentsCount = paymentRepository.findByReviewRequiredTrueOrderByUpdatedAtDesc().size();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("periodDays", periodDays);
        payload.put("totalProducts", products.size());
        payload.put("activeProducts", activeProducts);
        payload.put("outOfStock", outOfStock);
        payload.put("lowStock", lowStock);
        payload.put("pendingOrders", statusCounts.get(OrderStatus.PENDING_APPROVAL));
        payload.put("awaitingPaymentOrders", statusCounts.get(OrderStatus.APPROVED_AWAITING_PAYMENT)
                + statusCounts.get(OrderStatus.PAYMENT_PROCESSING));
        payload.put("processingOrders", statusCounts.get(OrderStatus.PAID) + statusCounts.get(OrderStatus.PROCESSING));
        payload.put("shippingOrders", statusCounts.get(OrderStatus.SHIPPING));
        payload.put("deliveredOrders", statusCounts.get(OrderStatus.DELIVERED));
        payload.put("totalOrders", allOrders.size());
        payload.put("revenue", totalRevenue);
        payload.put("periodRevenue", periodRevenue);
        payload.put("totalUsers", totalUsers);
        payload.put("lockedUsers", lockedUsers);
        payload.put("customerCount", customerCount);
        payload.put("sellerCount", sellerCount);
        payload.put("adminCount", adminCount);
        payload.put("anomalyPaymentsCount", anomalyPaymentsCount);
        payload.put("revenueSeries", revenueSeries);
        payload.put("ordersByStatus", ordersByStatus);
        payload.put("topProducts", topProducts);
        payload.put("lowStockProducts", lowStockList);
        return ApiResponse.ok(payload);
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<List<AuditLog>> auditLogs() {
        return ApiResponse.ok(auditLogRepository.findTop100ByOrderByCreatedAtDesc());
    }

    @GetMapping("/settings")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<List<AppSetting>> settings() {
        return ApiResponse.ok(appSettingRepository.findAll());
    }

    @PatchMapping("/settings")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<AppSetting> updateSetting(
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        String key = body.get("key");
        String value = body.get("value");
        String oldVal = appSettingRepository.findById(key).map(AppSetting::getSettingValue).orElse(null);
        AppSetting saved = appSettingRepository.save(new AppSetting(key, value));
        auditService.log(actor.getUserId(), String.join(",", actor.getRoles()),
                "UPDATE_SETTING", "APP_SETTING", key, oldVal, value, "Cập nhật cấu hình hệ thống");
        return ApiResponse.ok(saved);
    }

    @GetMapping("/bank-config")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<BankTransferConfig> getBankConfig() {
        return ApiResponse.ok(bankConfigRepository.findFirstByIsActiveTrueOrderByUpdatedAtDesc()
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Chưa có cấu hình tài khoản ngân hàng.")));
    }

    @PutMapping("/bank-config")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Transactional
    public ApiResponse<BankTransferConfig> updateBankConfig(
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        String bankBin = str(body.get("bankBin"));
        String bankName = str(body.get("bankName"));
        String accountNumber = str(body.get("accountNumber"));
        String accountName = str(body.get("accountName"));
        if (bankBin.isBlank() || bankName.isBlank() || accountNumber.isBlank() || accountName.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Bắt buộc nhập đầy đủ Bank BIN, Tên ngân hàng, Số tài khoản và Tên chủ tài khoản.");
        }
        int ttl = body.get("qrTtlMinutes") instanceof Number n ? Math.max(5, n.intValue()) : 15;
        String mode = str(body.get("providerMode"));
        if (mode.isBlank()) mode = "MANUAL_VERIFICATION";

        BankTransferConfig cfg = bankConfigRepository.findFirstByIsActiveTrueOrderByUpdatedAtDesc()
                .orElseGet(() -> {
                    BankTransferConfig c = new BankTransferConfig();
                    c.setId("cfg_bank_default");
                    return c;
                });
        String oldSummary = cfg.getBankBin() + "/" + cfg.getAccountNumber();
        cfg.setBankBin(bankBin);
        cfg.setBankName(bankName);
        cfg.setAccountNumber(accountNumber);
        cfg.setAccountName(accountName.toUpperCase());
        cfg.setQrTtlMinutes(ttl);
        cfg.setProviderMode(mode);
        cfg.setActive(true);
        cfg.setUpdatedBy(actor.getUserId());
        cfg.setUpdatedAt(Instant.now());
        BankTransferConfig saved = bankConfigRepository.save(cfg);

        auditService.log(actor.getUserId(), String.join(",", actor.getRoles()),
                "UPDATE_BANK_CONFIG", "BANK_TRANSFER_CONFIG", saved.getId(),
                oldSummary, bankBin + "/" + accountNumber, "Cập nhật tài khoản ngân hàng nhận VietQR");
        return ApiResponse.ok(saved);
    }

    @GetMapping("/shipping-rule")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<ShippingFeeRule> getShippingRule() {
        return ApiResponse.ok(shippingRuleRepository.findFirstByIsActiveTrue()
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy cấu hình phí vận chuyển.")));
    }

    @PutMapping("/shipping-rule")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Transactional
    public ApiResponse<ShippingFeeRule> updateShippingRule(
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        ShippingFeeRule rule = shippingRuleRepository.findFirstByIsActiveTrue()
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy cấu hình phí vận chuyển."));
        if (body.get("warehouseName") != null) rule.setWarehouseName(str(body.get("warehouseName")));
        if (body.get("warehouseLat") instanceof Number n) rule.setWarehouseLat(BigDecimal.valueOf(n.doubleValue()));
        if (body.get("warehouseLng") instanceof Number n) rule.setWarehouseLng(BigDecimal.valueOf(n.doubleValue()));
        if (body.get("baseFee") instanceof Number n) rule.setBaseFee(BigDecimal.valueOf(n.doubleValue()));
        if (body.get("tier2PerKmFee") instanceof Number n) rule.setTier2PerKmFee(BigDecimal.valueOf(n.doubleValue()));
        if (body.get("remoteSurcharge") instanceof Number n) rule.setRemoteSurcharge(BigDecimal.valueOf(n.doubleValue()));
        if (body.get("fallbackFee") instanceof Number n) rule.setFallbackFee(BigDecimal.valueOf(n.doubleValue()));
        if (body.get("freeShippingThreshold") instanceof Number n) rule.setFreeShippingThreshold(BigDecimal.valueOf(n.doubleValue()));
        if (body.get("shippingDiscountAmount") instanceof Number n) rule.setShippingDiscountAmount(BigDecimal.valueOf(n.doubleValue()));
        ShippingFeeRule saved = shippingRuleRepository.save(rule);
        auditService.log(actor.getUserId(), String.join(",", actor.getRoles()),
                "UPDATE_SHIPPING_RULE", "SHIPPING_FEE_RULE", saved.getId(),
                null, "base=" + saved.getBaseFee() + ", free=" + saved.getFreeShippingThreshold(),
                "Cập nhật cấu hình phí vận chuyển & kho");
        return ApiResponse.ok(saved);
    }

    @GetMapping("/vietnam-provinces")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<List<VnProvince>> listAllProvincesForAdmin() {
        return ApiResponse.ok(provinceRepository.findAllByOrderByNameAsc());
    }

    @PatchMapping("/vietnam-provinces/{code}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<Map<String, Object>> updateProvinceZone(
            @PathVariable String code,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        boolean active = body.get("active") == null || Boolean.TRUE.equals(body.get("active"));
        BigDecimal surcharge = body.get("surcharge") instanceof Number n
                ? BigDecimal.valueOf(n.doubleValue()) : null;
        geoCatalogService.setProvinceActive(code, active, surcharge);
        auditService.log(actor.getUserId(), String.join(",", actor.getRoles()),
                "UPDATE_DELIVERY_ZONE", "VN_PROVINCE", code,
                null, "active=" + active + ", surcharge=" + surcharge,
                "Cập nhật vùng giao hàng");
        return ApiResponse.ok(Map.of("code", code, "active", active));
    }

    @GetMapping("/payments")
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ApiResponse<List<Payment>> listAllPayments() {
        return ApiResponse.ok(paymentService.listAllPayments());
    }

    @GetMapping("/payments/anomalies")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<List<Payment>> listAnomalies() {
        return ApiResponse.ok(paymentService.listAnomalyPayments());
    }

    @GetMapping("/webhooks")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<List<PaymentWebhookEvent>> listWebhookEvents() {
        return ApiResponse.ok(webhookEventRepository.findTop100ByOrderByProcessedAtDesc());
    }

    private static String str(Object o) {
        return o != null ? String.valueOf(o).trim() : "";
    }
}
