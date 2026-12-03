package ken.vivid.domain.entities.order;

import ken.vivid.domain.dto.MovementType;
import ken.vivid.domain.entities.payment.PaymentStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderTest {

    private static final Instant NOW = Instant.parse("2025-01-01T10:00:00Z");

    @Test
    void onlyDeliveredAndCancelledOrdersAreLocked() {
        assertThat(anOrder(MovementType.OrderStatus.IN_PROGRESS, PaymentStatus.COMPLETED).isLocked()).isFalse();
        assertThat(anOrder(MovementType.OrderStatus.READY, PaymentStatus.COMPLETED).isLocked()).isFalse();
        assertThat(anOrder(MovementType.OrderStatus.DELIVERED, PaymentStatus.PENDING).isLocked()).isTrue();
        assertThat(anOrder(MovementType.OrderStatus.CANCELLED, PaymentStatus.PENDING).isLocked()).isTrue();
    }

    @Test
    void completedPaymentCoveringNetAmountMarksOrderCompleted() {
        Order order = anOrder(MovementType.OrderStatus.READY, PaymentStatus.PENDING);

        order.applyCompletedPayments(new BigDecimal("100.00"), NOW);

        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.COMPLETED);
    }

    @Test
    void partialPaymentKeepsOrderPending() {
        Order order = anOrder(MovementType.OrderStatus.READY, PaymentStatus.COMPLETED);

        order.applyCompletedPayments(new BigDecimal("50.00"), NOW);

        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
    }

    @Test
    void manualRefundIsNotOverwrittenByPayments() {
        Order order = anOrder(MovementType.OrderStatus.READY, PaymentStatus.REFUNDED);

        order.applyCompletedPayments(new BigDecimal("100.00"), NOW);

        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.REFUNDED);
    }

    @Test
    void deliveryUsesTheGivenDateNotTheSystemClock() {
        Order order = anOrder(MovementType.OrderStatus.READY, PaymentStatus.COMPLETED);

        order.markDelivered(LocalDate.of(2025, 1, 2), NOW);

        assertThat(order.getStatus()).isEqualTo(MovementType.OrderStatus.DELIVERED);
        assertThat(order.getDeliveredAt()).isEqualTo(LocalDate.of(2025, 1, 2));
    }

    @Test
    void discountAboveTotalIsRejected() {
        Order order = anOrder(MovementType.OrderStatus.RECEIVED, PaymentStatus.PENDING);

        assertThatThrownBy(() -> order.updateDetails(null, null, new BigDecimal("101.00"), NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void articleTotalDropClampsDiscount() {
        Order order = Order.create(1L, 7L, LocalDate.of(2025, 1, 1), null, null,
                MovementType.OrderStatus.RECEIVED, PaymentStatus.PENDING, null,
                new BigDecimal("100.00"), new BigDecimal("30.00"), NOW, NOW);

        order.applyArticlesTotal(new BigDecimal("20.00"), NOW);

        assertThat(order.getDiscountAmount()).isEqualByComparingTo("20.00");
        assertThat(order.getNetAmountDue()).isEqualByComparingTo("0.00");
    }

    private Order anOrder(MovementType.OrderStatus status, PaymentStatus paymentStatus) {
        return Order.create(1L, 7L, LocalDate.of(2025, 1, 1), null, null, status, paymentStatus, null,
                new BigDecimal("100.00"), BigDecimal.ZERO, NOW, NOW);
    }
}
