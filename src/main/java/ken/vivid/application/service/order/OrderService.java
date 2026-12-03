package ken.vivid.application.service.order;

import ken.vivid.domain.exception.InvalidStateTransitionException;
import ken.vivid.domain.exception.ResourceNotFoundException;
import ken.vivid.application.port.input.order.*;
import ken.vivid.application.port.input.order.createOrder.CreateOrderCommand;
import ken.vivid.application.port.input.order.createOrder.CreateOrderUseCase;
import ken.vivid.application.port.input.order.updateOrder.UpdateOrderCommand;
import ken.vivid.application.port.input.order.updateOrder.UpdateOrderUseCase;
import ken.vivid.application.port.output.order.DeleteOrder;
import ken.vivid.application.port.output.order.LoadOrder;
import ken.vivid.application.port.output.order.SaveOrder;
import ken.vivid.domain.dto.MovementType;
import ken.vivid.domain.entities.order.Order;
import ken.vivid.domain.entities.payment.PaymentStatus;
import ken.vivid.application.service.article.OrderSynchronizer;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public class OrderService implements CreateOrderUseCase, GetOrderUseCase,
        UpdateOrderUseCase, DeleteOrderUseCase {
    private final LoadOrder loadOrder;
    private final SaveOrder saveOrder;
    private final DeleteOrder deleteOrder;
    private final OrderSynchronizer orderSynchronizer;
    private final Clock clock;

    public OrderService(LoadOrder loadOrder, SaveOrder saveOrder, DeleteOrder deleteOrder,
                        OrderSynchronizer orderSynchronizer, Clock clock) {
        this.clock = clock;
        this.loadOrder = loadOrder;
        this.saveOrder = saveOrder;
        this.deleteOrder = deleteOrder;
        this.orderSynchronizer = orderSynchronizer;
    }

    @Override
    public Order create(CreateOrderCommand command) {
        Instant now = clock.instant();
        return saveOrder.save(Order.create(null, command.clientId(), LocalDate.now(clock),
                command.expectedDeliveryDate(), null, MovementType.OrderStatus.RECEIVED,
                PaymentStatus.PENDING, command.notes(),
                amount(command.totalAmount()), amount(command.discountAmount()), now, now));
    }

    @Override
    public Order getById(Long id) {
        return loadOrder.loadOrderById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found : " + id));
    }

    @Override
    public List<Order> getAll() { return loadOrder.loadOrderAll(); }

    @Override
    public List<Order> getByClientId(Long clientId) { return loadOrder.loadOrderByClientId(clientId); }

    @Override
    public Order update(UpdateOrderCommand command) {
        Order target = getById(command.orderId());
        validateTransition(target.getStatus(), command.status());
        target.update(command.expectedDeliveryDate(), command.status(), command.paymentStatus(),
                command.notes(), command.totalAmount(), command.discountAmount(), clock.instant());
        Order saved = saveOrder.save(target);
        return target.isLocked() ? saved : orderSynchronizer.synchronize(command.orderId());
    }

    @Override
    public void delete(Long id) {
        deleteOrder.delete(id);
    }

    private void validateTransition(MovementType.OrderStatus current, MovementType.OrderStatus next) {
        if (next == null || current == MovementType.OrderStatus.DELIVERED && next != MovementType.OrderStatus.DELIVERED
                || current == MovementType.OrderStatus.CANCELLED && next != MovementType.OrderStatus.CANCELLED) {
            throw new InvalidStateTransitionException("Invalid order status transition: " + current + " -> " + next);
        }
    }

    private BigDecimal amount(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
