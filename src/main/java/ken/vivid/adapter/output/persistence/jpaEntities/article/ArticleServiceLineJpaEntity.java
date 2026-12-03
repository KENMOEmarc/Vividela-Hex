package ken.vivid.adapter.output.persistence.jpaEntities.article;

import jakarta.persistence.*;
import ken.vivid.domain.dto.ServiceType;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "article_services", uniqueConstraints =
        @UniqueConstraint(name = "uq_article_service", columnNames = {"article_id", "service"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArticleServiceLineJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "article_id", nullable = false)
    private Long articleId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ServiceType service;

    @Column(name = "applied_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal appliedPrice;

    @Column(nullable = false)
    private int position;
}