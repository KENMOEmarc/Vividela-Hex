package ken.vivid.adapter.input.web.payloads.article;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.ArticleStatus;
import ken.vivid.domain.dto.FabricType;
import ken.vivid.domain.dto.SizeType;
import ken.vivid.domain.dto.ServiceType;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class CreateArticleRequest {
    @NotNull private ClothingType clothingType;
    @NotNull private SizeType size;
    @NotNull private FabricType fabric;
    @Size(max = 50) private String color;
    @Size(max = 255) private String distinction;
    private ArticleStatus status;
    @NotNull @Size(min = 1) private List<ServiceType> services;
}

