package ken.vivid.adapter.output.persistence.jpaRepositories.notification;

import ken.vivid.adapter.output.persistence.jpaEntities.notification.NotificationJpaEntity;
import ken.vivid.domain.entities.notification.NotificationChannel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationJpaRepository extends JpaRepository<NotificationJpaEntity, Long> {

    List<NotificationJpaEntity> findByRecipientUserIdAndChannelOrderByCreatedAtDesc(Long recipientUserId,
                                                                                    NotificationChannel channel);
}
