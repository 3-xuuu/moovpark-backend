package com.moovpark.moovparkbackend.integration.zalo;

/** Lỗi khi gọi Zalo OA. {@code retryable}: lỗi tạm (mạng, 429, 5xx, token vừa hết hạn); false = thử lại vô ích. */
public class ZaloGatewayException extends RuntimeException {

    private final boolean retryable;

    public ZaloGatewayException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public ZaloGatewayException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
