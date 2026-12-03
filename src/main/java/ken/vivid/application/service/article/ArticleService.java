package ken.vivid.application.service.article;

import ken.vivid.application.port.input.article.DeleteArticleUseCase;
import ken.vivid.application.port.input.article.AddServiceUseCase;
import ken.vivid.application.port.input.article.DeleteServiceUseCase;
import ken.vivid.application.port.input.article.GetArticleUseCase;
import ken.vivid.application.port.input.article.GetServiceUseCase;
import ken.vivid.application.port.input.article.changeArticleStatus.ChangeArticleStatusCommand;
import ken.vivid.application.port.input.article.changeArticleStatus.ChangeArticleStatusUseCase;
import ken.vivid.application.port.input.article.createArticle.CreateArticleCommand;
import ken.vivid.application.port.input.article.createArticle.CreateArticleUseCase;
import ken.vivid.application.port.input.article.updateArticle.UpdateArticleCommand;
import ken.vivid.application.port.input.article.updateArticle.UpdateArticleUseCase;
import ken.vivid.application.port.output.TransactionRunner;
import ken.vivid.application.port.output.event.PublishDomainEvent;
import ken.vivid.application.port.output.article.DeleteArticle;
import ken.vivid.application.port.output.article.LoadArticle;
import ken.vivid.application.port.output.article.SaveArticle;
import ken.vivid.application.port.output.order.LoadOrder;
import ken.vivid.application.port.output.serviceprice.LoadServicePrice;
import ken.vivid.domain.dto.ArticleStatus;
import ken.vivid.domain.dto.ClothingType;
import ken.vivid.domain.dto.ServiceType;
import ken.vivid.domain.entities.article.AppliedService;
import ken.vivid.domain.entities.article.Article;
import ken.vivid.domain.entities.article.ServicePrice;
import ken.vivid.domain.entities.order.Order;
import ken.vivid.domain.event.AllArticlesSameStatus;
import ken.vivid.domain.exception.DuplicateResourceException;
import ken.vivid.domain.exception.InvalidRequestException;
import ken.vivid.domain.exception.InvalidStateTransitionException;
import ken.vivid.domain.exception.ResourceNotFoundException;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ArticleService implements CreateArticleUseCase, GetArticleUseCase, UpdateArticleUseCase,
        DeleteArticleUseCase, ChangeArticleStatusUseCase, GetServiceUseCase, AddServiceUseCase,
        DeleteServiceUseCase {

    private final LoadArticle loadArticle;
    private final SaveArticle saveArticle;
    private final DeleteArticle deleteArticle;
    private final LoadOrder loadOrder;
    private final LoadServicePrice loadServicePrice;
    private final OrderSynchronizer orderSynchronizer;
    private final TransactionRunner transactionRunner;
    private final PublishDomainEvent publishDomainEvent;
    private final Clock clock;

    public ArticleService(LoadArticle loadArticle, SaveArticle saveArticle, DeleteArticle deleteArticle,
                          LoadOrder loadOrder, LoadServicePrice loadServicePrice,
                          OrderSynchronizer orderSynchronizer, TransactionRunner transactionRunner,
                          PublishDomainEvent publishDomainEvent, Clock clock) {
        this.loadArticle = loadArticle;
        this.saveArticle = saveArticle;
        this.deleteArticle = deleteArticle;
        this.loadOrder = loadOrder;
        this.loadServicePrice = loadServicePrice;
        this.orderSynchronizer = orderSynchronizer;
        this.transactionRunner = transactionRunner;
        this.publishDomainEvent = publishDomainEvent;
        this.clock = clock;
    }

    @Override
    public Article create(CreateArticleCommand command) {
        return transactionRunner.inTransaction(() -> {
            if (command.orderId() == null) throw new InvalidRequestException("Order ID is required");
            if (command.clothingType() == null) throw new InvalidRequestException("Clothing type is required");
            validateRequestedServices(command.services());
            ensureOrderEditable(command.orderId());

            List<AppliedService> services = priceServices(command.clothingType(), command.services());
            ArticleStatus initialStatus = command.status() == null ? ArticleStatus.PENDING : command.status();
            Article article;
            try {
                article = Article.create(null, command.orderId(), command.clothingType(), command.size(),
                        command.fabric(), normalizeColor(command.color()), command.distinction(),
                        initialStatus, services, clock.instant());
            } catch (IllegalArgumentException e) {
                throw new InvalidRequestException(e.getMessage());
            }
            Article saved = saveArticle.save(article);
            orderSynchronizer.synchronize(command.orderId());
            publishUniformStatus(command.orderId());
            return saved;
        });
    }

    @Override
    public Article getById(Long id) {
        return loadArticle.loadById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Article not found : " + id));
    }

    @Override
    public List<Article> getAll() {
        return loadArticle.loadAll();
    }

    @Override
    public List<Article> getByOrderId(Long orderId) {
        return loadArticle.loadByOrderId(orderId);
    }

    @Override
    public AppliedService getService(Long articleId, ServiceType service) {
        if (service == null) throw new InvalidRequestException("Service is required");
        return getById(articleId).getServices().stream()
                .filter(applied -> applied.service() == service)
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Service " + service + " is not applied to article " + articleId));
    }

    @Override
    public List<AppliedService> getAllServices(Long articleId) {
        return getById(articleId).getServices();
    }

    @Override
    public Article changeStatus(ChangeArticleStatusCommand command) {
        return update(new UpdateArticleCommand(command.articleId(), (ken.vivid.domain.dto.SizeType) null,
                null, null, null, command.status(), null, false));
    }

    @Override
    public Article addService(Long articleId, ServiceType service) {
        if (service == null) throw new InvalidRequestException("Service is required");
        Article article = getById(articleId);
        ensurePending(article);
        if (article.hasService(service)) {
            throw new DuplicateResourceException("Service " + service + " is already applied to article " + articleId);
        }
        List<ServiceType> replacements = new ArrayList<>(article.getServices().stream()
                .map(AppliedService::service).toList());
        replacements.add(service);
        return update(new UpdateArticleCommand(articleId, (ken.vivid.domain.dto.SizeType) null,
                null, null, null, article.getStatus(), replacements, false));
    }

    @Override
    public Article deleteService(Long articleId, ServiceType service) {
        if (service == null) throw new InvalidRequestException("Service is required");
        Article article = getById(articleId);
        ensurePending(article);
        if (!article.hasService(service)) {
            throw new ResourceNotFoundException("Service " + service + " is not applied to article " + articleId);
        }
        if (article.getServices().size() == 1) {
            throw new InvalidRequestException("The last service of an article cannot be removed");
        }
        List<ServiceType> replacements = article.getServices().stream()
                .map(AppliedService::service).filter(value -> value != service).toList();
        return update(new UpdateArticleCommand(articleId, (ken.vivid.domain.dto.SizeType) null,
                null, null, null, article.getStatus(), replacements, false));
    }

    @Override
    public Article update(UpdateArticleCommand command) {
        return transactionRunner.inTransaction(() -> {
            Article article = getById(command.id());
            ensureOrderEditable(article.getOrderId());
            if (command.status() == null) throw new InvalidRequestException("Status is required");

            boolean hasDetails = command.size() != null || command.fabric() != null
                    || command.color() != null || command.distinction() != null;
            boolean hasServices = command.services() != null;
            boolean hasStatusChange = command.status() != article.getStatus();
            if (!hasDetails && !hasServices && !hasStatusChange) return article;

            try {
                if (hasDetails) {
                    if (article.getStatus().isTerminal()) {
                        throw new InvalidStateTransitionException(
                                "A completed article cannot be modified : " + article.getId());
                    }
                    article.updateDetails(command.size(), command.fabric(), normalizeColor(command.color()),
                            command.distinction(), clock.instant());
                }
                if (hasServices) {
                    validateRequestedServices(command.services());
                    article.replaceServices(priceServices(article.getClothingType(), command.services()), clock.instant());
                }
                if (hasStatusChange) {
                    article.changeStatus(command.status(), command.canSetAnyStatus(), clock.instant());
                }
            } catch (IllegalArgumentException e) {
                throw new InvalidRequestException(e.getMessage());
            } catch (IllegalStateException e) {
                throw new InvalidStateTransitionException(e.getMessage());
            }

            Article saved = saveArticle.save(article);
            orderSynchronizer.synchronize(article.getOrderId());
            publishUniformStatus(article.getOrderId());
            return saved;
        });
    }

    @Override
    public void delete(Long id) {
        transactionRunner.inTransaction(() -> {
            Article article = getById(id);
            ensureOrderEditable(article.getOrderId());
            deleteArticle.delete(id);
            orderSynchronizer.synchronize(article.getOrderId());
            publishUniformStatus(article.getOrderId());
        });
    }

    private Order ensureOrderEditable(Long orderId) {
        Order order = loadOrder.loadOrderById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found : " + orderId));
        if (order.isLocked()) {
            throw new InvalidStateTransitionException("Order " + orderId + " is locked and cannot be modified");
        }
        return order;
    }

    private void ensurePending(Article article) {
        if (article.getStatus() != ArticleStatus.PENDING) {
            throw new InvalidStateTransitionException(
                    "Services can only be changed while the article is PENDING, current status: " + article.getStatus());
        }
    }

    private void publishUniformStatus(Long orderId) {
        List<Article> articles = loadArticle.loadByOrderId(orderId);
        if (articles == null || articles.isEmpty()) return;
        ArticleStatus status = articles.get(0).getStatus();
        if (status != ArticleStatus.COMPLETED
                && articles.stream().allMatch(article -> article.getStatus() == status)) {
            publishDomainEvent.publish(new AllArticlesSameStatus(orderId, status));
        }
    }

    private void validateRequestedServices(List<ServiceType> services) {
        if (services == null || services.isEmpty()) {
            throw new InvalidRequestException("At least one service is required");
        }
        Set<ServiceType> seen = new HashSet<>();
        for (ServiceType service : services) {
            if (service == null) throw new InvalidRequestException("Services cannot contain null elements");
            if (!seen.add(service)) throw new InvalidRequestException("Duplicate service: " + service);
        }
    }

    private List<AppliedService> priceServices(ClothingType clothingType, List<ServiceType> services) {
        List<AppliedService> applied = new ArrayList<>();
        for (ServiceType service : services) applied.add(price(clothingType, service));
        return applied;
    }

    private AppliedService price(ClothingType clothingType, ServiceType service) {
        ServicePrice price = loadServicePrice.loadActiveByClothingTypeAndService(clothingType, service)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No active price for " + clothingType + " / " + service));
        return new AppliedService(service, price.getPrice());
    }

    private String normalizeColor(String color) {
        if (color == null) return null;
        String normalized = color.trim();
        if (normalized.isEmpty()) return null;
        return normalized.startsWith("#") ? normalized : "#" + normalized;
    }
}