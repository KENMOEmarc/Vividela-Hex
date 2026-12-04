package ken.vivid.application.service.order;

import ken.vivid.application.port.input.order.ticket.GenerateOrderTicketUseCase;
import ken.vivid.application.port.output.article.LoadArticle;
import ken.vivid.application.port.output.order.LoadOrder;
import ken.vivid.application.port.output.order.RenderOrderTicket;
import ken.vivid.application.port.output.payment.LoadPayment;
import ken.vivid.domain.entities.order.Order;
import ken.vivid.domain.entities.payment.PaymentStatus;
import ken.vivid.domain.exception.ResourceNotFoundException;

import java.math.BigDecimal;
import java.util.EnumSet;

public class OrderTicketService implements GenerateOrderTicketUseCase {

    private static final EnumSet<PaymentStatus> COMPLETED_STATUS = EnumSet.of(PaymentStatus.COMPLETED);

    private final LoadOrder loadOrder;
    private final LoadArticle loadArticle;
    private final LoadPayment loadPayment;
    private final RenderOrderTicket renderOrderTicket;

    public OrderTicketService(LoadOrder loadOrder, LoadArticle loadArticle, LoadPayment loadPayment,
                              RenderOrderTicket renderOrderTicket) {
        this.loadOrder = loadOrder;
        this.loadArticle = loadArticle;
        this.loadPayment = loadPayment;
        this.renderOrderTicket = renderOrderTicket;
    }

    @Override
    public byte[] generate(Long orderId) {
        Order order = loadOrder.loadOrderById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found : " + orderId));
        BigDecimal paid = loadPayment.sumAmountByOrderIdAndStatusIn(orderId, COMPLETED_STATUS);
        return renderOrderTicket.render(order, loadArticle.loadByOrderId(orderId), paid);
    }
}
