package ken.vivid.domain.entities.order;

import ken.vivid.domain.dto.MovementType;
import ken.vivid.domain.entities.payment.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public class Order {
    private Long id;
    private Long clientId;
    private LocalDate orderDate;
    private LocalDate expectedDeliveryDate;
    private LocalDate deliveredAt;
    private MovementType.OrderStatus status;
    private PaymentStatus paymentStatus;
    private String notes;
    private BigDecimal totalAmount;
    private BigDecimal discountAmount;
    private Instant createdAt;
    private Instant updatedAt;

    private Order(Long id, Long clientId, LocalDate orderDate, LocalDate expectedDeliveryDate,
                  LocalDate deliveredAt, MovementType.OrderStatus status, PaymentStatus paymentStatus,
                  String notes, BigDecimal totalAmount, BigDecimal discountAmount,
                  Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.clientId = clientId;
        this.orderDate = orderDate;
        this.expectedDeliveryDate = expectedDeliveryDate;
        this.deliveredAt = deliveredAt;
        this.status = status;
        this.paymentStatus = paymentStatus;
        this.notes = notes;
        this.totalAmount = totalAmount;
        this.discountAmount = discountAmount;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Order create(Long id, Long clientId, LocalDate orderDate,
                               LocalDate expectedDeliveryDate, LocalDate deliveredAt,
                               MovementType.OrderStatus status, PaymentStatus paymentStatus, String notes,
                               BigDecimal totalAmount, BigDecimal discountAmount,
                               Instant createdAt, Instant updatedAt) {
        if (clientId == null || orderDate == null || status == null || paymentStatus == null
                || totalAmount == null || discountAmount == null || createdAt == null || updatedAt == null) {
            throw new IllegalArgumentException("Required order fields cannot be null");
        }
        if (expectedDeliveryDate != null && expectedDeliveryDate.isBefore(orderDate)
                || deliveredAt != null && deliveredAt.isBefore(orderDate)
                || totalAmount.signum() < 0 || discountAmount.signum() < 0
                || discountAmount.compareTo(totalAmount) > 0) {
            throw new IllegalArgumentException("Invalid order values");
        }
        return new Order(id, clientId, orderDate, expectedDeliveryDate, deliveredAt, status,
                paymentStatus, notes, totalAmount, discountAmount, createdAt, updatedAt);
    }

    public Long getId() { return id; }
    public Long getClientId() { return clientId; }
    public LocalDate getOrderDate() { return orderDate; }
    public LocalDate getExpectedDeliveryDate() { return expectedDeliveryDate; }
    public LocalDate getDeliveredAt() { return deliveredAt; }
    public MovementType.OrderStatus getStatus() { return status; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public String getNotes() { return notes; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public boolean isLocked() {
        return status == MovementType.OrderStatus.DELIVERED
                || status == MovementType.OrderStatus.CANCELLED;
    }

    public void updateDetails(LocalDate expectedDeliveryDate, String notes, BigDecimal discountAmount, Instant now) {
        if (discountAmount == null || discountAmount.signum() < 0 || discountAmount.compareTo(totalAmount) > 0
                || expectedDeliveryDate != null && expectedDeliveryDate.isBefore(orderDate)) {
            throw new IllegalArgumentException("Invalid order update");
        }
        this.expectedDeliveryDate = expectedDeliveryDate;
        this.notes = notes;
        this.discountAmount = discountAmount;
        this.updatedAt = now;
    }

    public void markDelivered(LocalDate deliveryDate, Instant now) {
        this.status = MovementType.OrderStatus.DELIVERED;
        this.deliveredAt = deliveryDate;
        this.updatedAt = now;
    }

    public void markCancelled(Instant now) {
        this.status = MovementType.OrderStatus.CANCELLED;
        this.updatedAt = now;
    }

    public void applyArticlesTotal(BigDecimal articlesTotal, Instant now) {
        if (articlesTotal == null || articlesTotal.signum() < 0 || now == null) {
            throw new IllegalArgumentException("Article total and update time must be valid");
        }
        totalAmount = articlesTotal;
        if (discountAmount.compareTo(totalAmount) > 0) {
            discountAmount = totalAmount;
        }
        updatedAt = now;
    }

    public void syncStatusFromArticles(boolean allCompleted, boolean anyInProgress, Instant now) {
        if (now == null) {
            throw new IllegalArgumentException("Update time cannot be null");
        }
        if (allCompleted) {
            status = MovementType.OrderStatus.READY;
        } else if (anyInProgress) {
            status = MovementType.OrderStatus.IN_PROGRESS;
        } else if (status == MovementType.OrderStatus.READY || status == MovementType.OrderStatus.IN_PROGRESS) {
            status = MovementType.OrderStatus.PENDING;
        }
        updatedAt = now;
    }

    /**
     * Reconciles the payment status from the sum of COMPLETED payments: COMPLETED once that
     * sum covers a positive net amount due, PENDING otherwise. A manual REFUNDED status is kept.
     */
    public void applyCompletedPayments(BigDecimal completedTotal, Instant now) {
        if (paymentStatus == PaymentStatus.REFUNDED) {
            return;
        }
        paymentStatus = getNetAmountDue().signum() > 0 && isCoveredBy(completedTotal)
                ? PaymentStatus.COMPLETED
                : PaymentStatus.PENDING;
        updatedAt = now;
    }

    public boolean isCoveredBy(BigDecimal completedTotal) {
        return completedTotal.compareTo(getNetAmountDue()) >= 0;
    }

    public BigDecimal getNetAmountDue() {
        return getTotalAmount().subtract(getDiscountAmount());
    }
}
