package ken.vivid.adapter.output.persistence.adapter.notification;

import ken.vivid.adapter.output.persistence.jpaEntities.notification.NotificationJpaEntity;
import ken.vivid.adapter.output.persistence.jpaRepositories.notification.NotificationJpaRepository;
import ken.vivid.application.port.output.notification.LoadNotification;
import ken.vivid.application.port.output.notification.SaveNotification;
import ken.vivid.domain.entities.notification.Notification;
import ken.vivid.domain.entities.notification.NotificationChannel;
import ken.vivid.domain.entities.notification.NotificationStatus;
import ken.vivid.domain.entities.notification.NotificationType;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class NotificationPersistenceAdapter implements LoadNotification, SaveNotification {

    private final NotificationJpaRepository repository;

    @Override
    public Optional<Notification> loadById(Long id) {
        return repository.findById(id).map(NotificationPersistenceAdapter::toDomain);
    }

    @Override
    public List<Notification> loadInAppByRecipientUserId(Long recipientUserId) {
        return repository.findByRecipientUserIdAndChannelOrderByCreatedAtDesc(recipientUserId, NotificationChannel.IN_APP)
                .stream().map(NotificationPersistenceAdapter::toDomain).toList();
    }

    @Override
    public List<Notification> loadRetryCandidates(int maxAttempts, int limit) {
        return repository.findByStatusAndRetryableTrueAndEscalatedFalseAndRetryCountLessThanOrderByIdAsc(
                        NotificationStatus.FAILED, maxAttempts, PageRequest.of(0, limit))
                .stream().map(NotificationPersistenceAdapter::toDomain).toList();
    }

    @Override
    public List<Notification> loadNewlyExhausted(int maxAttempts, int limit) {
        return repository.findByStatusAndRetryableTrueAndEscalatedFalseAndRetryCountGreaterThanEqualAndTypeNotOrderByIdAsc(
                        NotificationStatus.FAILED, maxAttempts, NotificationType.DELIVERY_ESCALATED,
                        PageRequest.of(0, limit))
                .stream().map(NotificationPersistenceAdapter::toDomain).toList();
    }

    @Override
    public Notification save(Notification notification) {
        return toDomain(repository.save(toEntity(notification)));
    }

    private static Notification toDomain(NotificationJpaEntity entity) {
        return Notification.restore(entity.getId(), entity.getRecipientUserId(), entity.getType(),
                entity.getChannel(), entity.getOrderId(), entity.getPaymentId(), entity.getSubject(),
                entity.getMessage(), entity.getStatus(), entity.getErrorMessage(), entity.isRead(),
                entity.getRetryCount(), entity.isRetryable(), entity.isEscalated(),
                entity.getCreatedAt(), entity.getSentAt());
    }

    private static NotificationJpaEntity toEntity(Notification notification) {
        return NotificationJpaEntity.builder().id(notification.getId())
                .recipientUserId(notification.getRecipientUserId()).type(notification.getType())
                .channel(notification.getChannel()).orderId(notification.getOrderId())
                .paymentId(notification.getPaymentId()).subject(notification.getSubject())
                .message(notification.getMessage()).status(notification.getStatus())
                .errorMessage(notification.getErrorMessage()).read(notification.isRead())
                .retryCount(notification.getRetryCount()).retryable(notification.isRetryable())
                .escalated(notification.isEscalated())
                .createdAt(notification.getCreatedAt()).sentAt(notification.getSentAt()).build();
    }
}
