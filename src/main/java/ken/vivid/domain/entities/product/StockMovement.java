package ken.vivid.domain.entities.product;

import ken.vivid.domain.dto.MovementType;

import java.math.BigDecimal;
import java.time.Instant;

public class StockMovement {
    private final Long id;
    private final Long stockId;
    private final Long userId;
    private BigDecimal quantity;
    private MovementType movementType;
    private String notes;
    private Instant movementDate;

    private StockMovement(Long id, Long stockId, Long userId, BigDecimal quantity,
                          MovementType movementType, String notes, Instant movementDate) {
        this.id = id;
        this.stockId = stockId;
        this.userId = userId;
        this.quantity = quantity;
        this.movementType = movementType;
        this.notes = notes;
        this.movementDate = movementDate;
    }

    public static StockMovement createStockMovement(Long stockId, Long userId, BigDecimal quantity,
                                                    MovementType movementType, String notes, Instant movementDate) {
        return build(null, stockId, userId, quantity, movementType, notes, movementDate);
    }

    public static StockMovement restoreStockMovement(Long id, Long stockId, Long userId, BigDecimal quantity,
                                                     MovementType movementType, String notes, Instant movementDate) {
        if (id == null) {
            throw new IllegalArgumentException("ID cannot be null");
        }
        return build(id, stockId, userId, quantity, movementType, notes, movementDate);
    }

    private static StockMovement build(Long id, Long stockId, Long userId, BigDecimal quantity,
                                       MovementType movementType, String notes, Instant movementDate) {
        if (stockId == null) {
            throw new IllegalArgumentException("Stock ID cannot be null");
        }
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        if (quantity == null) {
            throw new IllegalArgumentException("Quantity cannot be null");
        }
        if (movementType == null) {
            throw new IllegalArgumentException("Movement type cannot be null");
        }
        if (quantity.signum() < 0 && movementType != MovementType.ADJUSTMENT) {
            throw new IllegalArgumentException("Quantity cannot be negative unless it is an adjustment");
        }
        if (notes == null || notes.isBlank()) {
            throw new IllegalArgumentException("Notes cannot be null or blank");
        }
        if (movementDate == null) {
            throw new IllegalArgumentException("Movement date cannot be null");
        }

        return new StockMovement(id, stockId, userId, quantity, movementType, notes, movementDate);
    }

    public Long getId() {
        return id;
    }

    public Long getStockId() {
        return stockId;
    }

    public Long getUserId() {
        return userId;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public MovementType getMovementType() {
        return movementType;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getMovementDate() {
        return movementDate;
    }
}