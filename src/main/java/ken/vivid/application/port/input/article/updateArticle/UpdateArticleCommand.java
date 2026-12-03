package ken.vivid.application.port.input.article.updateArticle;

import ken.vivid.domain.dto.ArticleStatus;
import ken.vivid.domain.dto.FabricType;
import ken.vivid.domain.dto.ServiceType;
import ken.vivid.domain.dto.SizeType;

import java.util.List;

public record UpdateArticleCommand(Long id, SizeType size, FabricType fabric, String color,
                                   String distinction, ArticleStatus status, List<ServiceType> services,
                                   boolean canSetAnyStatus) {
    public UpdateArticleCommand(Long id, String size, String fabric, String color, String distinction) {
        this(id, size == null ? null : SizeType.valueOf(size),
                fabric == null ? null : FabricType.valueOf(fabric), color, distinction,
                ArticleStatus.PENDING, null, false);
    }
}
