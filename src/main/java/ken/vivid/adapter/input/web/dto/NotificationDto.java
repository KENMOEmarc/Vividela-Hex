package ken.vivid.adapter.input.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import ken.vivid.domain.entities.notification.Notification;
import ken.vivid.domain.entities.notification.NotificationStatus;
import ken.vivid.domain.entities.notification.NotificationType;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record NotificationDto(Long id, NotificationType type, Long orderId, Long paymentId, String subject,
                              String message, NotificationStatus status, boolean read,
                              Instant createdAt, Instant sentAt) {
    public static NotificationDto from(Notification notification) {
        return new NotificationDto(
                notification.getId(),
                notification.getType(),
                notification.getOrderId(),
                notification.getPaymentId(),
                notification.getSubject(),
                notification.getMessage(),
                notification.getStatus(),
                notification.isRead(),
                notification.getCreatedAt(),
                notification.getSentAt()
        );
    }
}
