package ken.vivid.application.port.input.notification;

import ken.vivid.domain.entities.notification.Notification;

public interface MarkNotificationReadUseCase {
    Notification markAsRead(Long recipientUserId, Long notificationId);
}
