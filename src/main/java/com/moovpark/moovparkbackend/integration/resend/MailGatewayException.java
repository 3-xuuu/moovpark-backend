package com.moovpark.moovparkbackend.integration.resend;

/** Lỗi khi gửi thư qua {@link MailGateway}. */
public class MailGatewayException extends RuntimeException {

    private final boolean retryable;

    public MailGatewayException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public MailGatewayException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    /** true = lỗi tạm (mạng, 429, 5xx) nên thử lại; false = lỗi vĩnh viễn (sai khoá, địa chỉ không hợp lệ). */
    public boolean isRetryable() {
        return retryable;
    }
}
