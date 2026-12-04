package ken.vivid.application.port.output.notification;

import ken.vivid.domain.entities.notification.Notification;

public interface SaveNotification {
    Notification save(Notification notification);
}
