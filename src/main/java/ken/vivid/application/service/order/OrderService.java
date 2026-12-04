package ken.vivid.application.service.order;

import ken.vivid.application.port.output.TransactionRunner;
import ken.vivid.application.port.output.event.PublishDomainEvent;
import ken.vivid.application.port.output.payment.LoadPayment;
import ken.vivid.domain.exception.InvalidRequestException;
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
import ken.vivid.domain.event.OrderCreated;
import ken.vivid.domain.event.OrderStatusChanged;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;

public class OrderService implements CreateOrderUseCase, GetOrderUseCase,
        UpdateOrderUseCase, DeleteOrderUseCase {

    private static final EnumSet<PaymentStatus> COMPLETED_STATUS = EnumSet.of(PaymentStatus.COMPLETED);

    private final LoadOrder loadOrder;
    private final SaveOrder saveOrder;
    private final DeleteOrder deleteOrder;
    private final LoadPayment loadPayment;
    private final TransactionRunner transactionRunner;
    private final PublishDomainEvent publishDomainEvent;
    private final Clock clock;

    public OrderService(LoadOrder loadOrder, SaveOrder saveOrder, DeleteOrder deleteOrder,
                        LoadPayment loadPayment, TransactionRunner transactionRunner,
                        PublishDomainEvent publishDomainEvent, Clock clock) {
        this.clock = clock;
        this.loadOrder = loadOrder;
        this.saveOrder = saveOrder;
        this.deleteOrder = deleteOrder;
        this.loadPayment = loadPayment;
        this.transactionRunner = transactionRunner;
        this.publishDomainEvent = publishDomainEvent;
    }

    @Override
    public Order create(CreateOrderCommand command) {
        Instant now = clock.instant();
        return transactionRunner.inTransaction(() -> {
            Order saved = saveOrder.save(Order.create(null, command.clientId(), LocalDate.now(clock),
                    command.expectedDeliveryDate(), null, MovementType.OrderStatus.RECEIVED,
                    PaymentStatus.PENDING, command.notes(),
                    amount(command.totalAmount()), amount(command.discountAmount()), now, now));
            publishDomainEvent.publish(new OrderCreated(saved.getId()));
            return saved;
        });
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
        return transactionRunner.inTransaction(() -> {
            Order target = lockedOrder(command.orderId());
            if (target.isLocked()) {
                throw new InvalidStateTransitionException(
                        "Order " + command.orderId() + " is " + target.getStatus() + " and cannot be changed");
            }
            MovementType.OrderStatus next = command.status();
            if (next != null && next != MovementType.OrderStatus.DELIVERED
                    && next != MovementType.OrderStatus.CANCELLED) {
                throw new InvalidRequestException(
                        "Order status can only be set to DELIVERED or CANCELLED; other statuses follow the articles");
            }

            Instant now = clock.instant();
            MovementType.OrderStatus previousStatus = target.getStatus();
            target.updateDetails(command.expectedDeliveryDate(), command.notes(),
                    amount(command.discountAmount()), now);
            if (next == MovementType.OrderStatus.DELIVERED) {
                requireCompletePayment(target);
                target.markDelivered(LocalDate.now(clock), now);
            } else if (next == MovementType.OrderStatus.CANCELLED) {
                target.markCancelled(now);
            }
            Order saved = saveOrder.save(target);
            if (previousStatus != saved.getStatus()) {
                publishDomainEvent.publish(new OrderStatusChanged(saved.getId(), previousStatus, saved.getStatus()));
            }
            return saved;
        });
    }

    @Override
    public void delete(Long id) {
        transactionRunner.inTransaction(() -> {
            lockedOrder(id);
            if (!loadPayment.loadByOrderId(id).isEmpty()) {
                throw new InvalidStateTransitionException(
                        "Order " + id + " has payments and cannot be deleted");
            }
            deleteOrder.delete(id);
        });
    }

    private Order lockedOrder(Long id) {
        return loadOrder.lockById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found : " + id));
    }

    private void requireCompletePayment(Order order) {
        BigDecimal completed = loadPayment.sumAmountByOrderIdAndStatusIn(order.getId(), COMPLETED_STATUS);
        if (!order.isCoveredBy(completed)) {
            throw new InvalidStateTransitionException("Order " + order.getId()
                    + " cannot be delivered: completed payments (" + completed
                    + ") do not cover the net amount due (" + order.getNetAmountDue() + ")");
        }
    }

    private BigDecimal amount(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
