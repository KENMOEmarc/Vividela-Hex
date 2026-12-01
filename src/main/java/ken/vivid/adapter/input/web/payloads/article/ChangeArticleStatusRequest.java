package ken.vivid.adapter.input.web.payloads.article;

import jakarta.validation.constraints.NotNull;
import ken.vivid.domain.dto.ArticleStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ChangeArticleStatusRequest {
    @NotNull private ArticleStatus status;
}

