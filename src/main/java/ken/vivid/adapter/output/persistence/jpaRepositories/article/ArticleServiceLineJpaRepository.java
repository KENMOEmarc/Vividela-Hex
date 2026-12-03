package ken.vivid.adapter.output.persistence.jpaRepositories.article;

import ken.vivid.adapter.output.persistence.jpaEntities.article.ArticleServiceLineJpaEntity;
import ken.vivid.domain.dto.ServiceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ArticleServiceLineJpaRepository extends JpaRepository<ArticleServiceLineJpaEntity, Long> {
    List<ArticleServiceLineJpaEntity> findByArticleIdInOrderByArticleIdAscPositionAsc(Collection<Long> articleIds);

    List<ArticleServiceLineJpaEntity> findByService(ServiceType service);

    @Modifying
    @Query("delete from ArticleServiceLineJpaEntity line where line.articleId = :articleId")
    void deleteByArticleId(@Param("articleId") Long articleId);
}