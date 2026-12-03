package ken.vivid.adapter.input.web;

import ken.vivid.application.port.input.article.DeleteArticleUseCase;
import ken.vivid.application.port.input.article.GetArticleUseCase;
import ken.vivid.application.port.input.article.createArticle.CreateArticleUseCase;
import ken.vivid.application.port.input.article.updateArticle.UpdateArticleCommand;
import ken.vivid.application.port.input.article.updateArticle.UpdateArticleUseCase;
import ken.vivid.domain.dto.ArticleStatus;
import ken.vivid.support.ArticleTestBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ArticleController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX,
                pattern = "ken\\.vivid\\.adapter\\.input\\.web\\.security\\..*"),
        excludeAutoConfiguration = SecurityAutoConfiguration.class)
@Import({GlobalExceptionHandler.class, ArticleControllerTest.MethodSecurityConfiguration.class})
class ArticleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CreateArticleUseCase createArticleUseCase;
    @MockBean
    private GetArticleUseCase getArticleUseCase;
    @MockBean
    private UpdateArticleUseCase updateArticleUseCase;
    @MockBean
    private DeleteArticleUseCase deleteArticleUseCase;

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void forwardsEmployeeStatusChangeWithoutManagerOverride() throws Exception {
        given(updateArticleUseCase.update(any(UpdateArticleCommand.class)))
                .willReturn(ArticleTestBuilder.anArticle().withStatus(ArticleStatus.WASHING).build());

        mockMvc.perform(patch("/articles/1")
                        .principal(authentication("employee", "ROLE_EMPLOYEE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"WASHING\"}"))
                .andExpect(status().isOk())
                .andReturn();

        verify(updateArticleUseCase).update(org.mockito.ArgumentMatchers.argThat(
                command -> !command.canSetAnyStatus() && command.status() == ArticleStatus.WASHING));
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void managerCanRequestStatusOverride() throws Exception {
        given(updateArticleUseCase.update(any(UpdateArticleCommand.class)))
                .willReturn(ArticleTestBuilder.anArticle().withStatus(ArticleStatus.WASHING).build());

        mockMvc.perform(patch("/articles/1")
                        .principal(authentication("manager", "ROLE_MANAGER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"WASHING\"}"))
                .andExpect(status().isOk());

        verify(updateArticleUseCase).update(org.mockito.ArgumentMatchers.argThat(
                command -> command.canSetAnyStatus() && command.status() == ArticleStatus.WASHING));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void noLongerExposesUnscopedArticleCreationRoute() throws Exception {
        mockMvc.perform(post("/articles").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isMethodNotAllowed());
    }

    @EnableMethodSecurity
    static class MethodSecurityConfiguration {
    }

    private UsernamePasswordAuthenticationToken authentication(String username, String role) {
        return new UsernamePasswordAuthenticationToken(username, "N/A",
                List.of(new SimpleGrantedAuthority(role)));
    }
}