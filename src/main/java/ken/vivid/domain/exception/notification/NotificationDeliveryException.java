package ken.vivid.domain.exception.notification;

import ken.vivid.domain.exception.DomainException;

public class NotificationDeliveryException extends DomainException {

    private final boolean retryable;

    public NotificationDeliveryException(String message, Throwable cause) {
        this(message, cause, true);
    }

    public NotificationDeliveryException(String message, Throwable cause, boolean retryable) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
