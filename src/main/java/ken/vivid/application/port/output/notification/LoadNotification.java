package ken.vivid.application.port.output.notification;

import ken.vivid.domain.entities.notification.Notification;

import java.util.List;
import java.util.Optional;

public interface LoadNotification {
    Optional<Notification> loadById(Long id);

    List<Notification> loadInAppByRecipientUserId(Long recipientUserId);
}
