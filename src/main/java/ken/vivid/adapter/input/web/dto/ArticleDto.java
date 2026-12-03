package ken.vivid.adapter.input.web.dto;

import ken.vivid.domain.dto.ArticleStatus;
import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.FabricType;
import ken.vivid.domain.dto.SizeType;
import ken.vivid.domain.dto.ServiceType;
import ken.vivid.domain.entities.article.Article;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ArticleDto(Long id,
                         Long orderId,
                         ClothingType clothingType,
                         SizeType size,
                         String sizeName,
                         FabricType fabric,
                         String color,
                         String distinction,
                         ArticleStatus status,
                         List<AppliedServiceDto> services,
                         BigDecimal totalPrice,
                         Instant createdAt,
                         Instant updatedAt) {

    public static ArticleDto from(Article article) {
        List<AppliedServiceDto> services = article.getServices().stream()
                .map(applied -> new AppliedServiceDto(applied.service(), applied.appliedPrice()))
                .toList();
        return new ArticleDto(article.getId(), article.getOrderId(), article.getClothingType(),
                article.getSize(), article.getSize() == null ? null : article.getSize().name(),
                article.getFabric(), article.getColor(), article.getDistinction(),
                article.getStatus(), services, article.getTotalPrice(), article.getCreatedAt(), article.getUpdatedAt());
    }

    public record AppliedServiceDto(ServiceType service, BigDecimal appliedPrice) {}
}

