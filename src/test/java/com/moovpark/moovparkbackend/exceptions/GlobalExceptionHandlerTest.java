package com.moovpark.moovparkbackend.exceptions;

import org.junit.jupiter.api.Test;
import org.springframework.security.authorization.AuthorizationDeniedException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    @Test
    void accessDenied_isReportedAsForbidden_insteadOfInternalServerError() {
        var handler = new GlobalExceptionHandler();

        var problem = handler.handleAccessDenied(new AuthorizationDeniedException("Access Denied"));

        assertThat(problem.getStatus()).isEqualTo(403);
        assertThat(problem.getTitle()).isEqualTo("Forbidden");
        assertThat(problem.getProperties()).containsEntry("message", "Access denied.");
    }
}
