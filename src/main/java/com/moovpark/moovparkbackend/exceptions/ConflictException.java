package com.moovpark.moovparkbackend.exceptions;

/**
 * Dữ liệu đã đổi so với bản client đang xem → 409 (xem {@link GlobalExceptionHandler#handleConflictException}).
 *
 * <p>Khác {@link BusinessException} (400: yêu cầu sai) ở chỗ gửi lại y nguyên sau khi tải lại dữ liệu có thể thành công.
 * {@code errorCode} giúp client phân biệt các loại xung đột để tự xử lý (ví dụ tải lại thẻ khách).</p>
 */
public class ConflictException extends RuntimeException {

    private final String errorCode;

    public ConflictException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
