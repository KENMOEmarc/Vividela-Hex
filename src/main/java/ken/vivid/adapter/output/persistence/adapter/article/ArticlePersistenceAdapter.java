package ken.vivid.adapter.output.persistence.adapter.article;

import ken.vivid.adapter.output.persistence.jpaEntities.article.ArticleJpaEntity;
import ken.vivid.adapter.output.persistence.jpaEntities.article.ArticleServiceLineJpaEntity;
import ken.vivid.adapter.output.persistence.jpaRepositories.article.ArticleJpaRepository;
import ken.vivid.adapter.output.persistence.jpaRepositories.article.ArticleServiceLineJpaRepository;
import ken.vivid.application.port.output.article.DeleteArticle;
import ken.vivid.application.port.output.article.LoadArticle;
import ken.vivid.application.port.output.article.SaveArticle;
import ken.vivid.application.port.output.serviceprice.CheckServicePriceUsage;
import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.ServiceType;
import ken.vivid.domain.entities.article.AppliedService;
import ken.vivid.domain.entities.article.Article;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class ArticlePersistenceAdapter implements LoadArticle, SaveArticle, DeleteArticle, CheckServicePriceUsage {

    private final ArticleJpaRepository repository;
    private final ArticleServiceLineJpaRepository serviceLineRepository;

    @Override
    public Optional<Article> loadById(Long id) {
        return repository.findById(id).map(entity -> toDomain(entity, linesFor(List.of(entity.getId()))
                .getOrDefault(entity.getId(), List.of())));
    }

    @Override
    public List<Article> loadAll() {
        return toDomain(repository.findAll());
    }

    @Override
    public List<Article> loadByOrderId(Long orderId) {
        return toDomain(repository.findByOrderIdOrderByIdAsc(orderId));
    }

    @Override
    public List<Article> loadByOrderIds(Collection<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) return List.of();
        return toDomain(repository.findByOrderIdInOrderByIdAsc(orderIds));
    }

    @Override
    @Transactional
    public Article save(Article article) {
        ArticleJpaEntity saved = repository.save(toEntity(article));
        repository.flush();
        serviceLineRepository.deleteByArticleId(saved.getId());
        List<ArticleServiceLineJpaEntity> lines = IntStream.range(0, article.getServices().size())
                .mapToObj(index -> {
                    AppliedService service = article.getServices().get(index);
                    return ArticleServiceLineJpaEntity.builder()
                            .articleId(saved.getId())
                            .service(service.service())
                            .appliedPrice(service.appliedPrice())
                            .position(index)
                            .build();
                })
                .toList();
        serviceLineRepository.saveAll(lines);
        serviceLineRepository.flush();
        return loadById(saved.getId()).orElseThrow();
    }

    @Override
    @Transactional
    public void delete(Long id) {
        repository.deleteById(id);
    }

    @Override
    public boolean isApplied(ClothingType clothingType, ServiceType service) {
        return repository.existsAppliedService(clothingType, service);
    }

    private List<Article> toDomain(List<ArticleJpaEntity> entities) {
        if (entities.isEmpty()) return List.of();
        Map<Long, List<ArticleServiceLineJpaEntity>> lines = linesFor(
                entities.stream().map(ArticleJpaEntity::getId).toList());
        return entities.stream().map(entity -> toDomain(entity, lines.getOrDefault(entity.getId(), List.of()))).toList();
    }

    private Map<Long, List<ArticleServiceLineJpaEntity>> linesFor(Collection<Long> articleIds) {
        if (articleIds.isEmpty()) return Map.of();
        return serviceLineRepository.findByArticleIdInOrderByArticleIdAscPositionAsc(articleIds).stream()
                .collect(Collectors.groupingBy(ArticleServiceLineJpaEntity::getArticleId));
    }

    private Article toDomain(ArticleJpaEntity entity, List<ArticleServiceLineJpaEntity> lines) {
        List<AppliedService> services = lines.stream()
                .map(service -> new AppliedService(service.getService(), service.getAppliedPrice()))
                .toList();

        return Article.restore(
                entity.getId(),
                entity.getOrderId(),
                entity.getClothingType(),
                entity.getSize(),
                entity.getFabric(),
                entity.getColor(),
                entity.getDistinction(),
                entity.getStatus(),
                services,
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    private ArticleJpaEntity toEntity(Article article) {
        ArticleJpaEntity entity = ArticleJpaEntity.builder()
                .id(article.getId())
                .orderId(article.getOrderId())
                .clothingType(article.getClothingType())
                .size(article.getSize())
                .fabric(article.getFabric())
                .color(article.getColor())
                .distinction(article.getDistinction())
                .status(article.getStatus())
                .createdAt(article.getCreatedAt())
                .updatedAt(article.getUpdatedAt())
                .build();
        return entity;
    }
}
