package ken.vivid.adapter.output.persistence.jpaRepositories.order;

import ken.vivid.adapter.output.persistence.jpaEntities.order.OrderJpaEntity;
import ken.vivid.domain.entities.order.Order;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface OrderJpaRepository extends JpaRepository<OrderJpaEntity, Long> {
    List<OrderJpaEntity> findByClientIdOrderByOrderDateDesc(Long clientId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM OrderJpaEntity o WHERE o.id = :id")
    Optional<OrderJpaEntity> findLockedById(@Param("id") Long id);

}
