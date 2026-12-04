package ken.vivid.domain.event;

import ken.vivid.domain.dto.MovementType;

public record OrderStatusChanged(Long orderId, MovementType.OrderStatus previousStatus,
                                 MovementType.OrderStatus newStatus) {
}
