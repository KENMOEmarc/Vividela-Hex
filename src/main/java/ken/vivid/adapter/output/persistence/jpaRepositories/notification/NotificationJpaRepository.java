package ken.vivid.adapter.output.persistence.jpaRepositories.notification;

import ken.vivid.adapter.output.persistence.jpaEntities.notification.NotificationJpaEntity;
import ken.vivid.domain.entities.notification.NotificationChannel;
import ken.vivid.domain.entities.notification.NotificationStatus;
import ken.vivid.domain.entities.notification.NotificationType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationJpaRepository extends JpaRepository<NotificationJpaEntity, Long> {

    List<NotificationJpaEntity> findByRecipientUserIdAndChannelOrderByCreatedAtDesc(Long recipientUserId,
                                                                                    NotificationChannel channel);

    List<NotificationJpaEntity> findByStatusAndRetryableTrueAndEscalatedFalseAndRetryCountLessThanOrderByIdAsc(
            NotificationStatus status, int retryCount, Pageable pageable);

    List<NotificationJpaEntity> findByStatusAndRetryableTrueAndEscalatedFalseAndRetryCountGreaterThanEqualAndTypeNotOrderByIdAsc(
            NotificationStatus status, int retryCount, NotificationType type, Pageable pageable);
}
