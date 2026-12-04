package ken.vivid.application.service.article;

import ken.vivid.application.port.output.article.LoadArticle;
import ken.vivid.application.port.output.event.PublishDomainEvent;
import ken.vivid.application.port.output.order.LoadOrder;
import ken.vivid.application.port.output.order.SaveOrder;
import ken.vivid.application.port.output.payment.LoadPayment;
import ken.vivid.domain.dto.ArticleStatus;
import ken.vivid.domain.dto.MovementType;
import ken.vivid.domain.entities.article.Article;
import ken.vivid.domain.entities.order.Order;
import ken.vivid.domain.entities.payment.PaymentStatus;
import ken.vivid.domain.event.OrderStatusChanged;
import ken.vivid.domain.event.OrderTotalChanged;
import ken.vivid.domain.exception.InvalidStateTransitionException;
import ken.vivid.domain.exception.ResourceNotFoundException;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.EnumSet;
import java.util.List;

public class OrderSynchronizer {

    private static final EnumSet<PaymentStatus> COMPLETED_STATUS = EnumSet.of(PaymentStatus.COMPLETED);

    private final LoadOrder loadOrder;
    private final SaveOrder saveOrder;
    private final LoadArticle loadArticle;
    private final LoadPayment loadPayment;
    private final PublishDomainEvent publishDomainEvent;
    private final Clock clock;

    public OrderSynchronizer(LoadOrder loadOrder, SaveOrder saveOrder, LoadArticle loadArticle,
                             LoadPayment loadPayment, PublishDomainEvent publishDomainEvent, Clock clock) {
        this.loadOrder = loadOrder;
        this.saveOrder = saveOrder;
        this.loadArticle = loadArticle;
        this.loadPayment = loadPayment;
        this.publishDomainEvent = publishDomainEvent;
        this.clock = clock;
    }

    public Order synchronize(Long orderId) {
        Order order = loadOrder.loadOrderById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found : " + orderId));
        if (order.isLocked()) {
            throw new InvalidStateTransitionException("Order " + orderId + " is locked and cannot be synchronized");
        }
        List<Article> articles = loadArticle.loadByOrderId(orderId);
        BigDecimal total = articles.stream()
                .map(Article::getTotalPrice)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        boolean allCompleted = !articles.isEmpty() && articles.stream()
                .allMatch(article -> article.getStatus() == ArticleStatus.COMPLETED);
        boolean anyArticleStarted = articles.stream()
                .anyMatch(article -> article.getStatus() != ArticleStatus.PENDING);
        BigDecimal previousTotal = order.getTotalAmount();
        MovementType.OrderStatus previousStatus = order.getStatus();
        BigDecimal completedPayments = loadPayment.sumAmountByOrderIdAndStatusIn(orderId, COMPLETED_STATUS);

        var now = clock.instant();
        order.applyArticlesTotal(total, now);
        order.syncStatusFromArticles(allCompleted, anyArticleStarted, now);
        order.applyCompletedPayments(completedPayments, now);
        Order saved = saveOrder.save(order);

        if (previousTotal.compareTo(total) != 0) {
            publishDomainEvent.publish(new OrderTotalChanged(orderId, previousTotal, total, completedPayments));
        }
        if (previousStatus != saved.getStatus()) {
            publishDomainEvent.publish(new OrderStatusChanged(orderId, previousStatus, saved.getStatus()));
        }
        return saved;
    }
}
