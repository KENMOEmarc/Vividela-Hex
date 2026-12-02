package ken.vivid.domain.entities.product;

import java.math.BigDecimal;
import java.time.Instant;

public class Stock {
    private final Long id;
    private final Long productId;
    private BigDecimal quantity;
    private final BigDecimal unitPrice;
    private final Instant entryDate;
    private final Instant expirationDate;
    private final Instant createdAt;
    private Instant updatedAt;

    private Stock(Long id, Long productId, BigDecimal quantity, Instant updatedAt,
                  Instant entryDate, BigDecimal unitPrice, Instant expirationDate, Instant createdAt) {
        this.id = id;
        this.productId = productId;
        this.quantity = quantity;
        this.updatedAt = updatedAt;
        this.entryDate = entryDate;
        this.unitPrice = unitPrice;
        this.expirationDate = expirationDate;
        this.createdAt = createdAt;
    }

    public static Stock createStock(Long productId, BigDecimal quantity, Instant now,
                                    Instant entryDate, BigDecimal unitPrice, Instant expirationDate) {
        return build(null, productId, quantity, now, entryDate,
                unitPrice == null ? BigDecimal.ZERO : unitPrice, expirationDate, now);
    }

    public static Stock restoreStock(Long id, Long productId, BigDecimal quantity, Instant updatedAt,
                                     Instant entryDate, BigDecimal unitPrice, Instant expirationDate, Instant createdAt) {
        if (id == null) {
            throw new IllegalArgumentException("ID cannot be null");
        }
        return build(id, productId, quantity, updatedAt, entryDate,
                unitPrice == null ? BigDecimal.ZERO : unitPrice, expirationDate, createdAt);
    }

    private static Stock build(Long id, Long productId, BigDecimal quantity, Instant updatedAt,
                               Instant entryDate, BigDecimal unitPrice, Instant expirationDate, Instant createdAt) {
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Quantity cannot be null or negative");
        }

        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Unit price cannot be null or negative");
        }

        if (entryDate == null) {
            throw new IllegalArgumentException("Entry date cannot be null");
        }

        if (expirationDate != null && expirationDate.isBefore(entryDate)) {
            throw new IllegalArgumentException("Expiration date cannot be before entry date");
        }

        if (updatedAt == null) {
            throw new IllegalArgumentException("Updated at date cannot be null");
        }

        if (updatedAt.isBefore(entryDate)) {
            throw new IllegalArgumentException("Updated at date cannot be before entry date");
        }

        if (productId == null) {
            throw new IllegalArgumentException("Product ID cannot be null");
        }

        return new Stock(id, productId, quantity, updatedAt, entryDate, unitPrice, expirationDate, createdAt);
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public Instant getEntryDate() {
        return entryDate;
    }

    public Instant getExpirationDate() {
        return expirationDate;
    }

    public Long getId() {
        return id;
    }

    public Long getProductId() {
        return productId;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public void setQuantity(BigDecimal quantity) {
        this.quantity = quantity;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}