package ken.vivid.adapter.input.web.payloads.article;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ken.vivid.domain.dto.ArticleStatus;
import ken.vivid.domain.dto.FabricType;
import ken.vivid.domain.dto.ServiceType;
import ken.vivid.domain.dto.SizeType;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class UpdateArticleRequest {
    private SizeType size;
    private FabricType fabric;
    @Size(max = 50) private String color;
    @Size(max = 255) private String distinction;
    @NotNull private ArticleStatus status;
    @Size(min = 1) private List<ServiceType> services;
}

