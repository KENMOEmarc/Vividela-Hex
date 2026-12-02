package ken.vivid.adapter.output.persistence.jpaRepositories.product;

import ken.vivid.adapter.output.persistence.jpaEntities.product.StockJpaEntity;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface StockJpaRepository extends JpaRepository<StockJpaEntity, Long> {

    List<StockJpaEntity> findByProductIdAndCurrentQuantityGreaterThanOrderByExpirationDateAsc(
            Long productId, BigDecimal quantity);

    @Query("SELECT COALESCE(SUM(s.currentQuantity), 0) FROM StockJpaEntity s WHERE s.productId = :productId")
    BigDecimal sumCurrentQuantityByProductId(@Param("productId") Long productId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE StockJpaEntity s SET s.currentQuantity = s.currentQuantity - :quantity, s.updatedAt = :now " +
            "WHERE s.id = :id AND s.currentQuantity >= :quantity")
    int debit(@Param("id") Long id, @Param("quantity") BigDecimal quantity, @Param("now") Instant now);
}
