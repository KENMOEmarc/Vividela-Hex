package ken.vivid.domain.event;

import java.math.BigDecimal;

public record OrderTotalChanged(Long orderId, BigDecimal previousTotal, BigDecimal newTotal, BigDecimal paidAmount) {
}
