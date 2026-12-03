package ken.vivid.acceptance;

import ken.vivid.adapter.output.persistence.adapter.product.ProductPersistenceAdapter;
import ken.vivid.adapter.output.persistence.adapter.product.StockPersistenceAdapter;
import ken.vivid.adapter.output.persistence.jpaEntities.product.ProductJpaEntity;
import ken.vivid.adapter.output.persistence.jpaEntities.product.StockJpaEntity;
import ken.vivid.adapter.output.persistence.jpaRepositories.product.ProductJpaRepository;
import ken.vivid.adapter.output.persistence.jpaRepositories.product.StockJpaRepository;
import ken.vivid.application.port.output.TransactionRunner;
import ken.vivid.domain.dto.MeasurementUnit;
import ken.vivid.domain.exception.product.ProductInUseException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
@SpringBootTest(webEnvironment = WebEnvironment.NONE)
class ProductStockPersistenceIT {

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
    private ProductJpaRepository productJpaRepository;
    @Autowired
    private StockJpaRepository stockJpaRepository;
    @Autowired
    private ProductPersistenceAdapter productAdapter;
    @Autowired
    private StockPersistenceAdapter stockAdapter;
    @Autowired
    private TransactionRunner transactionRunner;

    @Test
    void deletingAProductUsedByAStockBatchIsReportedAsProductInUse() {
        ProductJpaEntity product = saveProduct("Flour used by batch");
        stockJpaRepository.save(StockJpaEntity.builder()
                .productId(product.getId())
                .currentQuantity(BigDecimal.TEN)
                .unitPrice(BigDecimal.ONE)
                .entryDate(LocalDate.of(2025, 1, 1))
                .createdAt(Instant.parse("2025-01-01T00:00:00Z"))
                .updatedAt(Instant.parse("2025-01-01T00:00:00Z"))
                .build());

        Long productId = product.getId();
        assertThatThrownBy(() -> productAdapter.delete(productId))
                .isInstanceOf(ProductInUseException.class);
        assertThat(productJpaRepository.findById(productId)).isPresent();
    }

    @Test
    void debitSucceedsWhileBatchHoldsEnoughStockAndRefusesOtherwise() {
        ProductJpaEntity product = saveProduct("Sugar debit");
        StockJpaEntity batch = stockJpaRepository.save(StockJpaEntity.builder()
                .productId(product.getId())
                .currentQuantity(new BigDecimal("5.00"))
                .unitPrice(BigDecimal.ONE)
                .entryDate(LocalDate.of(2025, 1, 1))
                .createdAt(Instant.parse("2025-01-01T00:00:00Z"))
                .updatedAt(Instant.parse("2025-01-01T00:00:00Z"))
                .build());
        Instant now = Instant.parse("2025-02-01T00:00:00Z");

        transactionRunner.inTransaction(() -> {
            assertThat(stockAdapter.debit(batch.getId(), new BigDecimal("3.00"), now)).isTrue();
            assertThat(stockAdapter.debit(batch.getId(), new BigDecimal("3.00"), now)).isFalse();
        });

        StockJpaEntity reloaded = stockJpaRepository.findById(batch.getId()).orElseThrow();
        assertThat(reloaded.getCurrentQuantity()).isEqualByComparingTo("2.00");
        assertThat(reloaded.getUpdatedAt()).isEqualTo(now);
    }

    private ProductJpaEntity saveProduct(String name) {
        Instant created = Instant.now().minusSeconds(3600).atZone(ZoneOffset.UTC).toInstant();
        return productJpaRepository.save(ProductJpaEntity.builder()
                .name(name)
                .thresholdValue(BigDecimal.ONE)
                .measurementUnit(MeasurementUnit.KG)
                .createdAt(created)
                .updatedAt(created)
                .build());
    }
}
