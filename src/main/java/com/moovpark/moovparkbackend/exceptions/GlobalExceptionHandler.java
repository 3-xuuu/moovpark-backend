package com.moovpark.moovparkbackend.exceptions;

import lombok.extern.slf4j.Slf4j;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.sql.SQLException;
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

    /** SQLState chuẩn SQL (lớp 23) — chỉ mã này là "người dùng đến sau", các mã khác là bug. */
    private static final String SQLSTATE_UNIQUE_VIOLATION = "23505";
    private static final String CONSTRAINT_USERS_EMAIL_HASH = "uq_users_email_hash";
    private static final String CONSTRAINT_USERS_USERNAME_HASH = "uq_users_username_hash";

    /**
     * Vi phạm UNIQUE ở tầng DB đến được đây nghĩa là request đã VƯỢT QUA check
     * "existsBy…" ở tầng service — 2 request tạo cùng email/username gần như đồng thời
     * (TOCTOU: check-rồi-tạo không khoá, xem docs/security/ROLE-FIX-LOG.md mục "vấn đề
     * email/username trùng", 21/09/2026) — hoặc một đường ghi không hề có check
     * ({@code StaffServiceImpl.updateStaff} đổi email không gọi validateEmailNotTaken).
     * DB là lưới chặn cuối cùng, đúng thiết kế — nhưng không được để rơi xuống
     * {@link #handleGlobalException} thành 500 "lỗi hệ thống" khi bản chất là người
     * dùng đến sau vài mili-giây.
     *
     * <p>WHY gom MỘT chỗ ở đây thay vì try/catch riêng từng nơi tạo user
     * (StaffServiceImpl, PartnerServiceImpl, LeadServiceImpl,
     * ParentProvisioningServiceImpl, StudentServiceImpl, TeacherManagementServiceImpl):
     * mọi {@code save()}/{@code saveAndFlush()} ném {@link DataIntegrityViolationException}
     * đều nổi lên tới đây qua {@code @RestControllerAdvice}, bất kể ném ra từ service
     * nào — không cần sửa 6 nơi.</p>
     *
     * <p>Phân loại theo <b>SQLState</b> ({@link SQLException#getSQLState()}), KHÔNG theo
     * chuỗi thông báo: {@code DataIntegrityViolationException} của Spring gộp cả FK
     * (23503), NOT NULL (23502), CHECK (23514) — những cái đó là bug code (ghi thiếu
     * cột, trỏ id không tồn tại), không phải "dữ liệu trùng", nên phải giữ nguyên 500 +
     * {@code log.error} kèm stack trace như trước commit 889047e để còn truy được. Chỉ
     * 23505 (unique_violation) mới là 409. Tên constraint lấy từ
     * {@link ServerErrorMessage#getConstraint()} (trường riêng driver Postgres gửi kèm,
     * không parse message) — không có thì coi là constraint "khác".</p>
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        SQLException sql = findSqlException(ex);
        if (sql == null || !SQLSTATE_UNIQUE_VIOLATION.equals(sql.getSQLState())) {
            // FK / NOT NULL / CHECK / không phải lỗi SQL: đúng đường cũ — 500 + stack trace.
            return handleGlobalException(ex);
        }

        String constraint = constraintNameOf(sql);
        String message;
        if (CONSTRAINT_USERS_EMAIL_HASH.equals(constraint)) {
            message = "Email đã tồn tại.";
        } else if (CONSTRAINT_USERS_USERNAME_HASH.equals(constraint)) {
            message = "Tên đăng nhập đã tồn tại.";
        } else {
            log.warn("Unique violation on constraint '{}' (no specific message mapped): {}",
                    constraint, sql.getMessage());
            message = "Dữ liệu bị trùng hoặc vi phạm ràng buộc.";
        }

        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, message);
        problemDetail.setTitle("Data Conflict");
        problemDetail.setType(URI.create("https://moovpark.com/errors/conflict"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", message);
        return problemDetail;
    }

    /**
     * {@link SQLException} đầu tiên trong chuỗi cause (Spring → Hibernate
     * ConstraintViolationException → PSQLException). Có chặn vòng lặp — một số exception
     * trả chính nó làm cause.
     */
    private static SQLException findSqlException(Throwable ex) {
        Throwable current = ex;
        for (int depth = 0; current != null && depth < 32; depth++) {
            if (current instanceof SQLException sqlException) {
                return sqlException;
            }
            if (current.getCause() == current) {
                break;
            }
            current = current.getCause();
        }
        return null;
    }

    private static String constraintNameOf(SQLException sql) {
        if (sql instanceof PSQLException psql && psql.getServerErrorMessage() != null) {
            return psql.getServerErrorMessage().getConstraint();
        }
        return null;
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

    /**
     * {@link ResponseStatusException} mang status THẬT do code chủ động ném (401 sai
     * service-key ở {@code AiCreditWalletController}/{@code AiContextController}/
     * {@code AiIntakeController}, 404/409 ở {@code AiSuggestedQuestionServiceImpl}, 502
     * upstream lỗi ở {@code HybeLiveSessionClient}...). TRƯỚC handler này không tồn tại
     * → mọi trường hợp trên rơi xuống {@link #handleGlobalException}, bị ép cứng thành
     * 500 bất kể status thật — phát hiện khi đối chiếu docker log prod: {@code verify()}
     * ném đúng 401 nhưng client nhận 500 (Đợt E MỤC 0-A, docs/security/ROLE-FIX-LOG.md).
     *
     * <p>WHY tách khỏi {@link #handleGlobalException} thay vì chỉ đổi handler đó: Spring
     * chọn {@code @ExceptionHandler} theo kiểu cụ thể nhất khớp exception, không theo thứ
     * tự khai báo trong class — {@link ResponseStatusException} sẽ tự khớp handler NÀY
     * trước {@code Exception.class} dù đặt ở đâu trong file. Đặt trước
     * {@code handleGlobalException} chỉ để đọc code theo đúng thứ tự ưu tiên logic.</p>
     *
     * <p>Log mức DEBUG cho 4xx (client lỗi, không phải bug), ERROR kèm stack trace cho
     * 5xx (upstream/hệ thống lỗi, cùng mức như {@link #handleGlobalException}) — không
     * làm ngập log ERROR bằng những request "sai key"/"not found" bình thường.</p>
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail handleResponseStatusException(ResponseStatusException ex) {
        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        String message = ex.getReason() != null ? ex.getReason() : status.getReasonPhrase();

        if (status.is5xxServerError()) {
            log.error("ResponseStatusException {}: {}", status.value(), message, ex);
        } else {
            log.debug("ResponseStatusException {}: {}", status.value(), message);
        }

        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, message);
        problemDetail.setTitle(status.getReasonPhrase());
        problemDetail.setType(URI.create("https://moovpark.com/errors/" + status.value()));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", message);
        return problemDetail;
    }

    /**
     * ROLE-AUDIT Đợt F6 (23/09/2026): phát hiện khi điều tra 34 endpoint trả 500 bất
     * ngờ trong contract test MỤC 1 — TOÀN BỘ 34 case đều CÙNG một nguyên nhân,
     * không phải bug nghiệp vụ riêng lẻ nào: thiếu {@code @RequestParam} bắt buộc
     * (30 case {@link MissingServletRequestParameterException}), gửi JSON thay vì
     * multipart cho endpoint nhận file (3 case {@link MultipartException}), hoặc
     * thiếu hẳn request body (1 case {@link HttpMessageNotReadableException}) — cả
     * 3 lớp exception này Spring MVC tự map 400 theo mặc định, nhưng
     * {@code @RestControllerAdvice} có {@code @ExceptionHandler(Exception.class)}
     * BẮT TRƯỚC hành vi mặc định đó (Spring chọn handler khớp kiểu CỤ THỂ nhất
     * trong số các {@code @ExceptionHandler} đã khai, không phải hành vi framework
     * chưa bị override) → rơi thẳng xuống {@link #handleGlobalException}, ép 500.
     * CÙNG LỚP LỖI với {@link ResponseStatusException} đã vá ở Đợt E MỤC 0-A (event
     * credit-wallet: request thiếu dữ liệu, tưởng "server sập" nhưng thực ra là
     * "thiếu tham số" — chỉ hiện sai mã, không phải lỗ hổng phân quyền).
     *
     * <p>Log DEBUG (client gửi thiếu, không phải bug server) — khác {@code ERROR}
     * của {@link #handleGlobalException}.</p>
     */
    @ExceptionHandler({MissingServletRequestParameterException.class, MultipartException.class,
            HttpMessageNotReadableException.class})
    public ProblemDetail handleBadRequestBinding(Exception ex) {
        String message = "Missing or malformed request data: " + ex.getMessage();
        log.debug("Bad request binding ({}): {}", ex.getClass().getSimpleName(), ex.getMessage());

        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, message);
        problemDetail.setTitle("Bad Request");
        problemDetail.setType(URI.create("https://moovpark.com/errors/bad-request"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", message);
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
