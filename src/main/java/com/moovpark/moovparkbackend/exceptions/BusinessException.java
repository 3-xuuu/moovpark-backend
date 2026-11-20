package com.moovpark.moovparkbackend.exceptions;

/**
 * Lỗi nghiệp vụ → 400 (xem {@link GlobalExceptionHandler#handleBusinessException}).
 *
 * <p>{@code errorCode} (tuỳ chọn) là mã máy đọc để client tự dịch câu thông báo sang
 * ngôn ngữ của người dùng — message chỉ là tiếng Anh cho staff/log. Trùng tên field
 * {@code errorCode} với body lỗi của AuthController (vd INACTIVE_USER) để FE đọc một kiểu.</p>
 */
public class BusinessException extends RuntimeException {

    private final String errorCode;
    private final java.util.Map<String, Object> properties;

    public BusinessException(String message) {
        this(null, message);
    }

    public BusinessException(String errorCode, String message) {
        this(errorCode, message, java.util.Map.of());
    }

    /**
     * Kèm thuộc tính phụ vào ProblemDetail (vd {@code credits}, {@code balanceCredits}) để client hiện số cụ thể mà không phải
     * phân tích câu thông báo.
     */
    public BusinessException(String errorCode, String message, java.util.Map<String, Object> properties) {
        super(message);
        this.errorCode = errorCode;
        this.properties = properties == null ? java.util.Map.of() : java.util.Map.copyOf(properties);
    }

    public java.util.Map<String, Object> getProperties() {
        return properties;
    }

    /** null = lỗi nghiệp vụ thường, client hiện nguyên message. */
    public String getErrorCode() {
        return errorCode;
    }
}
