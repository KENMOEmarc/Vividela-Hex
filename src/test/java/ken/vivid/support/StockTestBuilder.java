package ken.vivid.support;

import ken.vivid.domain.entities.product.Stock;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** Test builder for {@link Stock} (stock batch). */
public final class StockTestBuilder {

    private Long id = 1L;
    private Long productId = 1L;
    private BigDecimal quantity = BigDecimal.TEN;
    private BigDecimal unitPrice = new BigDecimal("100");
    private Instant entryDate = Instant.now().minus(1, ChronoUnit.DAYS);
    private Instant updatedAt = Instant.now();
    private Instant expirationDate = Instant.now().plus(30, ChronoUnit.DAYS);

    private StockTestBuilder() {
    }

    public static StockTestBuilder aBatch() {
        return new StockTestBuilder();
    }

    public StockTestBuilder withId(Long id) {
        this.id = id;
        return this;
    }

    public StockTestBuilder withProductId(Long productId) {
        this.productId = productId;
        return this;
    }

    public StockTestBuilder withQuantity(BigDecimal quantity) {
        this.quantity = quantity;
        return this;
    }

    public StockTestBuilder withQuantity(String quantity) {
        return withQuantity(new BigDecimal(quantity));
    }

    public StockTestBuilder withUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
        return this;
    }

    public StockTestBuilder withEntryDate(Instant entryDate) {
        this.entryDate = entryDate;
        return this;
    }

    public StockTestBuilder withUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
        return this;
    }

    public StockTestBuilder withExpirationDate(Instant expirationDate) {
        this.expirationDate = expirationDate;
        return this;
    }

    public StockTestBuilder withoutExpirationDate() {
        this.expirationDate = null;
        return this;
    }

    public StockTestBuilder expiringInDays(int i) {
        expirationDate = expirationDate.plus(i, ChronoUnit.DAYS);
        return this;
    }

    public Stock build() {
        return Stock.restoreStock(id, productId, quantity, updatedAt, entryDate,
                unitPrice, expirationDate, updatedAt);
    }
}