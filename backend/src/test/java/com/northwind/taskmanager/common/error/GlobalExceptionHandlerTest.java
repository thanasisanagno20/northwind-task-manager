package com.northwind.taskmanager.common.error;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Error paths that the real endpoints cannot trigger on demand, exercised against a throwing stub controller. */
class GlobalExceptionHandlerTest {

    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    @DisplayName("NFR-11: an unexpected error is a generic 500 with a correlation id and no internals")
    void unexpectedErrorIsGeneric() throws Exception {
        mockMvc.perform(get("/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/internal-error"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty())
                .andExpect(jsonPath("$.detail", not(containsString("secret SQL"))));
    }

    @Test
    @DisplayName("NFR-13: an optimistic-lock failure from Hibernate is a 409 concurrent-modification")
    void optimisticLockIsConflict() throws Exception {
        mockMvc.perform(get("/race"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/concurrent-modification"));
    }

    @Test
    @DisplayName("SEC-01: an AccessDeniedException from method security is passed on, never turned into a 500")
    void accessDeniedIsNotSwallowed() {
        assertThatThrownBy(() -> mockMvc.perform(get("/denied")))
                .hasRootCauseInstanceOf(AccessDeniedException.class);
    }

    @RestController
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
