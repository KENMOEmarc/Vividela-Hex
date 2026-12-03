package ken.vivid.adapter.input.web.dto;

import java.math.BigDecimal;

public record ProductStockDto(Long productId, BigDecimal totalQuantity) {
}
