package ken.vivid.adapter.output.persistence.jpaRepositories.article;

import ken.vivid.adapter.output.persistence.jpaEntities.article.ArticleJpaEntity;
import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.ServiceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ArticleJpaRepository extends JpaRepository<ArticleJpaEntity, Long> {
    List<ArticleJpaEntity> findByOrderIdOrderByIdAsc(Long orderId);
    List<ArticleJpaEntity> findByOrderIdInOrderByIdAsc(Collection<Long> orderIds);

    @Query("SELECT CASE WHEN COUNT(line) > 0 THEN true ELSE false END " +
            "FROM ArticleServiceLineJpaEntity line, ArticleJpaEntity article " +
            "WHERE article.id = line.articleId AND article.clothingType = :clothingType " +
            "AND line.service = :service")
    boolean existsAppliedService(@Param("clothingType") ClothingType clothingType,
                                 @Param("service") ServiceType service);
}
