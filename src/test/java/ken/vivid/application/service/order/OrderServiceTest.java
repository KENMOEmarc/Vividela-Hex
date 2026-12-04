package ken.vivid.application.service.order;

import ken.vivid.application.port.output.payment.LoadPayment;
import ken.vivid.domain.exception.InvalidRequestException;
import ken.vivid.domain.exception.InvalidStateTransitionException;
import ken.vivid.domain.exception.ResourceNotFoundException;
import ken.vivid.application.port.input.order.createOrder.CreateOrderCommand;
import ken.vivid.application.port.input.order.updateOrder.UpdateOrderCommand;
import ken.vivid.application.port.output.event.PublishDomainEvent;
import ken.vivid.application.port.output.order.DeleteOrder;
import ken.vivid.application.port.output.order.LoadOrder;
import ken.vivid.application.port.output.order.SaveOrder;
import ken.vivid.domain.dto.MovementType;
import ken.vivid.domain.entities.order.Order;
import ken.vivid.domain.entities.payment.Payment;
import ken.vivid.domain.entities.payment.PaymentMethodType;
import ken.vivid.domain.entities.payment.PaymentStatus;
import ken.vivid.support.DirectTransactionRunner;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrderService (application)")
class OrderServiceTest {

    private static final EnumSet<PaymentStatus> COMPLETED = EnumSet.of(PaymentStatus.COMPLETED);

    @Mock
    private LoadOrder loadOrder;
    @Mock
    private SaveOrder saveOrder;
    @Mock
    private DeleteOrder deleteOrder;
    @Mock
    private LoadPayment loadPayment;
    @Mock
    private PublishDomainEvent publishDomainEvent;

    @Spy
    private Clock clock = Clock.fixed(Instant.parse("2025-01-01T10:00:00Z"), ZoneOffset.UTC);
    @Spy
    private DirectTransactionRunner transactionRunner = new DirectTransactionRunner();

    @InjectMocks
    private OrderService orderService;

    @Nested
    @DisplayName("Create")
    class Create {

        @Test
        @DisplayName("creates a received order with pending payment and zero defaults for missing amounts")
        void createShouldSaveNewOrderWithDefaults() {
            given(saveOrder.save(any(Order.class))).willAnswer(invocation -> invocation.getArgument(0));

            Order created = orderService.create(new CreateOrderCommand(
                    7L, LocalDate.now(clock).plusDays(3), "Rush", null, null));

            ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
            verify(saveOrder).save(captor.capture());
            Order saved = captor.getValue();
            assertThat(created).isSameAs(saved);
            assertThat(saved.getClientId()).isEqualTo(7L);
            assertThat(saved.getOrderDate()).isEqualTo(LocalDate.now(clock));
            assertThat(saved.getExpectedDeliveryDate()).isEqualTo(LocalDate.now(clock).plusDays(3));
            assertThat(saved.getStatus()).isEqualTo(MovementType.OrderStatus.RECEIVED);
            assertThat(saved.getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
            assertThat(saved.getNotes()).isEqualTo("Rush");
            assertThat(saved.getTotalAmount()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(saved.getDiscountAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        }
    }

    @Nested
    @DisplayName("Read")
    class Read {

        @Test
        @DisplayName("returns the requested order")
        void getByIdShouldReturnOrder() {
            Order order = anOrder(1L, MovementType.OrderStatus.RECEIVED, PaymentStatus.PENDING);
            given(loadOrder.loadOrderById(1L)).willReturn(Optional.of(order));

            assertThat(orderService.getById(1L)).isSameAs(order);
        }

        @Test
        @DisplayName("fails when the requested order does not exist")
        void getByIdShouldThrowWhenOrderNotFound() {
            given(loadOrder.loadOrderById(404L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> orderService.getById(404L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("404");
        }

        @Test
        @DisplayName("delegates all-order and client-order queries to the load port")
        void queriesShouldReturnPortResults() {
            Order first = anOrder(1L, MovementType.OrderStatus.RECEIVED, PaymentStatus.PENDING);
            Order second = anOrder(2L, MovementType.OrderStatus.READY, PaymentStatus.COMPLETED);
            given(loadOrder.loadOrderAll()).willReturn(List.of(first, second));
            given(loadOrder.loadOrderByClientId(7L)).willReturn(List.of(first));

            assertThat(orderService.getAll()).containsExactly(first, second);
            assertThat(orderService.getByClientId(7L)).containsExactly(first);
        }
    }

    @Nested
    @DisplayName("Update")
    class Update {

        @Test
        @DisplayName("updates notes, expected date and discount without touching articles-owned fields")
        void updateShouldChangeOnlyManualFields() {
            Order order = anOrder(1L, MovementType.OrderStatus.IN_PROGRESS, PaymentStatus.PENDING);
            given(loadOrder.lockById(1L)).willReturn(Optional.of(order));
            given(saveOrder.save(any(Order.class))).willAnswer(invocation -> invocation.getArgument(0));

            Order updated = orderService.update(new UpdateOrderCommand(
                    1L, LocalDate.of(2025, 1, 6), null, "Call before pickup", new BigDecimal("10.00")));

            assertThat(updated.getStatus()).isEqualTo(MovementType.OrderStatus.IN_PROGRESS);
            assertThat(updated.getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
            assertThat(updated.getTotalAmount()).isEqualByComparingTo("100.00");
            assertThat(updated.getNotes()).isEqualTo("Call before pickup");
            assertThat(updated.getDiscountAmount()).isEqualByComparingTo("10.00");
            verify(saveOrder).save(order);
        }

        @Test
        @DisplayName("rejects a manual status other than DELIVERED or CANCELLED")
        void updateShouldRejectArticleOwnedStatus() {
            given(loadOrder.lockById(1L))
                    .willReturn(Optional.of(anOrder(1L, MovementType.OrderStatus.IN_PROGRESS, PaymentStatus.PENDING)));

            assertThatThrownBy(() -> orderService.update(new UpdateOrderCommand(
                    1L, null, MovementType.OrderStatus.READY, null, BigDecimal.ZERO)))
                    .isInstanceOf(InvalidRequestException.class);

            verifyNoInteractions(saveOrder);
        }

        @Test
        @DisplayName("refuses DELIVERED while completed payments do not cover the net amount")
        void updateShouldRejectDeliveryWithoutFullPayment() {
            given(loadOrder.lockById(1L))
                    .willReturn(Optional.of(anOrder(1L, MovementType.OrderStatus.READY, PaymentStatus.PENDING)));
            given(loadPayment.sumAmountByOrderIdAndStatusIn(1L, COMPLETED)).willReturn(new BigDecimal("60.00"));

            assertThatThrownBy(() -> orderService.update(new UpdateOrderCommand(
                    1L, null, MovementType.OrderStatus.DELIVERED, null, BigDecimal.ZERO)))
                    .isInstanceOf(InvalidStateTransitionException.class);

            verifyNoInteractions(saveOrder);
        }

        @Test
        @DisplayName("marks the order delivered when completed payments cover it")
        void updateShouldDeliverFullyPaidOrder() {
            given(loadOrder.lockById(1L))
                    .willReturn(Optional.of(anOrder(1L, MovementType.OrderStatus.READY, PaymentStatus.COMPLETED)));
            given(loadPayment.sumAmountByOrderIdAndStatusIn(1L, COMPLETED)).willReturn(new BigDecimal("100.00"));
            given(saveOrder.save(any(Order.class))).willAnswer(invocation -> invocation.getArgument(0));

            Order delivered = orderService.update(new UpdateOrderCommand(
                    1L, null, MovementType.OrderStatus.DELIVERED, null, BigDecimal.ZERO));

            assertThat(delivered.getStatus()).isEqualTo(MovementType.OrderStatus.DELIVERED);
            assertThat(delivered.getDeliveredAt()).isEqualTo(LocalDate.of(2025, 1, 1));
        }

        @Test
        @DisplayName("rejects any change to a delivered order without saving")
        void updateShouldRejectChangesToDeliveredOrder() {
            given(loadOrder.lockById(1L))
                    .willReturn(Optional.of(anOrder(1L, MovementType.OrderStatus.DELIVERED, PaymentStatus.COMPLETED)));

            assertThatThrownBy(() -> orderService.update(new UpdateOrderCommand(
                    1L, null, MovementType.OrderStatus.DELIVERED, "late note", BigDecimal.ZERO)))
                    .isInstanceOf(InvalidStateTransitionException.class);

            verifyNoInteractions(saveOrder);
        }

        @Test
        @DisplayName("fails when the order to update does not exist")
        void updateShouldThrowWhenOrderNotFound() {
            given(loadOrder.lockById(404L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> orderService.update(new UpdateOrderCommand(
                    404L, null, null, null, BigDecimal.ZERO)))
                    .isInstanceOf(ResourceNotFoundException.class);

            verifyNoInteractions(saveOrder);
        }
    }

    @Nested
    @DisplayName("Delete")
    class Delete {

        @Test
        @DisplayName("deletes an order without payments")
        void deleteShouldDeleteOrderWithoutPayments() {
            given(loadOrder.lockById(9L))
                    .willReturn(Optional.of(anOrder(9L, MovementType.OrderStatus.RECEIVED, PaymentStatus.PENDING)));
            given(loadPayment.loadByOrderId(9L)).willReturn(List.of());

            orderService.delete(9L);

            verify(deleteOrder).delete(9L);
        }

        @Test
        @DisplayName("refuses to delete an order that already has payments")
        void deleteShouldRefuseOrderWithPayments() {
            given(loadOrder.lockById(9L))
                    .willReturn(Optional.of(anOrder(9L, MovementType.OrderStatus.RECEIVED, PaymentStatus.PENDING)));
            given(loadPayment.loadByOrderId(9L)).willReturn(List.of(Payment.restore(
                    1L, 9L, PaymentMethodType.CASH, BigDecimal.TEN, null, "ref", PaymentStatus.PENDING,
                    null, 8L, Instant.now(), Instant.now())));

            assertThatThrownBy(() -> orderService.delete(9L))
                    .isInstanceOf(InvalidStateTransitionException.class);

            verify(deleteOrder, never()).delete(any());
        }
    }

    private Order anOrder(Long id, MovementType.OrderStatus status, PaymentStatus paymentStatus) {
        Instant now = Instant.parse("2025-01-01T10:00:00Z");
        return Order.create(id, 7L, LocalDate.of(2025, 1, 1), null, null, status, paymentStatus,
                null, new BigDecimal("100.00"), BigDecimal.ZERO, now, now);
    }
}
