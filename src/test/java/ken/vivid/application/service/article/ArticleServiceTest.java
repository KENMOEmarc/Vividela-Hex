package ken.vivid.application.service.article;

import ken.vivid.domain.exception.DuplicateResourceException;
import ken.vivid.domain.exception.InvalidRequestException;
import ken.vivid.domain.exception.InvalidStateTransitionException;
import ken.vivid.domain.exception.ResourceNotFoundException;
import ken.vivid.application.port.input.article.changeArticleStatus.ChangeArticleStatusCommand;
import ken.vivid.application.port.input.article.createArticle.CreateArticleCommand;
import ken.vivid.application.port.input.article.updateArticle.UpdateArticleCommand;
import ken.vivid.application.port.output.article.DeleteArticle;
import ken.vivid.application.port.output.article.LoadArticle;
import ken.vivid.application.port.output.article.SaveArticle;
import ken.vivid.application.port.output.TransactionRunner;
import ken.vivid.application.port.output.event.PublishDomainEvent;
import ken.vivid.application.port.output.order.LoadOrder;
import ken.vivid.application.port.output.serviceprice.LoadServicePrice;
import ken.vivid.domain.dto.FabricType;
import ken.vivid.domain.dto.SizeType;
import ken.vivid.domain.dto.ArticleStatus;
import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.MovementType;
import ken.vivid.domain.dto.ServiceType;
import ken.vivid.domain.entities.article.Article;
import ken.vivid.domain.entities.article.ServicePrice;
import ken.vivid.domain.entities.order.Order;
import ken.vivid.domain.entities.payment.PaymentStatus;
import ken.vivid.domain.event.AllArticlesSameStatus;
import ken.vivid.support.ArticleTestBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static ken.vivid.support.ArticleTestBuilder.anArticle;
import static ken.vivid.support.ArticleTestBuilder.applied;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
@DisplayName("ArticleService (application)")
class ArticleServiceTest {

    @Mock
    private LoadArticle loadArticle;
    @Mock
    private SaveArticle saveArticle;
    @Mock
    private DeleteArticle deleteArticle;
    @Mock
    private LoadOrder loadOrder;
    @Mock
    private LoadServicePrice loadServicePrice;
    @Mock
    private OrderSynchronizer orderSynchronizer;
    @Mock
    private TransactionRunner transactionRunner;
    @Mock
    private PublishDomainEvent publishDomainEvent;
    @Mock
    private Clock clock;

    @InjectMocks
    private ArticleService articleService;

    private static final Instant TEST_NOW = Instant.parse("2026-01-01T00:00:00Z");

    @BeforeEach
    void configureTransactionAndClock() {
        lenient().when(loadOrder.loadOrderById(any())).thenAnswer(invocation ->
                Optional.of(anOrder(MovementType.OrderStatus.RECEIVED)));
        lenient().when(clock.instant()).thenReturn(TEST_NOW);
        lenient().doAnswer(invocation -> ((Supplier<?>) invocation.getArgument(0)).get())
                .when(transactionRunner).inTransaction(Mockito.any(Supplier.class));
        lenient().doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(transactionRunner).inTransaction(Mockito.any(Runnable.class));
    }

    @Nested
    @DisplayName("Create")
    class Create {

        @Test
        @DisplayName("creates a PENDING article priced from the active price list")
        void createShouldPriceServicesAndSaveArticle() {
            given(loadOrder.loadOrderById(10L)).willReturn(Optional.of(anOrder(MovementType.OrderStatus.RECEIVED)));
            given(loadServicePrice.loadActiveByClothingTypeAndService(ClothingType.SHIRT, ServiceType.WASH))
                    .willReturn(Optional.of(aPrice(ServiceType.WASH, "500")));
            given(loadServicePrice.loadActiveByClothingTypeAndService(ClothingType.SHIRT, ServiceType.IRON))
                    .willReturn(Optional.of(aPrice(ServiceType.IRON, "300")));
            given(saveArticle.save(any(Article.class))).willAnswer(invocation -> invocation.getArgument(0));

            Article created = articleService.create(new CreateArticleCommand(10L, ClothingType.SHIRT,
                    "M", "COTTON", "Blue", null, List.of(ServiceType.WASH, ServiceType.IRON)));

            assertThat(created).isSameAs(captured());
            assertThat(created.getStatus()).isEqualTo(ArticleStatus.PENDING);
            assertThat(created.getOrderId()).isEqualTo(10L);
            assertThat(created.getServices()).containsExactly(
                    applied(ServiceType.WASH, "500"), applied(ServiceType.IRON, "300"));
            assertThat(created.getTotalPrice()).isEqualByComparingTo("800");
            assertThat(created.getColor()).isEqualTo("#Blue");
            verify(orderSynchronizer).synchronize(10L);
        }

        @Test
        @DisplayName("rejects a command without order, clothing type or services before any lookup")
        void createShouldRejectIncompleteCommand() {
            assertThatThrownBy(() -> articleService.create(new CreateArticleCommand(null, ClothingType.SHIRT,
                    null, null, null, null, List.of(ServiceType.WASH))))
                    .isInstanceOf(InvalidRequestException.class);
            assertThatThrownBy(() -> articleService.create(new CreateArticleCommand(10L, null,
                    null, null, null, null, List.of(ServiceType.WASH))))
                    .isInstanceOf(InvalidRequestException.class);
            assertThatThrownBy(() -> articleService.create(new CreateArticleCommand(10L, ClothingType.SHIRT,
                    null, null, null, null, List.of())))
                    .isInstanceOf(InvalidRequestException.class);
            assertThatThrownBy(() -> articleService.create(new CreateArticleCommand(10L, ClothingType.SHIRT,
                    null, null, null, null, null)))
                    .isInstanceOf(InvalidRequestException.class);

            verifyNoInteractions(loadOrder, loadServicePrice, saveArticle);
        }

        @Test
        @DisplayName("rejects duplicate or null services")
        void createShouldRejectDuplicateOrNullServices() {
            assertThatThrownBy(() -> articleService.create(new CreateArticleCommand(10L, ClothingType.SHIRT,
                    null, null, null, null, List.of(ServiceType.WASH, ServiceType.WASH))))
                    .isInstanceOf(InvalidRequestException.class)
                    .hasMessageContaining("Duplicate service");
            assertThatThrownBy(() -> articleService.create(new CreateArticleCommand(10L, ClothingType.SHIRT,
                    null, null, null, null, Arrays.asList(ServiceType.WASH, null))))
                    .isInstanceOf(InvalidRequestException.class);

            verifyNoInteractions(loadOrder, saveArticle);
        }

        @Test
        @DisplayName("fails when the order does not exist")
        void createShouldFailWhenOrderNotFound() {
            given(loadOrder.loadOrderById(404L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> articleService.create(new CreateArticleCommand(404L, ClothingType.SHIRT,
                    null, null, null, null, List.of(ServiceType.WASH))))
                    .isInstanceOf(ResourceNotFoundException.class);

            verifyNoInteractions(saveArticle);
        }

        @Test
        @DisplayName("refuses articles on a DELIVERED or CANCELLED order")
        void createShouldRejectClosedOrder() {
            given(loadOrder.loadOrderById(10L)).willReturn(Optional.of(anOrder(MovementType.OrderStatus.DELIVERED)));

            assertThatThrownBy(() -> articleService.create(new CreateArticleCommand(10L, ClothingType.SHIRT,
                    null, null, null, null, List.of(ServiceType.WASH))))
                    .isInstanceOf(InvalidStateTransitionException.class);

            verifyNoInteractions(saveArticle);
        }

        @Test
        @DisplayName("refuses articles on a CANCELLED order")
        void createShouldRejectCancelledOrder() {
            given(loadOrder.loadOrderById(10L)).willReturn(Optional.of(anOrder(MovementType.OrderStatus.CANCELLED)));

            assertThatThrownBy(() -> articleService.create(new CreateArticleCommand(10L, ClothingType.SHIRT,
                    "M", "COTTON", null, null, List.of(ServiceType.WASH))))
                    .isInstanceOf(InvalidStateTransitionException.class);

            verifyNoInteractions(saveArticle);
        }

        @Test
        @DisplayName("fails when a requested service has no active price")
        void createShouldFailWithoutActivePrice() {
            given(loadOrder.loadOrderById(10L)).willReturn(Optional.of(anOrder(MovementType.OrderStatus.RECEIVED)));
            given(loadServicePrice.loadActiveByClothingTypeAndService(ClothingType.SHIRT, ServiceType.WASH))
                    .willReturn(Optional.empty());

            assertThatThrownBy(() -> articleService.create(new CreateArticleCommand(10L, ClothingType.SHIRT,
                    null, null, null, null, List.of(ServiceType.WASH))))
                    .isInstanceOf(ResourceNotFoundException.class);

            verifyNoInteractions(saveArticle);
        }

        @Test
        @DisplayName("reports too-long color as an invalid request")
        void createShouldRejectTooLongColor() {
            given(loadOrder.loadOrderById(10L)).willReturn(Optional.of(anOrder(MovementType.OrderStatus.RECEIVED)));
            given(loadServicePrice.loadActiveByClothingTypeAndService(ClothingType.SHIRT, ServiceType.WASH))
                    .willReturn(Optional.of(aPrice(ServiceType.WASH, "500")));

            assertThatThrownBy(() -> articleService.create(new CreateArticleCommand(10L, ClothingType.SHIRT,
                    "M", "COTTON", "X".repeat(Article.COLOR_MAX_LENGTH + 1), null, List.of(ServiceType.WASH))))
                    .isInstanceOf(InvalidRequestException.class)
                    .hasMessageContaining("Color");

            verifyNoInteractions(saveArticle);
        }

        private Article captured() {
            ArgumentCaptor<Article> captor = ArgumentCaptor.forClass(Article.class);
            verify(saveArticle).save(captor.capture());
            return captor.getValue();
        }
    }

    @Nested
    @DisplayName("Read")
    class Read {

        @Test
        @DisplayName("returns the requested article")
        void getByIdShouldReturnArticle() {
            Article article = anArticle().withId(1L).build();
            given(loadArticle.loadById(1L)).willReturn(Optional.of(article));

            assertThat(articleService.getById(1L)).isSameAs(article);
        }

        @Test
        @DisplayName("fails when the article does not exist")
        void getByIdShouldFailWhenMissing() {
            given(loadArticle.loadById(404L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> articleService.getById(404L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("404");
        }

        @Test
        @DisplayName("delegates list queries to the load port")
        void listQueriesShouldReturnPortResults() {
            Article first = anArticle().withId(1L).build();
            Article second = anArticle().withId(2L).build();
            given(loadArticle.loadAll()).willReturn(List.of(first, second));
            given(loadArticle.loadByOrderId(10L)).willReturn(List.of(first));

            assertThat(articleService.getAll()).containsExactly(first, second);
            assertThat(articleService.getByOrderId(10L)).containsExactly(first);
        }

        @Test
        @DisplayName("returns the applied service with its frozen price")
        void getServiceShouldReturnAppliedService() {
            given(loadArticle.loadById(1L)).willReturn(Optional.of(anArticle().withId(1L).build()));

            assertThat(articleService.getService(1L, ServiceType.WASH)).isEqualTo(applied(ServiceType.WASH, "500"));
        }

        @Test
        @DisplayName("fails when the service is not applied to the article")
        void getServiceShouldFailWhenNotApplied() {
            given(loadArticle.loadById(1L)).willReturn(Optional.of(anArticle().withId(1L).build()));

            assertThatThrownBy(() -> articleService.getService(1L, ServiceType.IRON))
                    .isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        @DisplayName("requires a service to look up")
        void getServiceShouldRequireService() {
            assertThatThrownBy(() -> articleService.getService(1L, null))
                    .isInstanceOf(InvalidRequestException.class);
        }
    }

    @Nested
    @DisplayName("Update")
    class Update {

        @Test
        @DisplayName("updates the descriptive details and saves the article")
        void updateShouldChangeDetails() {
            Article article = anArticle().withId(1L).build();
            given(loadArticle.loadById(1L)).willReturn(Optional.of(article));
            given(saveArticle.save(article)).willReturn(article);

            Article updated = articleService.update(new UpdateArticleCommand(1L, "L", "SILK", "Red", "Stain"));

            assertThat(updated.getSize()).isEqualTo(SizeType.L);
            assertThat(updated.getFabric()).isEqualTo(FabricType.SILK);
            assertThat(updated.getColor()).isEqualTo("#Red");
            assertThat(updated.getDistinction()).isEqualTo("Stain");
        }

        @Test
        @DisplayName("replaces services after work started while the order remains editable")
        void updateShouldReplaceServicesOnAnUnlockedOrder() {
            Article article = anArticle().withId(1L).withStatus(ArticleStatus.WASHING).build();
            given(loadArticle.loadById(1L)).willReturn(Optional.of(article));
            given(loadServicePrice.loadActiveByClothingTypeAndService(ClothingType.SHIRT, ServiceType.IRON))
                    .willReturn(Optional.of(aPrice(ServiceType.IRON, "300")));
            given(saveArticle.save(article)).willReturn(article);

            Article updated = articleService.update(new UpdateArticleCommand(1L, null, null, null, null,
                    ArticleStatus.WASHING, List.of(ServiceType.IRON), false));

            assertThat(updated.getServices()).containsExactly(applied(ServiceType.IRON, "300"));
            verify(orderSynchronizer).synchronize(10L);
        }

        @Test
        @DisplayName("publishes a uniform non-terminal article status")
        void updateShouldPublishUniformStatus() {
            Article article = anArticle().withId(1L).build();
            Article sibling = anArticle().withId(2L).withStatus(ArticleStatus.WASHING).build();
            given(loadArticle.loadById(1L)).willReturn(Optional.of(article));
            given(loadArticle.loadByOrderId(10L)).willReturn(List.of(article, sibling));
            given(saveArticle.save(article)).willReturn(article);

            articleService.update(new UpdateArticleCommand(1L, null, null, null, null,
                    ArticleStatus.WASHING, null, false));

            verify(publishDomainEvent).publish(new AllArticlesSameStatus(10L, ArticleStatus.WASHING));
        }

        @Test
        @DisplayName("does not publish the uniform-status event when all articles are completed")
        void updateShouldNotPublishCompletionAsUniformStatus() {
            Article article = anArticle().withId(1L).build();
            Article sibling = anArticle().withId(2L).withStatus(ArticleStatus.COMPLETED).build();
            given(loadArticle.loadById(1L)).willReturn(Optional.of(article));
            given(loadArticle.loadByOrderId(10L)).willReturn(List.of(article, sibling));
            given(saveArticle.save(article)).willReturn(article);

            articleService.update(new UpdateArticleCommand(1L, null, null, null, null,
                    ArticleStatus.COMPLETED, null, false));

            Mockito.verifyNoInteractions(publishDomainEvent);
        }

        @Test
        @DisplayName("refuses to modify a COMPLETED article")
        void updateShouldRejectCompletedArticle() {
            given(loadArticle.loadById(1L)).willReturn(Optional.of(
                    anArticle().withId(1L).withStatus(ArticleStatus.COMPLETED).build()));

            assertThatThrownBy(() -> articleService.update(new UpdateArticleCommand(1L, "L", null, null, null)))
                    .isInstanceOf(InvalidStateTransitionException.class);

            verifyNoInteractions(saveArticle);
        }

        @Test
        @DisplayName("rejects details longer than the column size")
        void updateShouldRejectTooLongFabric() {
            given(loadArticle.loadById(1L)).willReturn(Optional.of(anArticle().withId(1L).build()));

            assertThatThrownBy(() -> articleService.update(new UpdateArticleCommand(1L, null,
                    null, null, "X".repeat(Article.DISTINCTION_MAX_LENGTH + 1))))
                    .isInstanceOf(InvalidRequestException.class);

            verifyNoInteractions(saveArticle);
        }

        @Test
        @DisplayName("rejects updates when the related order is paid")
        void updateShouldRejectDeliveredOrder() {
            given(loadArticle.loadById(1L)).willReturn(Optional.of(anArticle().withId(1L).build()));
            given(loadOrder.loadOrderById(10L)).willReturn(Optional.of(
                    anOrder(MovementType.OrderStatus.DELIVERED, PaymentStatus.COMPLETED)));

            assertThatThrownBy(() -> articleService.update(new UpdateArticleCommand(1L, null, null,
                    null, null, ArticleStatus.PENDING, null, false)))
                    .isInstanceOf(InvalidStateTransitionException.class)
                    .hasMessageContaining("locked");

            verifyNoInteractions(saveArticle);
        }

        @Test
        @DisplayName("allows a manager to move an article back to a previous status")
        void managerCanSetAnyStatus() {
            Article article = anArticle().withId(1L).withStatus(ArticleStatus.IRONING).build();
            given(loadArticle.loadById(1L)).willReturn(Optional.of(article));
            given(saveArticle.save(article)).willReturn(article);

            Article updated = articleService.update(new UpdateArticleCommand(1L, null, null, null, null,
                    ArticleStatus.WASHING, null, true));

            assertThat(updated.getStatus()).isEqualTo(ArticleStatus.WASHING);
        }
    }

    @Nested
    @DisplayName("Change status")
    class ChangeStatus {

        @Test
        @DisplayName("moves the article forward and saves it")
        void changeStatusShouldMoveForward() {
            Article article = anArticle().withId(1L).build();
            given(loadArticle.loadById(1L)).willReturn(Optional.of(article));
            given(saveArticle.save(article)).willReturn(article);

            Article changed = articleService.changeStatus(new ChangeArticleStatusCommand(1L, ArticleStatus.WASHING));

            assertThat(changed.getStatus()).isEqualTo(ArticleStatus.WASHING);
        }

        @Test
        @DisplayName("rejects a backward transition without saving")
        void changeStatusShouldRejectBackwardTransition() {
            given(loadArticle.loadById(1L)).willReturn(Optional.of(
                    anArticle().withId(1L).withStatus(ArticleStatus.IRONING).build()));

            assertThatThrownBy(() -> articleService.changeStatus(new ChangeArticleStatusCommand(1L, ArticleStatus.WASHING)))
                    .isInstanceOf(InvalidStateTransitionException.class);

            verifyNoInteractions(saveArticle);
        }
    }

    @Nested
    @DisplayName("Add service")
    class AddService {

        @Test
        @DisplayName("adds a service priced from the active list while PENDING")
        void addServiceShouldPriceAndSave() {
            Article article = anArticle().withId(1L).build();
            given(loadArticle.loadById(1L)).willReturn(Optional.of(article));
            given(loadServicePrice.loadActiveByClothingTypeAndService(ClothingType.SHIRT, ServiceType.WASH))
                    .willReturn(Optional.of(aPrice(ServiceType.WASH, "500")));
            given(loadServicePrice.loadActiveByClothingTypeAndService(ClothingType.SHIRT, ServiceType.IRON))
                    .willReturn(Optional.of(aPrice(ServiceType.IRON, "300")));
            given(saveArticle.save(article)).willReturn(article);

            Article result = articleService.addService(1L, ServiceType.IRON);

            assertThat(result.getServices()).contains(applied(ServiceType.IRON, "300"));
        }

        @Test
        @DisplayName("refuses to add a service once the article has left PENDING")
        void addServiceShouldRejectNonPending() {
            given(loadArticle.loadById(1L)).willReturn(Optional.of(
                    anArticle().withId(1L).withStatus(ArticleStatus.WASHING).build()));

            assertThatThrownBy(() -> articleService.addService(1L, ServiceType.IRON))
                    .isInstanceOf(InvalidStateTransitionException.class);

            verifyNoInteractions(saveArticle);
        }

        @Test
        @DisplayName("refuses a service already applied")
        void addServiceShouldRejectDuplicate() {
            given(loadArticle.loadById(1L)).willReturn(Optional.of(anArticle().withId(1L).build()));

            assertThatThrownBy(() -> articleService.addService(1L, ServiceType.WASH))
                    .isInstanceOf(DuplicateResourceException.class);

            verifyNoInteractions(saveArticle);
        }

        @Test
        @DisplayName("fails when the service has no active price")
        void addServiceShouldFailWithoutActivePrice() {
            given(loadArticle.loadById(1L)).willReturn(Optional.of(anArticle().withId(1L).build()));
            given(loadServicePrice.loadActiveByClothingTypeAndService(ClothingType.SHIRT, ServiceType.WASH))
                    .willReturn(Optional.of(aPrice(ServiceType.WASH, "500")));
            given(loadServicePrice.loadActiveByClothingTypeAndService(ClothingType.SHIRT, ServiceType.IRON))
                    .willReturn(Optional.empty());

            assertThatThrownBy(() -> articleService.addService(1L, ServiceType.IRON))
                    .isInstanceOf(ResourceNotFoundException.class);

            verifyNoInteractions(saveArticle);
        }
    }

    @Nested
    @DisplayName("Delete service")
    class DeleteService {

        @Test
        @DisplayName("removes a service while another remains")
        void deleteServiceShouldRemoveAndSave() {
            Article article = anArticle().withId(1L)
                    .withServices(new ArrayList<>(List.of(
                            applied(ServiceType.WASH, "500"), applied(ServiceType.IRON, "300"))))
                    .build();
            given(loadArticle.loadById(1L)).willReturn(Optional.of(article));
            given(loadServicePrice.loadActiveByClothingTypeAndService(ClothingType.SHIRT, ServiceType.WASH))
                    .willReturn(Optional.of(aPrice(ServiceType.WASH, "500")));
            given(saveArticle.save(article)).willReturn(article);

            Article result = articleService.deleteService(1L, ServiceType.IRON);

            assertThat(result.hasService(ServiceType.IRON)).isFalse();
            assertThat(result.hasService(ServiceType.WASH)).isTrue();
        }

        @Test
        @DisplayName("refuses to remove the last service")
        void deleteServiceShouldKeepOneService() {
            given(loadArticle.loadById(1L)).willReturn(Optional.of(anArticle().withId(1L).build()));

            assertThatThrownBy(() -> articleService.deleteService(1L, ServiceType.WASH))
                    .isInstanceOf(InvalidRequestException.class);

            verifyNoInteractions(saveArticle);
        }

        @Test
        @DisplayName("fails when the service is not applied")
        void deleteServiceShouldFailWhenNotApplied() {
            given(loadArticle.loadById(1L)).willReturn(Optional.of(anArticle().withId(1L).build()));

            assertThatThrownBy(() -> articleService.deleteService(1L, ServiceType.IRON))
                    .isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        @DisplayName("refuses to change services once the article has left PENDING")
        void deleteServiceShouldRejectNonPending() {
            given(loadArticle.loadById(1L)).willReturn(Optional.of(
                    anArticle().withId(1L).withStatus(ArticleStatus.PACKED).build()));

            assertThatThrownBy(() -> articleService.deleteService(1L, ServiceType.WASH))
                    .isInstanceOf(InvalidStateTransitionException.class);

            verifyNoInteractions(saveArticle);
        }
    }

    @Nested
    @DisplayName("Delete")
    class Delete {

        @Test
        @DisplayName("deletes an existing article")
        void deleteShouldDeleteExistingArticle() {
            given(loadArticle.loadById(1L)).willReturn(Optional.of(anArticle().withId(1L).build()));
            given(loadOrder.loadOrderById(10L)).willReturn(Optional.of(anOrder(MovementType.OrderStatus.RECEIVED)));

            articleService.delete(1L);

            verify(deleteArticle).delete(1L);
            verify(orderSynchronizer).synchronize(10L);
        }

        @Test
        @DisplayName("fails when the article does not exist")
        void deleteShouldFailWhenMissing() {
            given(loadArticle.loadById(404L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> articleService.delete(404L))
                    .isInstanceOf(ResourceNotFoundException.class);

            verifyNoInteractions(deleteArticle);
        }
    }

    private Order anOrder(MovementType.OrderStatus status) {
        return anOrder(status, PaymentStatus.PENDING);
    }

    private Order anOrder(MovementType.OrderStatus status, PaymentStatus paymentStatus) {
        Instant now = Instant.now();
        return Order.create(10L, 7L, LocalDate.now(), null, null, status, paymentStatus,
                null, new BigDecimal("100.00"), BigDecimal.ZERO, now, now);
    }

    private ServicePrice aPrice(ServiceType service, String price) {
        return ServicePrice.create(ClothingType.SHIRT, service, new BigDecimal(price), true, TEST_NOW);
    }
}
