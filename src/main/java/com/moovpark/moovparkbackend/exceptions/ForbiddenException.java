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
    public ForbiddenException(String message) {
        super(message);
    }
}
