package ken.vivid.adapter.output.event;

import ken.vivid.application.port.input.notification.NotifyDomainEventUseCase;
import ken.vivid.domain.dto.MovementType;
import ken.vivid.domain.event.OrderCreated;
import ken.vivid.domain.event.OrderStatusChanged;
import ken.vivid.domain.event.PaymentCompleted;
import ken.vivid.domain.event.PaymentFailed;
import ken.vivid.domain.event.PaymentRecorded;
import ken.vivid.domain.event.UserRegistered;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends notifications only once the publishing transaction has committed, so a
 * rolled-back write never notifies anyone. Runs on a virtual thread (see AsyncConfig).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private final NotifyDomainEventUseCase notifications;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(UserRegistered event) {
        notifications.notifyAccountCreated(event.userId());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(OrderCreated event) {
        notifications.notifyOrderCreated(event.orderId());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(OrderStatusChanged event) {
        notifications.notifyOrderStatusChanged(event.orderId(), event.previousStatus(), event.newStatus());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(PaymentRecorded event) {
        notifications.notifyPaymentRecorded(event.paymentId());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(PaymentCompleted event) {
        notifications.notifyPaymentCompleted(event.paymentId());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(PaymentFailed event) {
        notifications.notifyPaymentFailed(event.paymentId());
    }
}
