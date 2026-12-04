package ken.vivid.application.service.article;

import ken.vivid.application.port.output.article.LoadArticle;
import ken.vivid.application.port.output.event.PublishDomainEvent;
import ken.vivid.application.port.output.payment.LoadPayment;
import ken.vivid.application.port.output.order.LoadOrder;
import ken.vivid.application.port.output.order.SaveOrder;
import ken.vivid.domain.dto.ArticleStatus;
import ken.vivid.domain.dto.MovementType;
import ken.vivid.domain.entities.order.Order;
import ken.vivid.domain.entities.payment.PaymentStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static ken.vivid.support.ArticleTestBuilder.anArticle;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class OrderSynchronizerMixedStatusTest {

    @Mock
    private LoadOrder loadOrder;
    @Mock
    private SaveOrder saveOrder;
    @Mock
    private LoadArticle loadArticle;
    @Mock
    private LoadPayment loadPayment;
    @Mock
    private PublishDomainEvent publishDomainEvent;
    @Mock
    private Clock clock;
    @InjectMocks
    private OrderSynchronizer synchronizer;

    @Test
    void completedAndPendingArticlesKeepOrderInProgress() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        Order order = Order.create(10L, 7L, LocalDate.of(2026, 1, 1), null, null,
                MovementType.OrderStatus.READY, PaymentStatus.PENDING, null,
                new BigDecimal("500"), BigDecimal.ZERO, now, now);
        given(loadOrder.loadOrderById(10L)).willReturn(Optional.of(order));
        given(loadArticle.loadByOrderId(10L)).willReturn(List.of(
                anArticle().withStatus(ArticleStatus.COMPLETED).build(), anArticle().withId(2L).build()));
        given(clock.instant()).willReturn(now);
        given(loadPayment.sumAmountByOrderIdAndStatusIn(any(), any())).willReturn(BigDecimal.ZERO);
        given(saveOrder.save(order)).willReturn(order);

        synchronizer.synchronize(10L);

        assertThat(order.getStatus()).isEqualTo(MovementType.OrderStatus.IN_PROGRESS);
    }
}