package ken.vivid.acceptance;

import ken.vivid.adapter.output.persistence.adapter.article.ArticlePersistenceAdapter;
import ken.vivid.adapter.output.persistence.adapter.article.ServicePricePersistenceAdapter;
import ken.vivid.domain.dto.ArticleStatus;
import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.FabricType;
import ken.vivid.domain.dto.ServiceType;
import ken.vivid.domain.dto.SizeType;
import ken.vivid.domain.entities.article.AppliedService;
import ken.vivid.domain.entities.article.Article;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Applies the Flyway baseline to a real MySQL and checks that the schema
 * matches the JPA entities (ddl-auto: validate, as in the prod profile).
 */
@Testcontainers
@SpringBootTest(webEnvironment = WebEnvironment.NONE)
class SchemaMigrationIT {

    @Container
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ArticlePersistenceAdapter articlePersistenceAdapter;

    @Autowired
    private ServicePricePersistenceAdapter servicePricePersistenceAdapter;

    @BeforeEach
    void prepareOrder() {
        jdbcTemplate.update("DELETE FROM orders WHERE id = 1");
        jdbcTemplate.update("DELETE FROM users WHERE id = 1");
        jdbcTemplate.update("INSERT INTO users (id, role, first_name, last_name, user_name, email, phone, " +
                "password, loyalty_points, is_active) VALUES (1, 'CUSTOMER', 'Test', 'Client', 'test-client', " +
                "'test-client@example.test', '5550100', 'encoded', 0, b'1')");
        jdbcTemplate.update("INSERT INTO orders (id, client_user_id, deposit_date, status, payment_status, " +
                "total_amount, discount_amount, created_at, updated_at) VALUES (1, 1, '2026-01-01', " +
                "'RECEIVED', 'PENDING', 0, 0, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6))");
    }

    @Test
    void flywayBaselineCreatesTheTables() throws Exception {
        try (Connection connection = dataSource.getConnection();
             ResultSet tables = connection.getMetaData().getTables(null, null, "stocks", new String[]{"TABLE"})) {
            assertThat(tables.next()).isTrue();
        }
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM service_prices", Integer.class)).isEqualTo(108);
    }

    @Test
    void servicePriceSeedMapsEnumsAndEnforcesUniquePair() {
        var price = servicePricePersistenceAdapter
                .loadActiveByClothingTypeAndService(ClothingType.SHIRT, ServiceType.WASH)
                .orElseThrow();
        assertThat(price.getClothingType()).isEqualTo(ClothingType.SHIRT);
        assertThat(price.getService()).isEqualTo(ServiceType.WASH);

        assertThatThrownBy(() -> jdbcTemplate.update("INSERT INTO service_prices " +
                        "(clothing_type, service, price, active) VALUES ('SHIRT', 'WASH', 500, b'1')"))
                .isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
    }

    @Test
    void replacingArticleServiceLinesDoesNotViolateUniqueConstraint() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        Article article = Article.create(null, 1L, ClothingType.SHIRT, SizeType.M, FabricType.COTTON,
                "#Blue", null, ArticleStatus.PENDING,
                List.of(new AppliedService(ServiceType.WASH, new BigDecimal("500")),
                        new AppliedService(ServiceType.IRON, new BigDecimal("300"))), now);
        Article saved = articlePersistenceAdapter.save(article);

        saved.replaceServices(List.of(
                new AppliedService(ServiceType.WASH, new BigDecimal("500")),
                new AppliedService(ServiceType.DRY_CLEAN, new BigDecimal("1500"))), now.plusSeconds(1));
        Article updated = articlePersistenceAdapter.save(saved);

        assertThat(updated.getServices()).containsExactly(
                new AppliedService(ServiceType.WASH, new BigDecimal("500")),
                new AppliedService(ServiceType.DRY_CLEAN, new BigDecimal("1500")));
        assertThat(articlePersistenceAdapter.isApplied(ClothingType.SHIRT, ServiceType.WASH)).isTrue();
    }
}
