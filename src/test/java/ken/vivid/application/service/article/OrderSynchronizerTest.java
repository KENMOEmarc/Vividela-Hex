package ken.vivid.application.service.article;

import ken.vivid.application.port.output.article.LoadArticle;
import ken.vivid.application.port.output.order.LoadOrder;
import ken.vivid.application.port.output.order.SaveOrder;
import ken.vivid.domain.dto.ArticleStatus;
import ken.vivid.domain.dto.MovementType;
import ken.vivid.domain.entities.article.Article;
import ken.vivid.domain.entities.order.Order;
import ken.vivid.domain.entities.payment.PaymentStatus;
import ken.vivid.domain.exception.InvalidStateTransitionException;
import ken.vivid.domain.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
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
import static ken.vivid.support.ArticleTestBuilder.applied;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class OrderSynchronizerTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Mock
    private LoadOrder loadOrder;
    @Mock
    private SaveOrder saveOrder;
    @Mock
    private LoadArticle loadArticle;
    @Mock
    private Clock clock;
    @InjectMocks
    private OrderSynchronizer orderSynchronizer;

    @BeforeEach
    void setClock() {
        lenient().when(clock.instant()).thenReturn(NOW);
    }

    @Test
    void recalculatesTotalAndProcessingStatusFromArticles() {
        Order order = anOrder(MovementType.OrderStatus.RECEIVED, PaymentStatus.PENDING);
        Article washing = anArticle().withStatus(ArticleStatus.WASHING)
                .withServices(List.of(applied(ken.vivid.domain.dto.ServiceType.WASH, "500"))).build();
        Article pending = anArticle().withId(2L)
                .withServices(List.of(applied(ken.vivid.domain.dto.ServiceType.IRON, "250"))).build();
        given(loadOrder.loadOrderById(10L)).willReturn(Optional.of(order));
        given(loadArticle.loadByOrderId(10L)).willReturn(List.of(washing, pending));
        given(saveOrder.save(order)).willReturn(order);

        Order synchronizedOrder = orderSynchronizer.synchronize(10L);

        assertThat(synchronizedOrder.getTotalAmount()).isEqualByComparingTo("750.00");
        assertThat(synchronizedOrder.getStatus()).isEqualTo(MovementType.OrderStatus.IN_PROGRESS);
        verify(saveOrder).save(order);
    }

    @Test
    void marksOrderReadyWhenEveryArticleIsCompleted() {
        Order order = anOrder(MovementType.OrderStatus.IN_PROGRESS, PaymentStatus.PENDING);
        given(loadOrder.loadOrderById(10L)).willReturn(Optional.of(order));
        given(loadArticle.loadByOrderId(10L)).willReturn(List.of(
                anArticle().withStatus(ArticleStatus.COMPLETED).build(),
                anArticle().withId(2L).withStatus(ArticleStatus.COMPLETED).build()));
        given(saveOrder.save(order)).willReturn(order);

        orderSynchronizer.synchronize(10L);

        assertThat(order.getStatus()).isEqualTo(MovementType.OrderStatus.READY);
    }

    @Test
    void rejectsSynchronizationForLockedOrders() {
        given(loadOrder.loadOrderById(10L)).willReturn(Optional.of(
                anOrder(MovementType.OrderStatus.IN_PROGRESS, PaymentStatus.COMPLETED)));

        assertThatThrownBy(() -> orderSynchronizer.synchronize(10L))
                .isInstanceOf(InvalidStateTransitionException.class);

        verifyNoInteractions(loadArticle, saveOrder);
    }

    @Test
    void reportsMissingOrders() {
        given(loadOrder.loadOrderById(404L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> orderSynchronizer.synchronize(404L))
                .isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(loadArticle, saveOrder);
    }

    private Order anOrder(MovementType.OrderStatus status, PaymentStatus paymentStatus) {
        return Order.create(10L, 7L, LocalDate.of(2026, 1, 1), null, null, status, paymentStatus,
                null, new BigDecimal("1000.00"), BigDecimal.ZERO, NOW, NOW);
    }
}