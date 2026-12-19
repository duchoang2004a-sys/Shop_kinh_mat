package com.eyestore.upgrade;

import com.eyestore.auth.AuthService;
import com.eyestore.auth.dto.AuthDtos.LoginRequest;
import com.eyestore.common.BusinessException;
import com.eyestore.notification.Notification;
import com.eyestore.notification.NotificationRepository;
import com.eyestore.notification.NotificationService;
import com.eyestore.role.UserRoleRepository;
import com.eyestore.user.UserService;
import com.eyestore.user.UserStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UpgradeFeaturesIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AuthService authService;
    @Autowired private NotificationService notificationService;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private UserService userService;
    @Autowired private UserRoleRepository userRoleRepository;

    @Test
    void searchUnaccentedFiltersSuggestionsAndBestsellerSort() throws Exception {
        // 1. Unaccented Vietnamese search finds seeded titanium/cat-eye products
        MvcResult searchRes = mockMvc.perform(get("/api/products")
                        .param("q", "titan")
                        .param("sort", "bestseller")
                        .param("page", "1")
                        .param("pageSize", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items").isArray())
                .andReturn();
        JsonNode items = objectMapper.readTree(searchRes.getResponse().getContentAsString())
                .path("data").path("items");
        assertTrue(items.size() > 0, "Expected seeded products matching 'titan'");

        // 2. Suggestions endpoint returns concise autocomplete suggestions
        mockMvc.perform(get("/api/products/suggestions").param("q", "nordic"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray());

        // 3. Price range + inStockOnly filters work cleanly
        mockMvc.perform(get("/api/products")
                        .param("minPrice", "500000")
                        .param("maxPrice", "5000000")
                        .param("inStockOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void favoritesCrudDuplicateGuardAndAuthEnforcement() throws Exception {
        // Unauthenticated blocked
        mockMvc.perform(get("/api/favorites"))
                .andExpect(status().isUnauthorized());

        String customerToken = authService.login(
                new LoginRequest("customer@eyestore.local", "Customer@123456")).accessToken();

        // Add P001 to favorites
        mockMvc.perform(post("/api/favorites/P001")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // Duplicate add is idempotent without error or duplicate row
        MvcResult dupRes = mockMvc.perform(post("/api/favorites/P001")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode favList = objectMapper.readTree(dupRes.getResponse().getContentAsString()).path("data");
        long p001Count = 0;
        for (JsonNode n : favList) {
            if ("P001".equals(n.path("id").asText())) p001Count++;
        }
        assertEquals(1, p001Count, "Favorite entry must not duplicate");

        // Non-existent product fails cleanly
        mockMvc.perform(post("/api/favorites/NON_EXISTENT_999")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isNotFound());

        // Remove favorite
        mockMvc.perform(delete("/api/favorites/P001")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void notificationsDeduplicateUnreadCountAndMarkRead() throws Exception {
        String customerToken = authService.login(
                new LoginRequest("customer@eyestore.local", "Customer@123456")).accessToken();

        notificationService.send("user_customer_default",
                "Đơn đã duyệt", "Đơn #EYE-TEST sẵn sàng thanh toán",
                "ORDER_APPROVED", "ord_dedup_test_1");
        // Exact duplicate for same order/title/body must be ignored
        notificationService.send("user_customer_default",
                "Đơn đã duyệt", "Đơn #EYE-TEST sẵn sàng thanh toán",
                "ORDER_APPROVED", "ord_dedup_test_1");

        long matching = notificationRepository.findTop30ByUserIdOrderByCreatedAtDesc("user_customer_default")
                .stream()
                .filter(n -> "ord_dedup_test_1".equals(n.getRelatedOrderId()))
                .count();
        assertEquals(1, matching, "Duplicate notification for same event must be deduplicated");

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").isNumber());

        Notification target = notificationRepository.findTop30ByUserIdOrderByCreatedAtDesc("user_customer_default")
                .stream()
                .filter(n -> "ord_dedup_test_1".equals(n.getRelatedOrderId()))
                .findFirst().orElseThrow();

        mockMvc.perform(patch("/api/notifications/" + target.getId() + "/read")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.read").value(true));

        mockMvc.perform(patch("/api/notifications/read-all")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(0));
    }

    @Test
    void adminUserSearchDetailEditAndLastAdminProtection() throws Exception {
        String adminToken = authService.login(
                new LoginRequest("admin@eyestore.local", "Admin@123456")).accessToken();

        // Filter by role=SELLER
        mockMvc.perform(get("/api/users")
                        .param("role", "SELLER")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].roles").isArray());

        // Safe UserDetail endpoint must NOT serialize passwordHash
        MvcResult detailRes = mockMvc.perform(get("/api/users/user_seller_default")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("seller@eyestore.local"))
                .andReturn();
        String body = detailRes.getResponse().getContentAsString();
        assertFalse(body.contains("passwordHash"), "Password hash must never be exposed in user detail");

        // Self-lock prevention
        mockMvc.perform(patch("/api/users/user_super_admin/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"LOCKED\"}"))
                .andExpect(status().isBadRequest());

        // Last active SUPER_ADMIN role revocation blocked at service level
        assertThrows(BusinessException.class, () -> userService.revokeRole(
                "user_super_admin", "SUPER_ADMIN", "user_super_admin", "SUPER_ADMIN"));

        // Last active SUPER_ADMIN lock blocked even by another actor ID
        assertThrows(BusinessException.class, () -> userService.updateStatus(
                "user_super_admin", UserStatus.LOCKED, "user_other_actor", "SUPER_ADMIN"));

        // Admin updates seller fullName & phone cleanly, then restores original
        mockMvc.perform(put("/api/users/user_seller_default")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Trần Thảo Vy Updated\",\"phone\":\"0901000099\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Trần Thảo Vy Updated"));

        userService.updateUserInfo("user_seller_default", "Trần Thảo Vy", "0901000002",
                "user_super_admin", "SUPER_ADMIN");
    }

    @Test
    void analyticsEndpointEnforcesStaffRbacAndReturnsChartDatasets() throws Exception {
        String customerToken = authService.login(
                new LoginRequest("customer@eyestore.local", "Customer@123456")).accessToken();
        String sellerToken = authService.login(
                new LoginRequest("seller@eyestore.local", "Seller@123456")).accessToken();
        String adminToken = authService.login(
                new LoginRequest("admin@eyestore.local", "Admin@123456")).accessToken();

        // Customer blocked (403 Forbidden)
        mockMvc.perform(get("/api/admin/analytics").param("days", "7")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        // Seller allowed
        mockMvc.perform(get("/api/admin/analytics").param("days", "7")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.revenueSeries").isArray())
                .andExpect(jsonPath("$.data.revenueSeries.length()").value(7))
                .andExpect(jsonPath("$.data.ordersByStatus").isArray())
                .andExpect(jsonPath("$.data.topProducts").isArray());

        // Super Admin allowed with 14 days
        mockMvc.perform(get("/api/admin/analytics").param("days", "14")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.periodDays").value(14))
                .andExpect(jsonPath("$.data.revenueSeries.length()").value(14));
    }
}
