package com.northwind.taskmanager.common.error;

// Imports: JUnit, MockMvc standalone setup, simple Spring controller annotations, Hamcrest matchers.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// Spring: optimistic lock conflict on one entity.
import org.springframework.orm.ObjectOptimisticLockingFailureException;
// Spring Security: caller is authenticated but not allowed (403).
import org.springframework.security.access.AccessDeniedException;
// Spring test: calls controllers without a real server.
import org.springframework.test.web.servlet.MockMvc;
// Spring test: builds MockMvc by hand.
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
// Spring MVC: handles HTTP GET.
import org.springframework.web.bind.annotation.GetMapping;
// Spring MVC: controller that returns JSON.
import org.springframework.web.bind.annotation.RestController;

// AssertJ: asserts the thrown exception.
import static org.assertj.core.api.Assertions.assertThatThrownBy;
// Hamcrest: text contains a substring.
import static org.hamcrest.Matchers.containsString;
// Hamcrest: negates a matcher.
import static org.hamcrest.Matchers.not;
// MockMvc: builds a GET request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
// MockMvc: assert on a JSON field.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
// MockMvc: assert on the HTTP status.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Error paths that the real endpoints cannot trigger on demand, exercised against a throwing stub controller. */
class GlobalExceptionHandlerTest {

    // A tiny MockMvc with just a stub controller and OUR error handler: no Spring context, no database.
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    @DisplayName("NFR-11: an unexpected error is a generic 500 with a correlation id and no internals")
    // A surprise exception: the client gets a generic 500 with a correlation id, and the message that mentions SQL is never revealed.
    void unexpectedErrorIsGeneric() throws Exception {
        mockMvc.perform(get("/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/internal-error"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty())
                .andExpect(jsonPath("$.detail", not(containsString("secret SQL"))));
    }

    @Test
    @DisplayName("NFR-13: an optimistic-lock failure from Hibernate is a 409 concurrent-modification")
    // Hibernate's version-conflict exception is translated to 409 concurrent-modification.
    void optimisticLockIsConflict() throws Exception {
        mockMvc.perform(get("/race"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/concurrent-modification"));
    }

    @Test
    @DisplayName("SEC-01: an AccessDeniedException from method security is passed on, never turned into a 500")
    // Access-denied errors must reach Spring Security (which answers 403), not be turned into a 500 here.
    void accessDeniedIsNotSwallowed() {
        assertThatThrownBy(() -> mockMvc.perform(get("/denied")))
                .hasRootCauseInstanceOf(AccessDeniedException.class);
    }

    @RestController
    // A fake controller whose endpoints just throw the exception under test.
    static class ThrowingController {

        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException("secret SQL: select * from app_user");
        }

        @GetMapping("/race")
        void race() {
            throw new ObjectOptimisticLockingFailureException("Task", 1L);
        }

        @GetMapping("/denied")
        void denied() {
            throw new AccessDeniedException("Access Denied");
        }
    }
}
