package ken.vivid.adapter.input.web;

import jakarta.validation.Valid;
import ken.vivid.adapter.input.web.dto.ArticleDto;
import ken.vivid.adapter.input.web.payloads.ApiResponse;
import ken.vivid.adapter.input.web.payloads.article.CreateArticleRequest;
import ken.vivid.adapter.input.web.payloads.article.UpdateArticleRequest;
import ken.vivid.application.port.input.article.DeleteArticleUseCase;
import ken.vivid.application.port.input.article.GetArticleUseCase;
import ken.vivid.application.port.input.article.createArticle.CreateArticleCommand;
import ken.vivid.application.port.input.article.createArticle.CreateArticleUseCase;
import ken.vivid.application.port.input.article.updateArticle.UpdateArticleCommand;
import ken.vivid.application.port.input.article.updateArticle.UpdateArticleUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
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
    private final DeleteArticleUseCase deleteArticleUseCase;

    @PostMapping("/order/{orderId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ArticleDto>> create(@PathVariable Long orderId,
                                                           @Valid @RequestBody CreateArticleRequest request) {
        var article = createArticleUseCase.create(new CreateArticleCommand(
                orderId, request.getClothingType(), request.getSize(), request.getFabric(),
                request.getColor(), request.getDistinction(), request.getStatus(), request.getServices()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Article created", ArticleDto.from(article)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ArticleDto>>> getAll() {
        var articles = getArticleUseCase.getAll().stream()
                .map(ArticleDto::from).toList();
        return ResponseEntity.ok(ApiResponse.success("Articles", articles));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ArticleDto>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Article", ArticleDto.from(getArticleUseCase.getById(id))));
    }

    @GetMapping("/order/{orderId}")
    public ResponseEntity<ApiResponse<List<ArticleDto>>> getByOrder(@PathVariable Long orderId) {
        var articles = getArticleUseCase.getByOrderId(orderId).stream()
                .map(ArticleDto::from).toList();
        return ResponseEntity.ok(ApiResponse.success("Order articles", articles));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<ArticleDto>> update(@PathVariable Long id,
                                                           @Valid @RequestBody UpdateArticleRequest request,
                                                           Authentication authentication) {
        var article = updateArticleUseCase.update(new UpdateArticleCommand(
                id, request.getSize(), request.getFabric(), request.getColor(), request.getDistinction(),
                request.getStatus(), request.getServices(), canSetAnyStatus(authentication)));
        return ResponseEntity.ok(ApiResponse.success("Article updated", ArticleDto.from(article)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        deleteArticleUseCase.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Article deleted"));
    }

    private boolean canSetAnyStatus(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority())
                .anyMatch(role -> role.equals("ROLE_ADMIN") || role.equals("ROLE_MANAGER"));
    }
}

