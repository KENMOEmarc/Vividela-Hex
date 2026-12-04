package ken.vivid.adapter.output.notification;

import ken.vivid.application.port.input.notification.RetryFailedNotificationsUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NotificationRetryJob {

    private final RetryFailedNotificationsUseCase retry;

    @Value("${notifications.retry.max-attempts}")
    private int maxAttempts;

    @Value("${notifications.retry.batch-size}")
    private int batchSize;

    @Scheduled(fixedDelayString = "${notifications.retry.fixed-delay-ms}",
            initialDelayString = "${notifications.retry.initial-delay-ms}")
    public void retryFailedDeliveries() {
        retry.retryFailedDeliveries(maxAttempts, batchSize);
    }

    @Scheduled(cron = "${notifications.retry.escalation-cron}")
    public void escalateExhaustedDeliveries() {
        retry.escalateExhaustedDeliveries(maxAttempts, batchSize);
    }
}
