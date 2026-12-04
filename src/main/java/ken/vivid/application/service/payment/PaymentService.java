package ken.vivid.application.service.payment;

import ken.vivid.domain.exception.DuplicateResourceException;
import ken.vivid.domain.exception.InvalidRequestException;
import ken.vivid.domain.exception.InvalidStateTransitionException;
import ken.vivid.domain.exception.ResourceNotFoundException;
import ken.vivid.application.port.input.payment.*;
import ken.vivid.application.port.input.payment.recordPayment.RecordPaymentCommand;
import ken.vivid.application.port.input.payment.recordPayment.RecordPaymentUseCase;
import ken.vivid.application.port.output.TransactionRunner;
import ken.vivid.application.port.output.event.PublishDomainEvent;
import ken.vivid.application.port.output.order.LoadOrder;
import ken.vivid.application.port.output.order.SaveOrder;
import ken.vivid.application.port.output.payment.LoadPayment;
import ken.vivid.application.port.output.payment.SavePayment;
import ken.vivid.domain.dto.MovementType;
import ken.vivid.domain.entities.order.Order;
import ken.vivid.domain.entities.payment.Payment;
import ken.vivid.domain.entities.payment.PaymentStatus;
import ken.vivid.domain.event.PaymentCompleted;
import ken.vivid.domain.event.PaymentFailed;
import ken.vivid.domain.event.PaymentRecorded;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Application service for the Payment module.
 * <p>
 * Business rules:
 * <ul>
 *     <li>a cancelled order can no longer receive or confirm payments;</li>
 *     <li>the payment amount must be strictly positive;</li>
 *     <li>a transaction reference cannot be recorded twice (double click /
 *     replayed webhook guard);</li>
 *     <li>the sum of "committed" payments (PENDING + COMPLETED) of an order
 *     can never exceed its net amount due (overpayment guard);</li>
 *     <li>a payment is always created as PENDING; only {@link #confirm} or
 *     {@link #fail} can move it out of that state, and only once;</li>
 *     <li>confirming a payment reconciles {@code Order.paymentStatus} from
 *     the sum of its COMPLETED payments, without ever overriding a manual
 *     REFUNDED status.</li>
 * </ul>
 * Recording and confirming lock the order row, so concurrent payments on one
 * order are checked against each other's committed amounts.
 */
public class PaymentService implements RecordPaymentUseCase, ConfirmPaymentUseCase,
        FailPaymentUseCase, GetPaymentUseCase {

    private static final Set<PaymentStatus> COMMITTED_STATUSES = EnumSet.of(PaymentStatus.PENDING, PaymentStatus.COMPLETED);
    private static final Set<PaymentStatus> COMPLETED_STATUS = EnumSet.of(PaymentStatus.COMPLETED);

    private final LoadPayment loadPayment;
    private final SavePayment savePayment;
    private final LoadOrder loadOrder;
    private final SaveOrder saveOrder;
    private final Clock clock;
    private final TransactionRunner transactionRunner;
    private final PublishDomainEvent publishDomainEvent;

    public PaymentService(LoadPayment loadPayment, SavePayment savePayment, LoadOrder loadOrder, SaveOrder saveOrder,
                          Clock clock, TransactionRunner transactionRunner, PublishDomainEvent publishDomainEvent) {
        this.transactionRunner = transactionRunner;
        this.publishDomainEvent = publishDomainEvent;
        this.clock = clock;
        this.loadPayment = loadPayment;
        this.savePayment = savePayment;
        this.loadOrder = loadOrder;
        this.saveOrder = saveOrder;
    }

    @Override
    public Payment record(RecordPaymentCommand command) {
        if (command.amount() == null || command.amount().signum() <= 0) {
            throw new InvalidRequestException("Payment amount must be strictly positive");
        }

        return transactionRunner.inTransaction(() -> {
            Order order = lockedOrder(command.orderId());
            ensureNotCancelled(order);

            if (command.transactionReference() != null && !command.transactionReference().isBlank()) {
                loadPayment.loadByTransactionReference(command.transactionReference())
                        .ifPresent(existing -> {
                            throw new DuplicateResourceException(
                                    "A payment with transaction reference '" + command.transactionReference()
                                            + "' has already been recorded (payment #" + existing.getId() + ")");
                        });
            }

            BigDecimal netAmountDue = order.getNetAmountDue();
            BigDecimal alreadyCommitted = loadPayment.sumAmountByOrderIdAndStatusIn(order.getId(), COMMITTED_STATUSES);
            BigDecimal newTotal = alreadyCommitted.add(command.amount());
            if (newTotal.compareTo(netAmountDue) > 0) {
                BigDecimal remaining = netAmountDue.subtract(alreadyCommitted);
                throw new InvalidRequestException(
                        "This payment of " + command.amount() + " exceeds the remaining balance of order "
                                + order.getId() + " (" + (remaining.signum() > 0 ? remaining : BigDecimal.ZERO)
                                + " remaining out of a net total of " + netAmountDue + ")");
            }

            Payment payment = Payment.create(order.getId(), command.paymentMethod(), command.amount(),
                    command.payerPhone(), command.transactionReference(), PaymentStatus.PENDING,
                    null, command.actingUserId(), clock.instant(), clock.instant());
            Payment saved = savePayment.save(payment);
            publishDomainEvent.publish(new PaymentRecorded(saved.getId()));
            return saved;
        });
    }

    @Override
    public Payment confirm(Long paymentId, Long actingUserId) {
        Payment unlocked = getById(paymentId);
        return transactionRunner.inTransaction(() -> {
            Order order = lockedOrder(unlocked.getOrderId());
            ensureNotCancelled(order);

            Payment payment = loadPayment.lockById(paymentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Payment not found : " + paymentId));
            if (payment.getStatus() != PaymentStatus.PENDING) {
                throw new InvalidStateTransitionException(
                        "Only a PENDING payment can be confirmed (current status: " + payment.getStatus() + ")");
            }

            payment.markCompleted(clock.instant());
            Payment saved = savePayment.save(payment);
            BigDecimal completedTotal = loadPayment.sumAmountByOrderIdAndStatusIn(order.getId(), COMPLETED_STATUS);
            order.applyCompletedPayments(completedTotal, clock.instant());
            saveOrder.save(order);
            publishDomainEvent.publish(new PaymentCompleted(saved.getId()));
            return saved;
        });
    }

    @Override
    public Payment fail(Long paymentId, Long actingUserId) {
        Payment payment = getById(paymentId);
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new InvalidStateTransitionException(
                    "Only a PENDING payment can be marked as failed (current status: " + payment.getStatus() + ")");
        }

        payment.markFailed(clock.instant());
        return transactionRunner.inTransaction(() -> {
            Payment saved = savePayment.save(payment);
            publishDomainEvent.publish(new PaymentFailed(saved.getId()));
            return saved;
        });

    }

    @Override
    public Payment getById(Long id) {
        return loadPayment.loadById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found : " + id));
    }

    @Override
    public List<Payment> getByOrderId(Long orderId) {
        return loadPayment.loadByOrderId(orderId);
    }

    private Order lockedOrder(Long orderId) {
        return loadOrder.lockById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found : " + orderId));
    }

    private void ensureNotCancelled(Order order) {
        if (order.getStatus() == MovementType.OrderStatus.CANCELLED) {
            throw new InvalidStateTransitionException(
                    "Cannot change payments: order " + order.getId() + " is cancelled");
        }
    }
}
