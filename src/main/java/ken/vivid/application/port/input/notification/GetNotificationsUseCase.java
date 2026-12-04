package ken.vivid.application.port.input.notification;

import ken.vivid.domain.entities.notification.Notification;

import java.util.List;

public interface GetNotificationsUseCase {
    List<Notification> getByRecipient(Long recipientUserId);
}
