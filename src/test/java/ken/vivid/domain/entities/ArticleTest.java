package ken.vivid.domain.entities;

import ken.vivid.domain.dto.ArticleStatus;
import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.FabricType;
import ken.vivid.domain.dto.ServiceType;
import ken.vivid.domain.dto.SizeType;
import ken.vivid.domain.entities.article.Article;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static ken.vivid.support.ArticleTestBuilder.anArticle;
import static ken.vivid.support.ArticleTestBuilder.applied;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ArticleTest {

    private static final Instant UPDATED_AT = Instant.parse("2026-02-01T00:00:00Z");

    @Test
    void creationRequiresSizeAndFabric() {
        assertThatThrownBy(() -> Article.create(null, 10L, ClothingType.SHIRT, null,
                FabricType.COTTON, null, null, ArticleStatus.PENDING,
                List.of(applied(ServiceType.WASH, "500")), UPDATED_AT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Size");

        assertThatThrownBy(() -> Article.create(null, 10L, ClothingType.SHIRT, SizeType.M,
                null, null, null, ArticleStatus.PENDING,
                List.of(applied(ServiceType.WASH, "500")), UPDATED_AT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Fabric");
    }

    @Test
    void replacesServicesAsAnAtomicSetAndUpdatesTimestamp() {
        Article article = anArticle().withStatus(ArticleStatus.WASHING).build();

        article.replaceServices(List.of(applied(ServiceType.IRON, "300")), UPDATED_AT);

        assertThat(article.getServices()).containsExactly(applied(ServiceType.IRON, "300"));
        assertThat(article.getUpdatedAt()).isEqualTo(UPDATED_AT);
    }

    @Test
    void rejectsEmptyOrDuplicateReplacementWithoutChangingCurrentServices() {
        Article article = anArticle().build();
        var originalServices = article.getServices();

        assertThatThrownBy(() -> article.replaceServices(List.of(), UPDATED_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> article.replaceServices(List.of(
                applied(ServiceType.IRON, "300"), applied(ServiceType.IRON, "400")), UPDATED_AT))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(article.getServices()).isEqualTo(originalServices);
    }

    @Test
    void identicalStatusIsANoOp() {
        Article article = anArticle().build();
        Instant originalUpdatedAt = article.getUpdatedAt();

        article.changeStatus(ArticleStatus.PENDING, false, UPDATED_AT);

        assertThat(article.getUpdatedAt()).isEqualTo(originalUpdatedAt);
    }
}