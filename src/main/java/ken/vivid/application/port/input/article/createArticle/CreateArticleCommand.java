package ken.vivid.application.port.input.article.createArticle;

import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.ArticleStatus;
import ken.vivid.domain.dto.FabricType;
import ken.vivid.domain.dto.SizeType;
import ken.vivid.domain.dto.ServiceType;

import java.util.List;

public record CreateArticleCommand(Long orderId, ClothingType clothingType, SizeType size, FabricType fabric,
                                   String color, String distinction, ArticleStatus status,
                                   List<ServiceType> services) {
    public CreateArticleCommand(Long orderId, ClothingType clothingType, String size, String fabric,
                                String color, String distinction, List<ServiceType> services) {
        this(orderId, clothingType, size == null ? null : SizeType.valueOf(size),
                fabric == null ? null : FabricType.valueOf(fabric), color, distinction, null, services);
    }
}
