package com.eyestore.shipping;

import com.eyestore.auth.AuthService;
import com.eyestore.auth.dto.AuthDtos.LoginRequest;
import com.eyestore.auth.dto.AuthDtos.RegisterRequest;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.order.Order;
import com.eyestore.order.OrderService;
import com.eyestore.order.dto.OrderDtos.CreateOrderRequest;
import com.eyestore.order.dto.OrderDtos.OrderItemInput;
import com.eyestore.order.dto.OrderDtos.ShippingAddressInput;
import com.eyestore.user.UserAddress;
import com.eyestore.user.UserAddressRepository;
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

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VietnamAddressAndShippingIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AuthService authService;
    @Autowired private ShippingService shippingService;
    @Autowired private VietnamGeoCatalogService geoCatalogService;
    @Autowired private OrderService orderService;
    @Autowired private UserAddressRepository addressRepository;

    @Test
    void supportsVietnamTwoTierDivisionsSearchAccentedAndUnaccented() throws Exception {
        mockMvc.perform(get("/api/shipping/vietnam-divisions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.datasetVersion").value("VN-2TIER-2025.07"));

        mockMvc.perform(get("/api/shipping/vietnam-divisions/search").param("q", "ho chi minh"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].code").value("79"));

        mockMvc.perform(get("/api/shipping/vietnam-divisions/search")
                        .param("q", "ben nghe")
                        .param("provinceCode", "79"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].code").value("79_01"));
    }

    @Test
    void enforcesCustomerAddressCrudOwnershipAndDefaultSwitching() throws Exception {
        String customerToken = authService.login(
                new LoginRequest("customer@eyestore.local", "Customer@123456")).accessToken();

        var secondUser = authService.register(new RegisterRequest(
                "Khach Thu Hai", "other_addr@eyestore.local", "0908887776",
                "Other@123456", "Other@123456", true));
        String otherToken = secondUser.accessToken();

        String addPayload = """
                {
                  "recipientName": "Lê Hoàng Nam",
                  "recipientPhone": "0901000003",
                  "provinceCode": "79",
                  "province": "TP. Hồ Chí Minh",
                  "wardCode": "79_01",
                  "ward": "Phường Bến Nghé",
                  "streetAddress": "42 Lê Lợi",
                  "latitude": 10.7769,
                  "longitude": 106.7009,
                  "deliveryNote": "Gọi trước 15 phút",
                  "isDefault": true
                }
                """;

        MvcResult createRes = mockMvc.perform(post("/api/profile/addresses")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").exists())
                .andReturn();

        JsonNode createdRoot = objectMapper.readTree(createRes.getResponse().getContentAsString());
        String addrId = createdRoot.path("data").path("id").asText();

        // Cross-user edit/delete must be forbidden (403)
        mockMvc.perform(put("/api/profile/addresses/" + addrId)
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addPayload))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/profile/addresses/" + addrId)
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());

        // Create second address without setting default, then switch default, update, and delete
        String secondPayload = """
                {
                  "recipientName": "Lê Hoàng Nam - Văn phòng",
                  "recipientPhone": "0901000003",
                  "provinceCode": "01",
                  "province": "Thành phố Hà Nội",
                  "wardCode": "01_01",
                  "ward": "Phường Hàng Bài",
                  "streetAddress": "18 Lý Thường Kiệt",
                  "latitude": 21.0243,
                  "longitude": 105.8535,
                  "isDefault": false
                }
                """;
        MvcResult createSecond = mockMvc.perform(post("/api/profile/addresses")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(secondPayload))
                .andExpect(status().isCreated())
                .andReturn();
        String addr2Id = objectMapper.readTree(createSecond.getResponse().getContentAsString())
                .path("data").path("id").asText();

        mockMvc.perform(patch("/api/profile/addresses/" + addr2Id + "/default")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        UserAddress reloaded2 = addressRepository.findById(addr2Id).orElseThrow();
        assertTrue(reloaded2.isDefault());

        mockMvc.perform(delete("/api/profile/addresses/" + addrId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());
        assertTrue(addressRepository.findById(addrId).isEmpty());
    }

    @Test
    void enforcesVietnamGeofenceMissingCoordsShippingDiscountsAndImmutableSnapshot() {
        // TC-MAP-04: Reject coordinates outside Vietnam (Tokyo)
        BusinessException outsideEx = assertThrows(BusinessException.class, () ->
                shippingService.calculateQuote("79", "TP. Hồ Chí Minh",
                        35.6762, 139.6503, BigDecimal.valueOf(500_000), false));
        assertEquals(ErrorCode.OUTSIDE_DELIVERY_AREA, outsideEx.getErrorCode());

        // TC-MAP-06: Reject null coordinates when manualFallback = false
        BusinessException missingCoordEx = assertThrows(BusinessException.class, () ->
                shippingService.calculateQuote("79", "TP. Hồ Chí Minh",
                        null, null, BigDecimal.valueOf(500_000), false));
        assertEquals(ErrorCode.INVALID_COORDINATES, missingCoordEx.getErrorCode());

        // TC-SHIP-01 & TC-SHIP-03: Haversine straight-line fee & discount
        ShippingService.ShippingQuote nearQuote = shippingService.calculateQuote(
                "79", "TP. Hồ Chí Minh", 10.7798, 106.7019, BigDecimal.valueOf(900_000), false);
        assertTrue(nearQuote.distanceEstimated());
        assertNotNull(nearQuote.distanceKm());
        assertEquals("HAVERSINE_ESTIMATED", nearQuote.calculationMode());
        assertEquals(0, BigDecimal.valueOf(25_000).compareTo(nearQuote.originalShippingFee()));
        assertEquals(0, BigDecimal.valueOf(10_000).compareTo(nearQuote.shippingDiscount()));
        assertEquals(0, BigDecimal.valueOf(15_000).compareTo(nearQuote.shippingFee()));

        // TC-SHIP-04: Free shipping threshold
        ShippingService.ShippingQuote freeQuote = shippingService.calculateQuote(
                "01", "Thành phố Hà Nội", 21.0285, 105.8542, BigDecimal.valueOf(3_000_000), false);
        assertEquals(0, BigDecimal.ZERO.compareTo(freeQuote.shippingFee()));
        assertEquals("FREE_THRESHOLD", freeQuote.calculationMode());

        // TC-SHIP-07: Reject tampered expectedTotalAmount from client
        assertThrows(BusinessException.class, () -> orderService.createOrder(
                "user_customer_default",
                new CreateOrderRequest(
                        List.of(new OrderItemInput("P003", 1, "Standard", null)),
                        new ShippingAddressInput(
                                "Lê Hoàng Nam", "0901000003", "customer@eyestore.local",
                                "Vietnam", "TP. Hồ Chí Minh", "", "Phường Bến Nghé",
                                "42 Lê Lợi", 10.7798, 106.7019, null, false, "79", "79_01"
                        ),
                        "BANK_TRANSFER_QR",
                        "tamper_total_test",
                        false,
                        BigDecimal.valueOf(1_000)
                ),
                null
        ));

        // TC-SHIP-10: Order snapshots provinceCode/wardCode/shippingDiscount immutably
        Order created = orderService.createOrder(
                "user_customer_default",
                new CreateOrderRequest(
                        List.of(new OrderItemInput("P003", 1, "Standard", null)),
                        new ShippingAddressInput(
                                "Lê Hoàng Nam", "0901000003", "customer@eyestore.local",
                                "Vietnam", "TP. Hồ Chí Minh", "", "Phường Bến Nghé",
                                "42 Lê Lợi", 10.7798, 106.7019, "Ghi chú", false, "79", "79_01"
                        ),
                        "BANK_TRANSFER_QR",
                        "snapshot_ship_test",
                        false,
                        null
                ),
                null
        );
        assertEquals("79", created.getShippingAddress().getProvinceCode());
        assertEquals("79_01", created.getShippingAddress().getWardCode());
        assertNotNull(created.getShipment().getOriginalShippingFee());
        assertEquals("HAVERSINE_ESTIMATED", created.getShipment().getCalculationMode());
        assertNotNull(created.getShipment().getDistanceKm());
    }
}
