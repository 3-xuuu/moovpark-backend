package com.moovpark.moovparkbackend.exceptions;

/**
 * Caller đã xác thực nhưng KHÔNG được phép chạm tài nguyên này.
 *
 * <p>Tách khỏi {@link BusinessException} (map 400): "sai nghiệp vụ" và "không có
 * quyền" là hai chuyện khác nhau, client xử lý khác nhau. Cũng không dùng
 * Spring {@code AccessDeniedException} vì exception ném từ trong controller
 * không đi qua filter chain của Security nên sẽ rơi vào handler chung → 500.</p>
 */
public class ForbiddenException extends RuntimeException {
    private final String errorCode;

    public ForbiddenException(String message) {
        this(null, message);
    }

    /** {@code errorCode}: mã máy đọc (vd ATTENDANCE_WINDOW_CLOSED) để client phân biệt các lý do bị từ chối. */
    public ForbiddenException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
