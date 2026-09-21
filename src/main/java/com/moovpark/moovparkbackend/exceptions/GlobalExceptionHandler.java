package com.moovpark.moovparkbackend.exceptions;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * GlobalExceptionHandler - RFC 7807 Problem Detail (Spring 6)
 * Quản lý tập trung mọi lỗi ném ra từ Controller (hoặc Filter nếu Spring Security delegate tới Controller).
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problemDetail.setTitle("Resource Not Found");
        problemDetail.setType(URI.create("https://moovpark.com/errors/not-found"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", ex.getMessage());
        return problemDetail;
    }

    /**
     * URL không khớp handler nào.
     *
     * <p>WHY tồn tại: không có handler riêng thì {@code NoResourceFoundException}
     * rơi xuống bộ bắt-tất-cả {@code Exception.class} và MỌI url gõ sai trong toàn
     * app trả về 500. Hậu quả: client không phân biệt được "sai đường dẫn" với
     * "server sập", tỷ lệ 5xx bị bơm bởi mỗi con bot quét url, và log ghi
     * "Unhandled System Exception" cho một sự việc hoàn toàn bình thường.</p>
     *
     * <p>Log mức DEBUG, không WARN/ERROR: 404 là chuyện thường ngày.</p>
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ProblemDetail handleNoResourceFound(NoResourceFoundException ex) {
        log.debug("No handler for path: {}", ex.getResourcePath());
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND, "No endpoint matches this path.");
        problemDetail.setTitle("Endpoint Not Found");
        problemDetail.setType(URI.create("https://moovpark.com/errors/not-found"));
        problemDetail.setProperty("timestamp", Instant.now());
        // Không echo lại nguyên path do client gửi — tránh reflected content trong body lỗi.
        problemDetail.setProperty("message", "No endpoint matches this path.");
        return problemDetail;
    }

    @ExceptionHandler(ForbiddenException.class)
    public ProblemDetail handleForbidden(ForbiddenException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        problemDetail.setTitle("Forbidden");
        problemDetail.setType(URI.create("https://moovpark.com/errors/forbidden"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", ex.getMessage());
        return problemDetail;
    }

    /** Method-level Spring Security denials must remain 403, not fall through to 500. */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex) {
        String message = "Access denied.";
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, message);
        problemDetail.setTitle("Forbidden");
        problemDetail.setType(URI.create("https://moovpark.com/errors/forbidden"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", message);
        return problemDetail;
    }

    @ExceptionHandler(RateLimitedException.class)
    public ProblemDetail handleRateLimited(RateLimitedException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        problemDetail.setTitle("Too Many Requests");
        problemDetail.setType(URI.create("https://moovpark.com/errors/rate-limited"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", ex.getMessage());
        return problemDetail;
    }

    @ExceptionHandler(BusinessException.class)
    public ProblemDetail handleBusinessException(BusinessException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problemDetail.setTitle("Business Error");
        problemDetail.setType(URI.create("https://moovpark.com/errors/business-error"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", ex.getMessage());
        return problemDetail;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problemDetail.setTitle("Invalid Argument");
        problemDetail.setType(URI.create("https://moovpark.com/errors/invalid-argument"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", ex.getMessage());
        return problemDetail;
    }

    /**
     * Vi phạm ràng buộc UNIQUE/FK ở tầng DB đến được đây nghĩa là request đã VƯỢT QUA
     * check "existsBy…" ở tầng service — 2 request tạo cùng email/username gần như
     * đồng thời (TOCTOU: check-rồi-tạo không khoá, xem docs/ROLE-FIX-LOG.md mục "vấn đề
     * email/username trùng", 21/09/2026). DB là lưới chặn cuối cùng, đúng thiết kế —
     * nhưng không được để rơi xuống {@link #handleGlobalException} thành 500 "lỗi hệ
     * thống" khi bản chất là người dùng đến sau vài mili-giây.
     *
     * <p>WHY gom MỘT chỗ ở đây thay vì try/catch riêng từng nơi tạo user
     * (StaffServiceImpl, PartnerServiceImpl, LeadServiceImpl,
     * ParentProvisioningServiceImpl, StudentServiceImpl, TeacherManagementServiceImpl):
     * mọi {@code save()}/{@code saveAndFlush()} ném {@link DataIntegrityViolationException}
     * đều nổi lên tới đây qua {@code @RestControllerAdvice}, bất kể ném ra từ service
     * nào — không cần sửa 6 nơi.</p>
     *
     * <p>Nhận diện qua tên constraint trong message gốc (Postgres luôn kèm tên
     * constraint khi báo lỗi UNIQUE) — cách duy nhất không phụ thuộc DB vendor cụ thể
     * mà JPA/Hibernate lộ ra ở tầng exception chung.</p>
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        String rootMessage = ex.getMostSpecificCause() != null
                ? ex.getMostSpecificCause().getMessage()
                : ex.getMessage();

        String message;
        if (rootMessage != null && rootMessage.contains("uq_users_email_hash")) {
            message = "Email đã tồn tại.";
        } else if (rootMessage != null && rootMessage.contains("uq_users_username_hash")) {
            message = "Tên đăng nhập đã tồn tại.";
        } else {
            log.warn("Unhandled DataIntegrityViolationException: {}", rootMessage);
            message = "Dữ liệu bị trùng hoặc vi phạm ràng buộc.";
        }

        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, message);
        problemDetail.setTitle("Data Conflict");
        problemDetail.setType(URI.create("https://moovpark.com/errors/conflict"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", message);
        return problemDetail;
    }

    @ExceptionHandler(IllegalStateException.class)
    public ProblemDetail handleIllegalState(IllegalStateException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problemDetail.setTitle("Conflict / Illegal State");
        problemDetail.setType(URI.create("https://moovpark.com/errors/conflict"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", ex.getMessage());
        return problemDetail;
    }

    /**
     * File upload vuot gioi han multipart (spring.servlet.multipart.max-*).
     *
     * <p>WHY handler rieng: khong co no thi exception nay roi xuong bo bat-tat-ca
     * {@code Exception.class} -> tra 500 "unexpected error" khien user tuong server sap.
     * Dung nghia la 413 Payload Too Large + message ro "file qua lon", client hien
     * duoc thong bao dang hoang thay vi loi he thong.</p>
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        String msg = "File is too large. Maximum upload size exceeded.";
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.PAYLOAD_TOO_LARGE, msg);
        problemDetail.setTitle("Payload Too Large");
        problemDetail.setType(URI.create("https://moovpark.com/errors/payload-too-large"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", msg);
        return problemDetail;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidationExceptions(MethodArgumentNotValidException ex) {
        String defaultMsg = "Validation failed for request parameters.";
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, defaultMsg);
        problemDetail.setTitle("Validation Error");
        problemDetail.setType(URI.create("https://moovpark.com/errors/validation-error"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", defaultMsg);
 
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                errors.put(error.getField(), error.getDefaultMessage()));
        problemDetail.setProperty("invalidParams", errors);
 
        return problemDetail;
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGlobalException(Exception ex) {
        // TUYỆT ĐỐI KHÔNG TRẢ STACK TRACE RA CLIENT
        log.error("Unhandled System Exception: {}", ex.getMessage(), ex); // Log nội bộ
 
        String defaultMsg = "An unexpected error occurred. Please try again later.";
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, defaultMsg);
        problemDetail.setTitle("Internal Server Error");
        problemDetail.setType(URI.create("https://moovpark.com/errors/internal-server-error"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", defaultMsg);
        return problemDetail;
    }
}
