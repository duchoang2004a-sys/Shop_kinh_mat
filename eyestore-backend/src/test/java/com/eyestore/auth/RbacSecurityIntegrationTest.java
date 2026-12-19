package com.eyestore.auth;

import com.eyestore.user.UserService;
import com.eyestore.user.UserStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RbacSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AuthService authService;
    @Autowired
    private UserService userService;

    @Test
    void enforcesRbacAndRevokesActiveRoleImmediately() throws Exception {
        String customerToken = authService.login(
                new com.eyestore.auth.dto.AuthDtos.LoginRequest("customer@eyestore.local", "Customer@123456"))
                .accessToken();
        String sellerToken = authService.login(
                new com.eyestore.auth.dto.AuthDtos.LoginRequest("seller@eyestore.local", "Seller@123456"))
                .accessToken();

        // RBAC-03: Customer calling Admin endpoint receives HTTP 403
        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        // RBAC-04: Seller attempting to grant SUPER_ADMIN receives HTTP 403
        mockMvc.perform(post("/api/users/user_customer_default/roles")
                        .header("Authorization", "Bearer " + sellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"SUPER_ADMIN\"}"))
                .andExpect(status().isForbidden());

        // RBAC-02 / RBAC-05: Revoked role fails immediately even with existing valid JWT
        userService.grantRole("user_customer_default", "SELLER", "user_super_admin", "SUPER_ADMIN");
        mockMvc.perform(get("/api/inventory/movements").header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());

        userService.revokeRole("user_customer_default", "SELLER", "user_super_admin", "SUPER_ADMIN");
        mockMvc.perform(get("/api/inventory/movements").header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void lockedAccountLoginReturnsAccountLockedWithAdminHotline() throws Exception {
        userService.updateStatus("user_customer_default", UserStatus.LOCKED, "user_super_admin", "SUPER_ADMIN");
        try {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"identifier\":\"customer@eyestore.local\",\"password\":\"Customer@123456\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.errorCode").value("ACCOUNT_LOCKED"))
                    .andExpect(jsonPath("$.message", containsString("0901000001")))
                    .andExpect(jsonPath("$.data.hotline").value("0901000001"));
        } finally {
            userService.updateStatus("user_customer_default", UserStatus.ACTIVE, "user_super_admin", "SUPER_ADMIN");
        }
    }
}
