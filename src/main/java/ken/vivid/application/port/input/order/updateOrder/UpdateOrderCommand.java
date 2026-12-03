package ken.vivid.application.port.input.order.updateOrder;

import ken.vivid.domain.dto.MovementType;
import java.math.BigDecimal;
import java.time.LocalDate;

public record UpdateOrderCommand(Long orderId, LocalDate expectedDeliveryDate, MovementType.OrderStatus status,
                                 String notes, BigDecimal discountAmount) {}
