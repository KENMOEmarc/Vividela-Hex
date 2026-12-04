package ken.vivid.domain.exception.notification;

import ken.vivid.domain.exception.DomainException;

public class NotificationDeliveryException extends DomainException {
    public NotificationDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
