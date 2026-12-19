package com.eyestore;

import com.eyestore.data.model.OrderDto;
import com.eyestore.domain.rules.OrderFlowRules;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

public class OrderFlowRulesTest {

    @Test
    public void paymentIsOnlyAllowedWhenApprovedAwaitingPayment() {
        assertFalse(OrderFlowRules.canCustomerPay("PENDING_APPROVAL"));
        assertTrue(OrderFlowRules.canCustomerPay("APPROVED_AWAITING_PAYMENT"));
        assertFalse(OrderFlowRules.canCustomerPay("PAID"));
        assertFalse(OrderFlowRules.canCustomerPay("REJECTED"));
        assertFalse(OrderFlowRules.canCustomerPay("CANCELLED"));
    }

    @Test
    public void normalizesGooglePayVietQrAndChecksConfirmedPaymentStatuses() {
        assertEquals("GOOGLE_PAY_TEST", OrderFlowRules.normalizePaymentProvider("GOOGLE_PAY"));
        assertEquals("VISA_SANDBOX", OrderFlowRules.normalizePaymentProvider("VISA"));
        assertEquals("BANK_TRANSFER_QR", OrderFlowRules.normalizePaymentProvider("vietqr"));
        assertEquals("COD", OrderFlowRules.normalizePaymentProvider(null));

        assertTrue(OrderFlowRules.isPaymentConfirmed("PAID"));
        assertTrue(OrderFlowRules.isPaymentConfirmed("AUTHORIZED"));
        assertFalse(OrderFlowRules.isPaymentConfirmed("SUCCEEDED"));
        assertFalse(OrderFlowRules.isPaymentConfirmed("PENDING"));
        assertFalse(OrderFlowRules.isPaymentConfirmed("FAILED"));
    }

    @Test
    public void filtersOrdersAcrossAllTenCustomerFilterKeys() {
        OrderDto o1 = order("PENDING_APPROVAL", "UNPAID");
        OrderDto o2 = order("APPROVED_AWAITING_PAYMENT", "UNPAID");
        OrderDto o3 = order("PAID", "PAID");
        OrderDto o4 = order("PROCESSING", "AUTHORIZED");
        OrderDto o5 = order("SHIPPING", "PAID");
        OrderDto o6 = order("DELIVERED", "PAID");
        OrderDto o7 = order("REJECTED", "UNPAID");
        OrderDto o8 = order("CANCELLED", "UNPAID");

        List<OrderDto> all = List.of(o1, o2, o3, o4, o5, o6, o7, o8);
        assertEquals(8, OrderFlowRules.filterOrders(all, "ALL").size());
        assertEquals(1, OrderFlowRules.filterOrders(all, "PENDING_APPROVAL").size());
        assertEquals(5, OrderFlowRules.filterOrders(all, "APPROVED_ALL").size());
        assertEquals(1, OrderFlowRules.filterOrders(all, "APPROVED_AWAITING_PAYMENT").size());
        assertEquals(3, OrderFlowRules.filterOrders(all, "PAID_ONLY").size());
        assertEquals(1, OrderFlowRules.filterOrders(all, "PROCESSING").size());
        assertEquals(1, OrderFlowRules.filterOrders(all, "SHIPPING").size());
        assertEquals(1, OrderFlowRules.filterOrders(all, "DELIVERED").size());
        assertEquals(1, OrderFlowRules.filterOrders(all, "REJECTED").size());
        assertEquals(1, OrderFlowRules.filterOrders(all, "CANCELLED").size());
        assertEquals(2, OrderFlowRules.filterOrders(all, "CLOSED").size());
        assertEquals("PROCESSING", OrderFlowRules.nextFulfillmentStatus("PAID"));
        assertEquals("SHIPPING", OrderFlowRules.nextFulfillmentStatus("PROCESSING"));
        assertEquals("DELIVERED", OrderFlowRules.nextFulfillmentStatus("SHIPPING"));
    }

    private OrderDto order(String orderStatus, String paymentStatus) {
        OrderDto o = new OrderDto();
        o.orderStatus = orderStatus;
        o.paymentStatus = paymentStatus;
        return o;
    }
}
