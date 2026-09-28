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

    public BusinessException(String message) {
        this(null, message);
    }

    public BusinessException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    /** null = lỗi nghiệp vụ thường, client hiện nguyên message. */
    public String getErrorCode() {
        return errorCode;
    }
}
