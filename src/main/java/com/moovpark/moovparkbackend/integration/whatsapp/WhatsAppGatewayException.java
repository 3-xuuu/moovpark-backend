package com.moovpark.moovparkbackend.integration.whatsapp;

/** Lỗi khi gọi WhatsApp Cloud API. {@code retryable}: lỗi tạm (mạng, 429, 5xx); false = thử lại vô ích. */
public class WhatsAppGatewayException extends RuntimeException {

    private final boolean retryable;

    public WhatsAppGatewayException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public WhatsAppGatewayException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
