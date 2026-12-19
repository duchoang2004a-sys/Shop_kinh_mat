package com.eyestore.order;

import com.eyestore.common.BusinessException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrderStateMachineTest {
    private final OrderStateMachine stateMachine = new OrderStateMachine();

    @Test
    void allowsValidOrderLifecycleTransitions() {
        assertDoesNotThrow(() -> {
            stateMachine.assertTransition(OrderStatus.PENDING_APPROVAL, OrderStatus.APPROVED_AWAITING_PAYMENT);
            stateMachine.assertTransition(OrderStatus.APPROVED_AWAITING_PAYMENT, OrderStatus.PAID);
            stateMachine.assertTransition(OrderStatus.PAID, OrderStatus.PROCESSING);
            stateMachine.assertTransition(OrderStatus.PROCESSING, OrderStatus.SHIPPING);
            stateMachine.assertTransition(OrderStatus.SHIPPING, OrderStatus.DELIVERED);
        });
    }

    @Test
    void rejectsIllegalStateTransitions() {
        assertThrows(BusinessException.class,
                () -> stateMachine.assertTransition(OrderStatus.PENDING_APPROVAL, OrderStatus.DELIVERED));
        assertThrows(BusinessException.class,
                () -> stateMachine.assertTransition(OrderStatus.REJECTED, OrderStatus.APPROVED_AWAITING_PAYMENT));
    }
}
