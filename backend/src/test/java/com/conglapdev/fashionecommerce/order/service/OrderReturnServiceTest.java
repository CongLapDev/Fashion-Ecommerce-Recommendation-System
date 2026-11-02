package com.conglapdev.fashionecommerce.order.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.conglapdev.fashionecommerce.inventory.service.InventoryFacade;
import com.conglapdev.fashionecommerce.order.domain.*;
import com.conglapdev.fashionecommerce.order.dto.*;
import com.conglapdev.fashionecommerce.order.entity.*;
import com.conglapdev.fashionecommerce.order.repository.*;
import com.conglapdev.fashionecommerce.promotion.service.PromotionFacade;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

class OrderReturnServiceTest {
    static final Instant NOW = Instant.parse("2026-10-21T08:00:00Z");
    final UUID userId = UUID.randomUUID(), orderId = UUID.randomUUID(), returnId = UUID.randomUUID(), admin = UUID.randomUUID();
    final OrderRepository orders = mock(OrderRepository.class);
    final OrderReturnRepository returns = mock(OrderReturnRepository.class);
    final OrderStatusHistoryRepository history = mock(OrderStatusHistoryRepository.class);
    final OrderItemRepository items = mock(OrderItemRepository.class);
    final InventoryFacade inventory = mock(InventoryFacade.class);
    final PromotionFacade promotion = mock(PromotionFacade.class);
    final OrderService details = mock(OrderService.class);
    final com.conglapdev.fashionecommerce.shared.messaging.RabbitMQProducer events = mock(com.conglapdev.fashionecommerce.shared.messaging.RabbitMQProducer.class);
    final OrderReturnService service = new OrderReturnService(orders, returns, history, items, inventory, promotion,
            details, mock(UserReadPort.class), Clock.fixed(NOW, ZoneOffset.UTC), events);
    Order order;

    @BeforeEach
    void setup() {
        order = new Order("FS-20261021-00001", userId,
                new ShippingAddressSnapshot("Customer", "0900000000", "HCM", "Q1", "P1", "Street"),
                ShippingMethod.STANDARD, BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.TEN,
                PaymentMethod.COD, null, null, NOW.minus(Duration.ofDays(10)));
        ReflectionTestUtils.setField(order, "id", orderId);
        order.changeStatus(OrderStatus.DELIVERED);
        order.markPaid();
        when(orders.findByIdAndUserId(orderId, userId)).thenReturn(Optional.of(order));
        when(orders.findOwnedByIdForUpdate(orderId, userId)).thenReturn(Optional.of(order));
        when(returns.findByOrderId(orderId)).thenReturn(Optional.empty());
        delivered(NOW.minus(Duration.ofDays(7)));
    }

    @Test void exactlySevenDaysIsAllowedAndOneNanosecondOverIsNot() {
        assertThat(service.eligibility(userId, orderId).eligible()).isTrue();
        delivered(NOW.minus(Duration.ofDays(7)).minusNanos(1));
        assertThat(service.eligibility(userId, orderId).reason()).isEqualTo("RETURN_WINDOW_EXPIRED");
    }

    @Test void usesFirstDeliveryNotCompletionOrOrderDate() {
        delivered(NOW.minus(Duration.ofDays(8)));
        order.addHistory(OrderStatus.COMPLETED, null, admin, NOW);
        order.changeStatus(OrderStatus.COMPLETED);
        assertThat(service.eligibility(userId, orderId).eligible()).isFalse();
    }

    @ParameterizedTest @EnumSource(value = OrderStatus.class, names = {"PENDING", "CONFIRMED", "PROCESSING", "SHIPPED", "CANCELLED", "RETURNED"})
    void undeliveredOrTerminalInvalidOrdersCannotReturn(OrderStatus status) {
        order.changeStatus(status);
        assertThat(service.eligibility(userId, orderId).reason()).isEqualTo("RETURN_NOT_ELIGIBLE");
    }

    @Test void unpaidMissingAndFutureDeliveryAreRejected() {
        order.markPaymentFailed();
        assertThat(service.eligibility(userId, orderId).eligible()).isFalse();
        order.markPaid();
        when(history.findByOrderIdOrderByCreatedAtAsc(orderId)).thenReturn(List.of());
        assertThat(service.eligibility(userId, orderId).reason()).isEqualTo("RETURN_DELIVERY_HISTORY_MISSING");
        delivered(NOW.plusSeconds(1));
        assertThat(service.eligibility(userId, orderId).eligible()).isFalse();
    }

    @Test void anotherUserCannotReadOrRequestReturn() {
        UUID stranger = UUID.randomUUID();
        assertThatThrownBy(() -> service.eligibility(stranger, orderId)).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> service.getOwned(stranger, orderId)).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> service.request(stranger, orderId, new CreateReturnRequest("reason"))).isInstanceOf(AppException.class);
        verifyNoInteractions(inventory, promotion);
    }

    @Test void duplicateRequestReturnsOriginalAndDoesNotMutateResources() {
        OrderReturn request = request();
        when(returns.findByOrderId(orderId)).thenReturn(Optional.of(request));
        assertThat(service.request(userId, orderId, new CreateReturnRequest("another reason")).id()).isEqualTo(returnId);
        verify(returns, never()).saveAndFlush(any());
        verifyNoInteractions(events);
        verifyNoInteractions(inventory, promotion);
    }

    @Test void newReturnPublishesItsPersistedReferenceExactlyOnce() {
        when(returns.saveAndFlush(any())).thenAnswer(invocation -> {
            var saved = invocation.<OrderReturn>getArgument(0);
            ReflectionTestUtils.setField(saved, "id", returnId);
            return saved;
        });
        var result = service.request(userId, orderId, new CreateReturnRequest("Does not fit"));
        assertThat(result.id()).isEqualTo(returnId);
        verify(events).publish(eq(com.conglapdev.fashionecommerce.shared.config.RabbitMQConfig.RK_RETURN_REQUESTED),
                eq(new com.conglapdev.fashionecommerce.shared.messaging.ReturnRequestedMessage(returnId, orderId, order.getOrderNumber(), NOW)));
    }

    @Test void approveLocksOrderThenReturnThenRestocksThenCouponAndKeepsPaid() {
        OrderReturn request = locked();
        when(items.findByOrderIdOrderById(orderId)).thenReturn(List.of());
        service.approve(admin, returnId, new ApproveReturnRequest(0L, "checked"));
        var sequence = inOrder(orders, returns, inventory, promotion);
        sequence.verify(orders).findByIdForUpdate(orderId);
        sequence.verify(returns).findByIdForUpdate(returnId);
        sequence.verify(inventory).restockReturn(returnId, List.of());
        sequence.verify(promotion).revertCouponUsage(orderId, returnId);
        assertThat(request.getStatus()).isEqualTo(ReturnStatus.APPROVED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.RETURNED);
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
    }

    @Test void approveAfterDeadlineUsesOriginalTimelyRequestAndRetryDoesNotRestock() {
        delivered(NOW.minus(Duration.ofDays(20)));
        OrderReturn request = locked();
        when(items.findByOrderIdOrderById(orderId)).thenReturn(List.of());
        service.approve(admin, returnId, new ApproveReturnRequest(0L, null));
        service.approve(admin, returnId, new ApproveReturnRequest(0L, null));
        verify(inventory, times(1)).restockReturn(any(), any());
        verify(promotion, times(1)).revertCouponUsage(any(), any());
        assertThat(request.getStatus()).isEqualTo(ReturnStatus.APPROVED);
    }

    @Test void rejectionLeavesOrderStockAndCouponUnchangedAndOppositeDecisionConflicts() {
        OrderReturn request = locked();
        service.reject(admin, returnId, new RejectReturnRequest(0L, "not eligible"));
        service.reject(admin, returnId, new RejectReturnRequest(0L, "not eligible"));
        assertThat(request.getStatus()).isEqualTo(ReturnStatus.REJECTED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        verifyNoInteractions(inventory, promotion);
        assertThatThrownBy(() -> service.approve(admin, returnId, new ApproveReturnRequest(0L, null)))
                .isInstanceOf(AppException.class).extracting("code").isEqualTo("RETURN_ALREADY_DECIDED");
    }

    @Test void staleVersionAndBlankRejectionAreRejectedBeforeResourceMutation() {
        locked();
        assertThatThrownBy(() -> service.approve(admin, returnId, new ApproveReturnRequest(1L, null)))
                .isInstanceOf(AppException.class).extracting("code").isEqualTo("RETURN_VERSION_CONFLICT");
        assertThatThrownBy(() -> service.reject(admin, returnId, new RejectReturnRequest(0L, " "))).isInstanceOf(AppException.class);
        verifyNoInteractions(inventory, promotion);
    }

    @Test void genericUpdateDoesNotPermitReturned() {
        var machine = new OrderStateMachine();
        for (OrderStatus from : OrderStatus.values()) {
            assertThatThrownBy(() -> machine.requireAdminTransition(from, OrderStatus.RETURNED)).isInstanceOf(AppException.class);
        }
    }

    private OrderReturn request() {
        var request = new OrderReturn(order, "does not fit", NOW.minusSeconds(1));
        ReflectionTestUtils.setField(request, "id", returnId);
        return request;
    }
    private OrderReturn locked() {
        var request = request();
        when(returns.findOrderId(returnId)).thenReturn(Optional.of(orderId));
        when(orders.findByIdForUpdate(orderId)).thenReturn(Optional.of(order));
        when(returns.findByIdForUpdate(returnId)).thenReturn(Optional.of(request));
        return request;
    }
    private void delivered(Instant at) {
        order.addHistory(OrderStatus.DELIVERED, null, admin, at);
        when(history.findByOrderIdOrderByCreatedAtAsc(orderId)).thenReturn(List.of(order.getHistory().getLast()));
    }
}
