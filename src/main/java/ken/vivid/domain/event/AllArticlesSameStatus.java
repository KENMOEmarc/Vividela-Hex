package ken.vivid.domain.event;

import ken.vivid.domain.dto.ArticleStatus;

public record AllArticlesSameStatus(Long orderId, ArticleStatus status) {
}