package com.conglapdev.fashionecommerce.order.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.conglapdev.fashionecommerce.shared.exception.AppException;
import org.junit.jupiter.api.Test;

class OrderStateMachineTest {
    private final OrderStateMachine stateMachine = new OrderStateMachine();

    @Test
    void customerCanCancelPendingOrConfirmedOrders() {
        assertThat(stateMachine.canCustomerCancel(OrderStatus.PENDING)).isTrue();
        assertThat(stateMachine.canCustomerCancel(OrderStatus.CONFIRMED)).isTrue();
    }

    @Test
    void customerCannotCancelAnOrderAfterProcessingStarts() {
        assertThatThrownBy(() -> stateMachine.requireCustomerCancellation(OrderStatus.PROCESSING))
                .isInstanceOf(AppException.class)
                .extracting(exception -> ((AppException) exception).code())
                .isEqualTo("INVALID_STATUS_TRANSITION");
    }

    @Test
    void paymentConfirmationIsIdempotent() {
        assertThat(stateMachine.paymentConfirmation(OrderStatus.PENDING))
                .isEqualTo(OrderStatus.CONFIRMED);
        assertThat(stateMachine.paymentConfirmation(OrderStatus.CONFIRMED))
                .isEqualTo(OrderStatus.CONFIRMED);
        assertThat(stateMachine.paymentConfirmation(OrderStatus.CANCELLED))
                .isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void adminCanAdvanceCoreFulfillmentFlow() {
        stateMachine.requireAdminTransition(OrderStatus.PENDING, OrderStatus.CONFIRMED);
        stateMachine.requireAdminTransition(OrderStatus.CONFIRMED, OrderStatus.PROCESSING);
        stateMachine.requireAdminTransition(OrderStatus.PROCESSING, OrderStatus.SHIPPED);
        stateMachine.requireAdminTransition(OrderStatus.SHIPPED, OrderStatus.DELIVERED);
        stateMachine.requireAdminTransition(OrderStatus.DELIVERED, OrderStatus.COMPLETED);
    }

    @Test
    void adminCannotSkipFulfillmentStates() {
        assertThatThrownBy(() -> stateMachine.requireAdminTransition(
                OrderStatus.CONFIRMED, OrderStatus.SHIPPED))
                .isInstanceOf(AppException.class)
                .extracting(exception -> ((AppException) exception).code())
                .isEqualTo("INVALID_STATUS_TRANSITION");
    }
}
