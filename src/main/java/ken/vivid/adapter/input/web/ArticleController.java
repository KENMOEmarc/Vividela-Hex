package ken.vivid.adapter.input.web;

import jakarta.validation.Valid;
import ken.vivid.adapter.input.web.dto.ArticleDto;
import ken.vivid.adapter.input.web.payloads.ApiResponse;
import ken.vivid.adapter.input.web.payloads.article.ChangeArticleStatusRequest;
import ken.vivid.adapter.input.web.payloads.article.CreateArticleRequest;
import ken.vivid.adapter.input.web.payloads.article.UpdateArticleRequest;
import ken.vivid.application.port.input.article.AddServiceUseCase;
import ken.vivid.application.port.input.article.DeleteArticleUseCase;
import ken.vivid.application.port.input.article.DeleteServiceUseCase;
import ken.vivid.application.port.input.article.GetArticleUseCase;
import ken.vivid.application.port.input.article.GetServiceUseCase;
import ken.vivid.application.port.input.article.changeArticleStatus.ChangeArticleStatusCommand;
import ken.vivid.application.port.input.article.changeArticleStatus.ChangeArticleStatusUseCase;
import ken.vivid.application.port.input.article.createArticle.CreateArticleCommand;
import ken.vivid.application.port.input.article.createArticle.CreateArticleUseCase;
import ken.vivid.application.port.input.article.updateArticle.UpdateArticleCommand;
import ken.vivid.application.port.input.article.updateArticle.UpdateArticleUseCase;
import ken.vivid.domain.dto.ServiceType;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/articles")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'EMPLOYEE')")
public class ArticleController {

    private final CreateArticleUseCase createArticleUseCase;
    private final GetArticleUseCase getArticleUseCase;
    private final UpdateArticleUseCase updateArticleUseCase;
    private final ChangeArticleStatusUseCase changeArticleStatusUseCase;
    private final GetServiceUseCase getServiceUseCase;
    private final AddServiceUseCase addServiceUseCase;
    private final DeleteServiceUseCase deleteServiceUseCase;
    private final DeleteArticleUseCase deleteArticleUseCase;

    @PostMapping
    public ResponseEntity<ApiResponse<ArticleDto>> create(@Valid @RequestBody CreateArticleRequest request) {
        var article = createArticleUseCase.create(new CreateArticleCommand(
                request.getOrderId(), request.getClothingType(), request.getSize(), request.getFabric(),
                request.getColor(), request.getDistinction(), request.getServices()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Article created", ArticleDto.from(article)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ArticleDto>>> getAll() {
        var articles = getArticleUseCase.getAll().stream().map(ArticleDto::from).toList();
        return ResponseEntity.ok(ApiResponse.success("Articles", articles));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ArticleDto>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Article", ArticleDto.from(getArticleUseCase.getById(id))));
    }

    @GetMapping("/order/{orderId}")
    public ResponseEntity<ApiResponse<List<ArticleDto>>> getByOrder(@PathVariable Long orderId) {
        var articles = getArticleUseCase.getByOrderId(orderId).stream().map(ArticleDto::from).toList();
        return ResponseEntity.ok(ApiResponse.success("Order articles", articles));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ArticleDto>> update(@PathVariable Long id,
                                                           @Valid @RequestBody UpdateArticleRequest request) {
        var article = updateArticleUseCase.update(new UpdateArticleCommand(
                id, request.getSize(), request.getFabric(), request.getColor(), request.getDistinction()));
        return ResponseEntity.ok(ApiResponse.success("Article updated", ArticleDto.from(article)));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<ArticleDto>> changeStatus(@PathVariable Long id,
                                                                @Valid @RequestBody ChangeArticleStatusRequest request) {
        var article = changeArticleStatusUseCase.changeStatus(new ChangeArticleStatusCommand(id, request.getStatus()));
        return ResponseEntity.ok(ApiResponse.success("Article status updated", ArticleDto.from(article)));
    }

    @GetMapping("/{id}/services")
    public ResponseEntity<ApiResponse<List<ArticleDto.AppliedServiceDto>>> getServices(@PathVariable Long id) {
        var services = getServiceUseCase.getAllServices(id).stream()
                .map(applied -> new ArticleDto.AppliedServiceDto(applied.service(), applied.appliedPrice()))
                .toList();
        return ResponseEntity.ok(ApiResponse.success("Article services", services));
    }

    @GetMapping("/{id}/services/{service}")
    public ResponseEntity<ApiResponse<ArticleDto.AppliedServiceDto>> getService(@PathVariable Long id,
                                                                                @PathVariable ServiceType service) {
        var applied = getServiceUseCase.getService(id, service);
        return ResponseEntity.ok(ApiResponse.success("Article service",
                new ArticleDto.AppliedServiceDto(applied.service(), applied.appliedPrice())));
    }

    @PostMapping("/{id}/services/{service}")
    public ResponseEntity<ApiResponse<ArticleDto>> addService(@PathVariable Long id,
                                                              @PathVariable ServiceType service) {
        var article = addServiceUseCase.addService(id, service);
        return ResponseEntity.ok(ApiResponse.success("Service added", ArticleDto.from(article)));
    }

    @DeleteMapping("/{id}/services/{service}")
    public ResponseEntity<ApiResponse<ArticleDto>> deleteService(@PathVariable Long id,
                                                                 @PathVariable ServiceType service) {
        var article = deleteServiceUseCase.deleteService(id, service);
        return ResponseEntity.ok(ApiResponse.success("Service deleted", ArticleDto.from(article)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        deleteArticleUseCase.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Article deleted"));
    }
}

