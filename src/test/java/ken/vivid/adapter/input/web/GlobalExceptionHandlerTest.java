package ken.vivid.adapter.input.web;

import ken.vivid.domain.exception.DuplicateResourceException;
import ken.vivid.domain.exception.InvalidRequestException;
import ken.vivid.domain.exception.InvalidStateTransitionException;
import ken.vivid.domain.exception.ResourceNotFoundException;
import ken.vivid.domain.exception.auth.InvalidCredentialsException;
import ken.vivid.domain.exception.auth.UserAlreadyExistsException;
import ken.vivid.domain.exception.product.InsufficientStockException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = GlobalExceptionHandlerTest.ThrowingController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX, pattern = "ken\\.vivid\\.adapter\\.input\\.web\\.security\\..*"),
        excludeAutoConfiguration = SecurityAutoConfiguration.class)
@Import({GlobalExceptionHandler.class, GlobalExceptionHandlerTest.ThrowingController.class})
@DisplayName("GlobalExceptionHandler HTTP mapping")
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @RestController
    static class ThrowingController {
        @GetMapping("/test/throw/{kind}")
        String throwing(@org.springframework.web.bind.annotation.PathVariable String kind) {
            return switch (kind) {
                case "not-found" -> throw new ResourceNotFoundException("missing");
                case "duplicate" -> throw new DuplicateResourceException("duplicate");
                case "user-exists" -> throw new UserAlreadyExistsException("exists");
                case "invalid-request" -> throw new InvalidRequestException("bad request");
                case "invalid-credentials" -> throw new InvalidCredentialsException("bad credentials");
                case "transition" -> throw new InvalidStateTransitionException("bad transition");
                case "insufficient" -> throw new InsufficientStockException("not enough");
                case "illegal-argument" -> throw new IllegalArgumentException("illegal argument");
                case "illegal-state" -> throw new IllegalStateException("illegal state");
                case "unexpected" -> throw new RuntimeException("secret internal detail");
                default -> "ok";
            };
        }
    }

    @Nested
    @DisplayName("domain exceptions")
    class DomainExceptions {

        @Test
        @DisplayName("maps ResourceNotFoundException to 404")
        void notFound() throws Exception {
            assertStatusAndMessage("not-found", 404, "missing");
        }

        @Test
        @DisplayName("maps DuplicateResourceException to 409")
        void duplicate() throws Exception {
            assertStatusAndMessage("duplicate", 409, "duplicate");
        }

        @Test
        @DisplayName("maps UserAlreadyExistsException to 409")
        void userExists() throws Exception {
            assertStatusAndMessage("user-exists", 409, "exists");
        }

        @Test
        @DisplayName("maps InvalidRequestException to 400")
        void invalidRequest() throws Exception {
            assertStatusAndMessage("invalid-request", 400, "bad request");
        }

        @Test
        @DisplayName("maps InvalidCredentialsException to 401")
        void invalidCredentials() throws Exception {
            assertStatusAndMessage("invalid-credentials", 401, "bad credentials");
        }

        @Test
        @DisplayName("maps InvalidStateTransitionException to 409")
        void transition() throws Exception {
            assertStatusAndMessage("transition", 409, "bad transition");
        }

        @Test
        @DisplayName("maps InsufficientStockException to 409")
        void insufficient() throws Exception {
            assertStatusAndMessage("insufficient", 409, "not enough");
        }
    }

    @Nested
    @DisplayName("JDK exceptions")
    class JdkExceptions {

        @Test
        @DisplayName("maps IllegalArgumentException to 400")
        void illegalArgument() throws Exception {
            assertStatusAndMessage("illegal-argument", 400, "illegal argument");
        }

        @Test
        @DisplayName("maps IllegalStateException to 409")
        void illegalState() throws Exception {
            assertStatusAndMessage("illegal-state", 409, "illegal state");
        }

        @Test
        @DisplayName("hides the message of unexpected exceptions behind a generic 500")
        void unexpected() throws Exception {
            assertStatusAndMessage("unexpected", 500, "An internal error occurred.");
        }
    }

    private void assertStatusAndMessage(String kind, int expectedStatus, String expectedMessage) throws Exception {
        mockMvc.perform(get("/test/throw/{kind}", kind).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(expectedMessage));
    }
}
