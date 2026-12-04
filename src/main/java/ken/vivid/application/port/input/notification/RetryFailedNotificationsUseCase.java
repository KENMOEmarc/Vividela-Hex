package ken.vivid.application.port.input.notification;

public interface RetryFailedNotificationsUseCase {

    void retryFailedDeliveries(int maxAttempts, int batchSize);

    void escalateExhaustedDeliveries(int maxAttempts, int batchSize);
}
