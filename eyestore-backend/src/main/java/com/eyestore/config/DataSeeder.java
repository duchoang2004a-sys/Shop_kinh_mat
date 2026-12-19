package com.eyestore.config;

import com.eyestore.audit.AppSetting;
import com.eyestore.audit.AppSettingRepository;
import com.eyestore.inventory.Inventory;
import com.eyestore.inventory.InventoryRepository;
import com.eyestore.payment.BankTransferConfig;
import com.eyestore.payment.BankTransferConfigRepository;
import com.eyestore.product.*;
import com.eyestore.role.Role;
import com.eyestore.role.RoleRepository;
import com.eyestore.role.UserRole;
import com.eyestore.role.UserRoleRepository;
import com.eyestore.shipping.*;
import com.eyestore.user.User;
import com.eyestore.user.UserRepository;
import com.eyestore.user.UserStatus;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Component
public class DataSeeder implements CommandLineRunner {
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final ProductRepository productRepository;
    private final ProductImageRepository imageRepository;
    private final ProductFeatureRepository featureRepository;
    private final PromotionRepository promotionRepository;
    private final InventoryRepository inventoryRepository;
    private final ShippingFeeRuleRepository shippingRuleRepository;
    private final VnProvinceRepository provinceRepository;
    private final VnWardRepository wardRepository;
    private final BankTransferConfigRepository bankConfigRepository;
    private final AppSettingRepository appSettingRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;

    public DataSeeder(
            RoleRepository roleRepository,
            UserRepository userRepository,
            UserRoleRepository userRoleRepository,
            CategoryRepository categoryRepository,
            BrandRepository brandRepository,
            ProductRepository productRepository,
            ProductImageRepository imageRepository,
            ProductFeatureRepository featureRepository,
            PromotionRepository promotionRepository,
            InventoryRepository inventoryRepository,
            ShippingFeeRuleRepository shippingRuleRepository,
            VnProvinceRepository provinceRepository,
            VnWardRepository wardRepository,
            BankTransferConfigRepository bankConfigRepository,
            AppSettingRepository appSettingRepository,
            PasswordEncoder passwordEncoder,
            AppProperties properties
    ) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
        this.productRepository = productRepository;
        this.imageRepository = imageRepository;
        this.featureRepository = featureRepository;
        this.promotionRepository = promotionRepository;
        this.inventoryRepository = inventoryRepository;
        this.shippingRuleRepository = shippingRuleRepository;
        this.provinceRepository = provinceRepository;
        this.wardRepository = wardRepository;
        this.bankConfigRepository = bankConfigRepository;
        this.appSettingRepository = appSettingRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    @Transactional
    public void run(String... args) {
        seedRoles();
        seedShippingRule();
        seedVietnamDivisions();
        seedBankTransferConfig();
        seedAppSettings();
        if (!properties.getSeed().isEnabled()) return;

        seedUserIfAbsent("user_super_admin", "Nguyễn Minh Quân",
                properties.getSeed().getSuperadminEmail(), "0901000001",
                properties.getSeed().getSuperadminPassword(), "SUPER_ADMIN");
        seedUserIfAbsent("user_seller_default", "Trần Thảo Vy",
                properties.getSeed().getSellerEmail(), "0901000002",
                properties.getSeed().getSellerPassword(), "SELLER");
        seedUserIfAbsent("user_customer_default", "Lê Hoàng Nam",
                properties.getSeed().getCustomerEmail(), "0901000003",
                properties.getSeed().getCustomerPassword(), "CUSTOMER");

        seedCatalog();
    }

    private void seedRoles() {
        createRoleIfAbsent("role_customer", "CUSTOMER", "Khách hàng mua sắm và theo dõi đơn");
        createRoleIfAbsent("role_seller", "SELLER", "Người bán xử lý sản phẩm, kho và duyệt đơn");
        createRoleIfAbsent("role_super_admin", "SUPER_ADMIN", "Quản trị viên cấp cao toàn hệ thống");
    }

    private void createRoleIfAbsent(String id, String name, String desc) {
        if (roleRepository.findByName(name).isEmpty()) {
            roleRepository.save(new Role(id, name, desc));
        }
    }

    private void seedUserIfAbsent(String id, String fullName, String email, String phone,
                                  String rawPassword, String roleName) {
        if (email == null || email.isBlank() || rawPassword == null || rawPassword.isBlank()) return;
        User user = userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User u = new User();
            u.setId(id);
            u.setFullName(fullName);
            u.setEmail(email.toLowerCase());
            u.setPhone(phone);
            u.setPasswordHash(passwordEncoder.encode(rawPassword));
            u.setStatus(UserStatus.ACTIVE);
            u.setEmailVerified(true);
            return userRepository.save(u);
        });

        roleRepository.findByName(roleName).ifPresent(role -> {
            List<String> existingRoles = userRoleRepository.findRoleNamesByUserId(user.getId());
            if (!existingRoles.contains(role.getName())) {
                userRoleRepository.save(new UserRole(user.getId(), role.getId(), "SEEDER"));
            }
        });
    }

    private void seedShippingRule() {
        if (shippingRuleRepository.count() == 0) {
            ShippingFeeRule rule = new ShippingFeeRule();
            rule.setId("rule_default");
            rule.setRuleName("Bảng phí Haversine & khu vực Việt Nam");
            rule.setWarehouseName("Kho Trung Tâm EyeStore TP.HCM");
            rule.setWarehouseLat(BigDecimal.valueOf(10.7745));
            rule.setWarehouseLng(BigDecimal.valueOf(106.7036));
            rule.setBaseFee(BigDecimal.valueOf(25_000));
            rule.setTier1MaxKm(BigDecimal.valueOf(5));
            rule.setTier2MaxKm(BigDecimal.valueOf(15));
            rule.setTier2PerKmFee(BigDecimal.valueOf(4_000));
            rule.setRemoteSurcharge(BigDecimal.valueOf(35_000));
            rule.setFallbackFee(BigDecimal.valueOf(35_000));
            rule.setFreeShippingThreshold(BigDecimal.valueOf(2_500_000));
            rule.setShippingDiscountAmount(BigDecimal.valueOf(10_000));
            rule.setShippingDiscountMinSubtotal(BigDecimal.valueOf(800_000));
            rule.setActive(true);
            shippingRuleRepository.save(rule);
        }
    }

    private void seedBankTransferConfig() {
        if (bankConfigRepository.count() == 0) {
            BankTransferConfig cfg = new BankTransferConfig();
            cfg.setId("cfg_bank_default");
            cfg.setBankBin("970436");
            cfg.setBankName("Vietcombank (VCB)");
            cfg.setAccountNumber("1038492019");
            cfg.setAccountName("CONG TY TNHH EYESTORE ATELIER");
            cfg.setQrTtlMinutes(15);
            cfg.setProviderMode("MANUAL_VERIFICATION");
            cfg.setActive(true);
            cfg.setUpdatedBy("SEEDER");
            bankConfigRepository.save(cfg);
        }
    }

    private void seedAppSettings() {
        saveSettingIfAbsent("store_hotline", "0901000001");
        saveSettingIfAbsent("payment_google_pay_env", properties.getPayment().getGooglePayEnv());
        saveSettingIfAbsent("payment_visa_sandbox_enabled", String.valueOf(properties.getPayment().isVisaSandboxEnabled()));
        saveSettingIfAbsent("payment_cod_enabled", String.valueOf(properties.getPayment().isCodEnabled()));
        saveSettingIfAbsent("payment_bank_qr_enabled", "true");
    }

    private void saveSettingIfAbsent(String key, String value) {
        if (!appSettingRepository.existsById(key)) {
            appSettingRepository.save(new AppSetting(key, value));
        }
    }

    private void seedVietnamDivisions() {
        if (provinceRepository.count() > 0) return;

        // Genuine Vietnam Provinces / Cities (2-tier model: Province/City -> Ward/Commune)
        seedProvince("79", "TP. Hồ Chí Minh", "SOUTH_HUB", 10.7769, 106.7009, 0, true);
        seedWard("79_01", "79", "Phường Bến Nghé", "Phường", 10.7798, 106.7019);
        seedWard("79_02", "79", "Phường Bến Thành", "Phường", 10.7725, 106.6980);
        seedWard("79_03", "79", "Phường Tân Định", "Phường", 10.7905, 106.6887);
        seedWard("79_04", "79", "Phường Võ Thị Sáu", "Phường", 10.7834, 106.6873);
        seedWard("79_05", "79", "Phường Thảo Điền", "Phường", 10.8025, 106.7336);
        seedWard("79_06", "79", "Phường Phú Mỹ Hưng (Tân Phú)", "Phường", 10.7294, 106.7219);
        seedWard("79_07", "79", "Phường Linh Xuân", "Phường", 10.8732, 106.7689);

        seedProvince("01", "Thành phố Hà Nội", "NORTH_HUB", 21.0285, 105.8542, 15000, true);
        seedWard("01_01", "01", "Phường Hàng Bài", "Phường", 21.0243, 105.8535);
        seedWard("01_02", "01", "Phường Tràng Tiền", "Phường", 21.0248, 105.8576);
        seedWard("01_03", "01", "Phường Điện Biên", "Phường", 21.0322, 105.8404);
        seedWard("01_04", "01", "Phường Láng Hạ", "Phường", 21.0158, 105.8141);
        seedWard("01_05", "01", "Phường Dịch Vọng", "Phường", 21.0338, 105.7901);
        seedWard("01_06", "01", "Phường Thụy Khuê", "Phường", 21.0442, 105.8260);
        seedWard("01_07", "01", "Phường Nguyễn Trãi", "Phường", 20.9718, 105.7782);

        seedProvince("48", "Thành phố Đà Nẵng", "CENTRAL_HUB", 16.0544, 108.2022, 10000, true);
        seedWard("48_01", "48", "Phường Hải Châu", "Phường", 16.0694, 108.2226);
        seedWard("48_02", "48", "Phường Thạch Thang", "Phường", 16.0772, 108.2165);
        seedWard("48_03", "48", "Phường An Hải Bắc", "Phường", 16.0736, 108.2392);
        seedWard("48_04", "48", "Phường Mỹ An", "Phường", 16.0468, 108.2429);

        seedProvince("31", "Thành phố Hải Phòng", "NORTH_COAST", 20.8449, 106.6881, 15000, true);
        seedWard("31_01", "31", "Phường Hoàng Văn Thụ", "Phường", 20.8615, 106.6815);
        seedWard("31_02", "31", "Phường Máy Tơ", "Phường", 20.8648, 106.6970);
        seedWard("31_03", "31", "Phường Cát Dài", "Phường", 20.8548, 106.6749);

        seedProvince("92", "Thành phố Cần Thơ", "MEKONG_HUB", 10.0452, 105.7469, 5000, true);
        seedWard("92_01", "92", "Phường Tân An", "Phường", 10.0321, 105.7867);
        seedWard("92_02", "92", "Phường Xuân Khánh", "Phường", 10.0252, 105.7712);
        seedWard("92_03", "92", "Phường Hưng Phú", "Phường", 10.0175, 105.7885);

        seedProvince("46", "Thành phố Huế", "CENTRAL_REGION", 16.4637, 107.5909, 10000, true);
        seedWard("46_01", "46", "Phường Vĩnh Ninh", "Phường", 16.4586, 107.5855);
        seedWard("46_02", "46", "Phường Phú Hội", "Phường", 16.4660, 107.5964);

        seedProvince("56", "Tỉnh Khánh Hòa", "SOUTH_CENTRAL", 12.2388, 109.1967, 8000, true);
        seedWard("56_01", "56", "Phường Lộc Thọ", "Phường", 12.2391, 109.1945);
        seedWard("56_02", "56", "Phường Tân Lập", "Phường", 12.2444, 109.1886);

        seedProvince("75", "Tỉnh Đồng Nai", "SOUTHEAST", 10.9574, 106.8427, 0, true);
        seedWard("75_01", "75", "Phường Thống Nhất", "Phường", 10.9533, 106.8359);
        seedWard("75_02", "75", "Phường Tân Mai", "Phường", 10.9612, 106.8545);

        seedProvince("68", "Tỉnh Lâm Đồng", "HIGHLANDS", 11.9404, 108.4583, 12000, true);
        seedWard("68_01", "68", "Phường 1 - Đà Lạt", "Phường", 11.9420, 108.4383);
        seedWard("68_02", "68", "Phường 2 - Đà Lạt", "Phường", 11.9485, 108.4342);
    }

    private void seedProvince(String code, String name, String regionZone,
                              double lat, double lng, long surcharge, boolean active) {
        VnProvince p = new VnProvince();
        p.setCode(code);
        p.setName(name);
        p.setNormalizedName(VietnamGeoCatalogService.normalizeText(name));
        p.setRegionZone(regionZone);
        p.setCenterLat(BigDecimal.valueOf(lat));
        p.setCenterLng(BigDecimal.valueOf(lng));
        p.setSurcharge(BigDecimal.valueOf(surcharge));
        p.setActive(active);
        p.setDatasetVersion(VietnamGeoCatalogService.DATASET_VERSION);
        p.setDatasetSource(VietnamGeoCatalogService.DATASET_SOURCE);
        provinceRepository.save(p);
    }

    private void seedWard(String code, String provinceCode, String name, String unitType, double lat, double lng) {
        VnWard w = new VnWard();
        w.setCode(code);
        w.setProvinceCode(provinceCode);
        w.setName(name);
        w.setNormalizedName(VietnamGeoCatalogService.normalizeText(name));
        w.setUnitType(unitType);
        w.setCenterLat(BigDecimal.valueOf(lat));
        w.setCenterLng(BigDecimal.valueOf(lng));
        w.setActive(true);
        w.setDatasetVersion(VietnamGeoCatalogService.DATASET_VERSION);
        wardRepository.save(w);
    }

    private void seedCatalog() {
        ensureCategory("cat_prescription", "kinh-can", "Kính cận");
        ensureCategory("cat_bluelight", "kinh-chong-anh-sang-xanh", "Kính chống ánh sáng xanh");
        ensureCategory("cat_sunglasses", "kinh-ram", "Kính râm");
        ensureCategory("cat_fashion", "kinh-thoi-trang", "Kính thời trang");
        ensureCategory("cat_frames", "gong-kinh", "Gọng kính");
        ensureCategory("cat_lenses", "trong-kinh", "Tròng kính");
        ensureCategory("cat_accessories", "phu-kien", "Phụ kiện");
        if (brandRepository.count() == 0) {
            brandRepository.save(new Brand("brand_kyoto", "Kyoto Atelier", "Japan"));
            brandRepository.save(new Brand("brand_milano", "Milano Optical", "Italy"));
            brandRepository.save(new Brand("brand_nordic", "Nordic Optics", "Denmark"));
        }
        if (productRepository.count() > 0) return;

        seedProduct("P001", "EYE-TI-001", "Kyoto Titanium Round 01", "brand_kyoto", "cat_bluelight",
                1_250_000, 950_000, 10, 2, "Titanium", "Tròn", "Đen", "49-20-145", 12,
                "Gọng Beta-Titanium Nhật Bản siêu nhẹ 12g, tích hợp tròng lọc ánh sáng xanh cho làm việc máy tính và hỗ trợ cắt tròng cận.",
                List.of("Chống ánh sáng xanh", "Siêu nhẹ", "Chống trầy", "Hỗ trợ cắt tròng cận"),
                "/assets/images/product_titanium_round.jpg", true);

        seedProduct("P002", "EYE-TI-002", "Kyoto Minimalist Obsidian", "brand_kyoto", "cat_prescription",
                980_000, 750_000, 14, 0, "Titanium", "Tròn", "Đen", "48-19-142", 11,
                "Kính gọng tròn tối giản chất liệu Titanium nguyên khối dưới 1 triệu, phù hợp làm việc máy tính và đeo cận hằng ngày.",
                List.of("Siêu nhẹ", "Chống ánh sáng xanh", "Bền", "Hỗ trợ cắt tròng cận"),
                "/assets/images/product_titanium_round.jpg", false);

        seedProduct("P003", "EYE-AC-003", "Milano Acetate Square", "brand_milano", "cat_prescription",
                1_850_000, 1_450_000, 18, 0, "Nhựa", "Vuông", "Nâu", "52-18-145", 22,
                "Acetate Ý thủ công dáng gọng vuông cân đối cho khuôn mặt tròn, độ bền cao và hỗ trợ lắp tròng cận theo đơn.",
                List.of("Chống trầy", "Bền", "Hỗ trợ cắt tròng cận"),
                "/assets/images/product_acetate_square.jpg", true);

        seedProduct("P004", "EYE-SUN-004", "Milano Polarized Aviator", "brand_milano", "cat_sunglasses",
                2_400_000, 1_890_000, 9, 0, "Kim loại", "Aviator", "Vàng", "56-16-145", 19,
                "Kính râm phi công chống tia UV400 và phân cực Polarized chống chói hiệu quả khi lái xe và đi nắng.",
                List.of("UV400", "Polarized chống chói", "Chống trầy"),
                "/assets/images/product_aviator_sun.jpg", true);

        seedProduct("P005", "EYE-FA-005", "Nordic Champagne Cat-Eye", "brand_nordic", "cat_fashion",
                1_100_000, 890_000, 15, 0, "Titanium", "Oval", "Vàng", "51-17-140", 14,
                "Thiết kế gọng thanh mảnh sang trọng màu champagne, siêu nhẹ 14g cho phong cách công sở và máy tính.",
                List.of("Siêu nhẹ", "Chống ánh sáng xanh", "Thời trang"),
                "/assets/images/product_cat_eye_pearl.jpg", false);
    }

    private void seedProduct(
            String id, String sku, String name, String brandId, String categoryId,
            long origPrice, long salePrice, int stockOnHand, int reserved,
            String material, String frameStyle, String color, String frameSize, int weightGrams,
            String desc, List<String> features, String imageUrl, boolean activePromoToday
    ) {
        Product p = new Product();
        p.setId(id);
        p.setSku(sku);
        p.setName(name);
        p.setBrandId(brandId);
        p.setCategoryId(categoryId);
        p.setOriginalPrice(BigDecimal.valueOf(origPrice));
        p.setSalePrice(BigDecimal.valueOf(salePrice));
        p.setDescription(desc);
        p.setMaterial(material);
        p.setFrameStyle(frameStyle);
        p.setColor(color);
        p.setFrameSize(frameSize);
        p.setWeightGrams(weightGrams);
        p.setLensType("Tròng quang học tiêu chuẩn EyeStore");
        p.setHighlightBadge(activePromoToday ? "Hot" : "New");
        p.setStatus(ProductStatus.ACTIVE);
        productRepository.save(p);

        Inventory inv = new Inventory();
        inv.setProductId(id);
        inv.setStockOnHand(stockOnHand);
        inv.setReservedQuantity(reserved);
        inventoryRepository.save(inv);

        imageRepository.save(new ProductImage(UUID.randomUUID().toString(), id, imageUrl, 0));
        for (String f : features) {
            featureRepository.save(new ProductFeature(UUID.randomUUID().toString(), id, f));
        }
        if (activePromoToday) {
            Promotion pr = new Promotion();
            pr.setId("promo_" + id);
            pr.setProductId(id);
            pr.setTitle("Ưu đãi hôm nay");
            pr.setDiscountPercent(20);
            pr.setStartsAt(Instant.now().minus(1, ChronoUnit.HOURS));
            pr.setEndsAt(Instant.now().plus(23, ChronoUnit.HOURS));
            pr.setActive(true);
            promotionRepository.save(pr);
        }
    }

    private void ensureCategory(String id, String slug, String name) {
        if (categoryRepository.findById(id).isEmpty()
                && categoryRepository.findBySlugIgnoreCase(slug).isEmpty()) {
            categoryRepository.save(new Category(id, slug, name));
        }
    }
}
