package ken.vivid.adapter.input.web.payloads.article;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.ServiceType;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class CreateArticleRequest {
    @NotNull private Long orderId;
    @NotNull private ClothingType clothingType;
    @Size(max = 20) private String size;
    @Size(max = 50) private String fabric;
    @Size(max = 50) private String color;
    @Size(max = 255) private String distinction;
    @NotNull private List<ServiceType> services;
}

