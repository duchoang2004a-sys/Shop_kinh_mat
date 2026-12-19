package com.eyestore.order;

import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

@Component
public class OrderStateMachine {
    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
            OrderStatus.PENDING_APPROVAL, Set.of(
                    OrderStatus.APPROVED_AWAITING_PAYMENT,
                    OrderStatus.REJECTED,
                    OrderStatus.CANCELLED,
                    OrderStatus.EXPIRED
            ),
            OrderStatus.APPROVED_AWAITING_PAYMENT, Set.of(
                    OrderStatus.PAYMENT_PROCESSING,
                    OrderStatus.PAID,
                    OrderStatus.PROCESSING,
                    OrderStatus.CANCELLED,
                    OrderStatus.EXPIRED
            ),
            OrderStatus.PAYMENT_PROCESSING, Set.of(
                    OrderStatus.PAID,
                    OrderStatus.APPROVED_AWAITING_PAYMENT,
                    OrderStatus.CANCELLED
            ),
            OrderStatus.PAID, Set.of(OrderStatus.PROCESSING),
            OrderStatus.PROCESSING, Set.of(OrderStatus.SHIPPING),
            OrderStatus.SHIPPING, Set.of(OrderStatus.DELIVERED),
            OrderStatus.DELIVERED, Set.of(),
            OrderStatus.REJECTED, Set.of(),
            OrderStatus.CANCELLED, Set.of(),
            OrderStatus.EXPIRED, Set.of()
    );

    public void assertTransition(OrderStatus from, OrderStatus to) {
        if (!ALLOWED.getOrDefault(from, Set.of()).contains(to)) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.INVALID_STATE_TRANSITION,
                    "Không thể chuyển trạng thái đơn hàng từ " + from + " sang " + to + ".");
        }
    }
}
