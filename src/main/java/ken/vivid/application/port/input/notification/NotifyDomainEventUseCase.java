package ken.vivid.application.port.input.notification;

import ken.vivid.domain.dto.MovementType;

public interface NotifyDomainEventUseCase {
    void notifyAccountCreated(Long userId);

    void notifyOrderCreated(Long orderId);

    void notifyOrderStatusChanged(Long orderId, MovementType.OrderStatus previousStatus,
                                  MovementType.OrderStatus newStatus);

    void notifyPaymentRecorded(Long paymentId);

    void notifyPaymentCompleted(Long paymentId);

    void notifyPaymentFailed(Long paymentId);
}
