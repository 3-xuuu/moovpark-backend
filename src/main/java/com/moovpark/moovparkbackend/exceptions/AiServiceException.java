package com.moovpark.moovparkbackend.exceptions;

import org.springframework.http.HttpStatus;

import java.util.Map;

/**
 * Failure of the downstream ai-service, mapped to a status that tells the client who is at fault:
 * 402 credits exhausted, 502 provider/ai-service failure or invalid output, 503 ai-service unreachable.
 *
 * <p>Extends {@link BusinessException} so existing callers that catch it (e.g. batch workflows that stop on
 * {@code AI_CREDITS_EXHAUSTED}) keep working; {@link GlobalExceptionHandler} picks the more specific handler.
 * Messages are generic: no upstream body or stack trace reaches the client.</p>
 */
public class AiServiceException extends BusinessException {
    public static final String CREDITS_EXHAUSTED = "AI_CREDITS_EXHAUSTED";
    public static final String PROVIDER_FAILED = "AI_PROVIDER_FAILED";
    public static final String UNAVAILABLE = "AI_SERVICE_UNAVAILABLE";

    private final HttpStatus status;

    private AiServiceException(HttpStatus status, String errorCode, String message, Map<String, Object> properties) {
        super(errorCode, message, properties);
        this.status = status;
    }

    public static AiServiceException creditsExhausted() {
        return new AiServiceException(HttpStatus.PAYMENT_REQUIRED, CREDITS_EXHAUSTED,
                "AI credits are insufficient.", Map.of());
    }

    public static AiServiceException providerFailed(String message) {
        return new AiServiceException(HttpStatus.BAD_GATEWAY, PROVIDER_FAILED, message, Map.of());
    }

    public static AiServiceException unavailable() {
        return new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, UNAVAILABLE,
                "AI service unavailable. Please try again later.", Map.of());
    }

    public HttpStatus getStatus() {
        return status;
    }
}
