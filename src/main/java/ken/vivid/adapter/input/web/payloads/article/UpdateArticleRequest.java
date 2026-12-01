package ken.vivid.adapter.input.web.payloads.article;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateArticleRequest {
    @Size(max = 20) private String size;
    @Size(max = 50) private String fabric;
    @Size(max = 50) private String color;
    @Size(max = 255) private String distinction;
}

