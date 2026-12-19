package com.eyestore.product;

import com.eyestore.auth.AuthService;
import com.eyestore.auth.dto.AuthDtos.LoginRequest;
import com.eyestore.common.BusinessException;
import com.eyestore.product.dto.ProductDtos.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductAndClassificationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AuthService authService;
    @Autowired
    private ProductService productService;
    @Autowired
    private ProductClassificationService classificationService;

    @Test
    void validatesProductFkSkuPricingAndSyncsInventoryOnUpdate() {
        // Non-existent categoryId must fail with 400 VALIDATION_ERROR instead of SQL 500
        assertThrows(BusinessException.class, () -> productService.createProduct(
                new UpsertProductRequest(
                        "Test Glasses", "SKU-BAD-CAT", "brand_kyoto", "cat_not_exist",
                        BigDecimal.valueOf(1000000), BigDecimal.valueOf(800000), 5,
                        "Mô tả hợp lệ", "Titanium", "Tròn", "Đen", "50-19-145", 14,
                        "Tròng quang học", "ACTIVE", null, "VND",
                        List.of("Siêu nhẹ"), List.of("/assets/images/product_titanium_round.jpg")
                ),
                "user_seller_default", "SELLER"
        ));

        // salePrice > originalPrice must fail
        assertThrows(BusinessException.class, () -> productService.createProduct(
                new UpsertProductRequest(
                        "Test Glasses", "SKU-BAD-PRICE", "brand_kyoto", "cat_prescription",
                        BigDecimal.valueOf(500000), BigDecimal.valueOf(800000), 5,
                        "Mô tả hợp lệ", "Titanium", "Tròn", "Đen", "50-19-145", 14,
                        "Tròng quang học", "ACTIVE", null, "VND",
                        List.of("Siêu nhẹ"), List.of("/assets/images/product_titanium_round.jpg")
                ),
                "user_seller_default", "SELLER"
        ));

        // Valid create + update + reload
        ProductView created = productService.createProduct(
                new UpsertProductRequest(
                        "Kyoto Titanium Pro", "SKU-KYOTO-NEW-01", "brand_kyoto", "cat_bluelight",
                        BigDecimal.valueOf(2000000), BigDecimal.valueOf(1500000), 12,
                        "Kính lọc ánh sáng xanh titanium siêu nhẹ", "Titanium", "Tròn", "Đen", "50-19-145", 12,
                        "Tròng lọc ánh sáng xanh", "ACTIVE", "Hot", "VND",
                        List.of("Siêu nhẹ", "Chống ánh sáng xanh"),
                        List.of("/assets/images/product_titanium_round.jpg")
                ),
                "user_seller_default", "SELLER"
        );
        assertEquals(25, created.discountPercent());
        assertEquals(12, created.availableQuantity());

        ProductView updated = productService.updateProduct(
                created.id(),
                new UpsertProductRequest(
                        "Kyoto Titanium Pro V2", "SKU-KYOTO-NEW-01", "brand_kyoto", "cat_bluelight",
                        BigDecimal.valueOf(2000000), BigDecimal.valueOf(1600000), 20,
                        "Cập nhật tồn kho 20", "Titanium", "Vuông", "Bạc", "52-18-145", 13,
                        "Tròng lọc ánh sáng xanh", "ACTIVE", "Cao cấp", "VND",
                        List.of("Siêu nhẹ"),
                        List.of("/assets/images/product_titanium_round.jpg")
                ),
                "user_seller_default", "SELLER"
        );
        assertEquals("Kyoto Titanium Pro V2", updated.name());
        assertEquals(20, updated.stockOnHand());
        assertEquals(20, updated.availableQuantity());
    }

    @Test
    void classifiesProductsDeterministicallyAndEnforcesAdminCatalogPermissions() throws Exception {
        ProductClassificationSuggestion blueLight = classificationService.classify(
                new ClassifyProductRequest(
                        "Kyoto Atelier Gọng Tròn Chống Ánh Sáng Xanh",
                        "Bảo vệ mắt khi dùng máy tính, chất liệu titanium siêu nhẹ màu đen",
                        null, null, null, null,
                        BigDecimal.valueOf(2000000), BigDecimal.valueOf(1500000), null
                )
        );
        assertEquals("cat_bluelight", blueLight.suggestedCategoryId());
        assertEquals("brand_kyoto", blueLight.suggestedBrandId());
        assertEquals("Titanium", blueLight.suggestedMaterial());
        assertEquals("Cao cấp", blueLight.suggestedPriceSegment());
        assertFalse(blueLight.needsManualReview());

        ProductClassificationSuggestion vague = classificationService.classify(
                new ClassifyProductRequest("Sản phẩm ABC", "Mẫu mới", null, null, null, null, null, null, null)
        );
        assertTrue(vague.needsManualReview());

        // Seller cannot create Category (SUPER_ADMIN only -> 403), Super Admin succeeds (201)
        String sellerToken = authService.login(new LoginRequest("seller@eyestore.local", "Seller@123456"))
                .accessToken();
        String adminToken = authService.login(new LoginRequest("admin@eyestore.local", "Admin@123456"))
                .accessToken();

        mockMvc.perform(post("/api/categories")
                        .header("Authorization", "Bearer " + sellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slug\":\"kids-glasses\",\"name\":\"Kính trẻ em\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/categories")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slug\":\"kids-glasses\",\"name\":\"Kính trẻ em\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void sellerCanUploadProductImageAndServePublicly() throws Exception {
        String customerToken = authService.login(new LoginRequest("customer@eyestore.local", "Customer@123456"))
                .accessToken();
        String sellerToken = authService.login(new LoginRequest("seller@eyestore.local", "Seller@123456"))
                .accessToken();

        MockMultipartFile validImage = new MockMultipartFile(
                "file", "frame.png", "image/png", new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 1, 2, 3}
        );
        MockMultipartFile invalidFile = new MockMultipartFile(
                "file", "payload.txt", "text/plain", "not-an-image".getBytes()
        );

        mockMvc.perform(multipart("/api/products/upload-image").file(validImage)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(multipart("/api/products/upload-image").file(invalidFile)
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isBadRequest());

        MvcResult uploadRes = mockMvc.perform(multipart("/api/products/upload-image").file(validImage)
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.url").isNotEmpty())
                .andReturn();

        String body = uploadRes.getResponse().getContentAsString();
        String url = body.split("\"url\":\"")[1].split("\"")[0];
        assertTrue(url.startsWith("/uploads/products/"));

        mockMvc.perform(get(url)).andExpect(status().isOk());
    }
}
