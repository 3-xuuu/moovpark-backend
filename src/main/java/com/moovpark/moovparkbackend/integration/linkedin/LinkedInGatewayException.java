package com.moovpark.moovparkbackend.integration.linkedin;

/** Lỗi gọi LinkedIn. {@code retryable}: mạng/429/5xx; false: token/quyền/URL sai. */
public class LinkedInGatewayException extends RuntimeException {

    private final boolean retryable;

    public LinkedInGatewayException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public LinkedInGatewayException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
