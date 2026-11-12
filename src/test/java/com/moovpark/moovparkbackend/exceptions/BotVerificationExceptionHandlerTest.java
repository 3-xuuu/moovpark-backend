package com.moovpark.moovparkbackend.exceptions;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BotVerificationExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void failedVerificationUsesStableBadRequestCode() {
        ProblemDetail detail = handler.handleBusinessException(new BotVerificationFailedException());

        assertEquals(HttpStatus.BAD_REQUEST.value(), detail.getStatus());
        assertEquals("BOT_VERIFICATION_FAILED", detail.getProperties().get("errorCode"));
    }

    @Test
    void providerFailureUsesStableServiceUnavailableCode() {
        ProblemDetail detail = handler.handleBotVerificationUnavailable(new BotVerificationUnavailableException());

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), detail.getStatus());
        assertEquals("BOT_VERIFICATION_UNAVAILABLE", detail.getProperties().get("errorCode"));
    }
}
