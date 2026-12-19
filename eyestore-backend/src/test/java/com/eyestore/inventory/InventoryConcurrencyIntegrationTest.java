package com.eyestore.inventory;

import com.eyestore.common.BusinessException;
import com.eyestore.order.Order;
import com.eyestore.order.OrderService;
import com.eyestore.order.OrderStatus;
import com.eyestore.order.dto.OrderDtos.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class InventoryConcurrencyIntegrationTest {

    @Autowired
    private OrderService orderService;
    @Autowired
    private InventoryService inventoryService;
    @Autowired
    private InventoryRepository inventoryRepository;

    private CreateOrderRequest orderRequest(String productId, int qty, String idemKey) {
        return new CreateOrderRequest(
                List.of(new OrderItemInput(productId, qty, "Standard", null)),
                new ShippingAddressInput(
                        "Lê Hoàng Nam", "0901000003", "customer@eyestore.local",
                        "Vietnam", "TP. Hồ Chí Minh", "Quận 1", "Bến Nghé",
                        "42 Lê Lợi", 10.7756, 106.7004, null, false
                ),
                "VISA_SANDBOX",
                idemKey,
                false
        );
    }

    @Test
    void stock10Reserved2Allows8Rejects9AndPreventsConcurrentOversell() throws Exception {
        // Seeded P001: stock_on_hand = 10, reserved_quantity = 2, available = 8
        Inventory initial = inventoryRepository.findById("P001").orElseThrow();
        assertEquals(8, initial.getAvailableQuantity());

        // STOCK-03: Requesting 9 fails with OUT_OF_STOCK
        assertThrows(BusinessException.class,
                () -> orderService.createOrder("user_customer_default", orderRequest("P001", 9, "idem_9"), null));

        // STOCK-06: Seller cannot reduce stock_on_hand below reserved_quantity
        assertThrows(BusinessException.class,
                () -> inventoryService.adjustStock("P001", 1, "Kiểm kê giảm sai", "user_seller_default", "SELLER"));

        // STOCK-11: Duplicate idempotency key creates exactly one order
        Order first = orderService.createOrder("user_customer_default", orderRequest("P001", 3, "idem_dup_1"), null);
        Order dup = orderService.createOrder("user_customer_default", orderRequest("P001", 3, "idem_dup_1"), null);
        assertEquals(first.getId(), dup.getId());
        assertEquals(5, inventoryRepository.findById("P001").orElseThrow().getAvailableQuantity());

        // STOCK-10: Two concurrent orders of 4 + 4 when only 5 available -> only 1 succeeds
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch gate = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                gate.await();
                try {
                    orderService.createOrder("user_customer_default",
                            orderRequest("P001", 4, "idem_race_" + idx), null);
                    return true;
                } catch (Exception ex) {
                    return false;
                }
            }));
        }
        gate.countDown();
        int successes = 0;
        for (Future<Boolean> f : futures) {
            if (f.get(10, TimeUnit.SECONDS)) successes++;
        }
        pool.shutdown();
        assertEquals(1, successes, "Only one concurrent request may succeed");
        assertEquals(1, inventoryRepository.findById("P001").orElseThrow().getAvailableQuantity());

        // STOCK-07: Rejecting order releases reserved stock
        Order rejected = orderService.rejectOrder(first.getId(), "Hết mẫu tròng theo yêu cầu",
                "user_seller_default", "SELLER");
        assertEquals(OrderStatus.REJECTED, rejected.getOrderStatus());
        assertEquals(4, inventoryRepository.findById("P001").orElseThrow().getAvailableQuantity());
    }
}
