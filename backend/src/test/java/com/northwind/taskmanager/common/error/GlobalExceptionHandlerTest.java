// Package of this file: com.northwind.taskmanager.common.error.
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

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-11: an unexpected error is a generic 500 with a correlation id and no internals
    @DisplayName("NFR-11: an unexpected error is a generic 500 with a correlation id and no internals")
    // A surprise exception: the client gets a generic 500 with a correlation id, and the message that mentions SQL is never revealed.
    void unexpectedErrorIsGeneric() throws Exception {
        // Calls GET "/boom".
        mockMvc.perform(get("/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/internal-error"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty())
                .andExpect(jsonPath("$.detail", not(containsString("secret SQL"))));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-13: an optimistic-lock failure from Hibernate is a 409 concurrent-modification
    @DisplayName("NFR-13: an optimistic-lock failure from Hibernate is a 409 concurrent-modification")
    // Hibernate's version-conflict exception is translated to 409 concurrent-modification.
    void optimisticLockIsConflict() throws Exception {
        // Calls GET "/race".
        mockMvc.perform(get("/race"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/concurrent-modification"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: SEC-01: an AccessDeniedException from method security is passed on, never turned into a 5...
    @DisplayName("SEC-01: an AccessDeniedException from method security is passed on, never turned into a 500")
    // Access-denied errors must reach Spring Security (which answers 403), not be turned into a 500 here.
    void accessDeniedIsNotSwallowed() {
        // Assertion: assertThatThrownBy(() -> mockMvc.perform(get("/denied")))
        assertThatThrownBy(() -> mockMvc.perform(get("/denied")))
                .hasRootCauseInstanceOf(AccessDeniedException.class);
    }

    // Spring MVC controller: its methods answer HTTP requests with JSON.
    @RestController
    // A fake controller whose endpoints just throw the exception under test.
    static class ThrowingController {

        // Handles HTTP GET "/boom".
        @GetMapping("/boom")
        // Method (returns nothing): boom.
        void boom() {
            // Stops with the error IllegalStateException("secret SQL: select * from app_user").
            throw new IllegalStateException("secret SQL: select * from app_user");
        }

        // Handles HTTP GET "/race".
        @GetMapping("/race")
        // Method (returns nothing): race.
        void race() {
            // Stops with the error ObjectOptimisticLockingFailureException("Task", 1L).
            throw new ObjectOptimisticLockingFailureException("Task", 1L);
        }

        // Handles HTTP GET "/denied".
        @GetMapping("/denied")
        // Method (returns nothing): denied.
        void denied() {
            // Stops with the error AccessDeniedException("Access Denied").
            throw new AccessDeniedException("Access Denied");
        }
    }
}
