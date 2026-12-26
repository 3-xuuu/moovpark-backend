package com.moovpark.moovparkbackend.exceptions;

import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.postgresql.util.ServerErrorMessage;
import com.moovpark.moovparkbackend.utils.SqlConstraints;
import org.springframework.beans.ConversionNotSupportedException;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.validation.method.MethodValidationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.HttpMediaTypeException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.sql.SQLException;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * GlobalExceptionHandler - RFC 7807 Problem Detail (Spring 6)
 * Quản lý tập trung mọi lỗi ném ra từ Controller (hoặc Filter nếu Spring Security delegate tới Controller).
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /** Service gọi {@code orElseThrow(EntityNotFoundException)} cho id không có: đó là 404, không phải lỗi máy chủ. */
    @ExceptionHandler(jakarta.persistence.EntityNotFoundException.class)
    public ProblemDetail handleEntityNotFound(jakarta.persistence.EntityNotFoundException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problemDetail.setTitle("Resource Not Found");
        problemDetail.setType(URI.create("https://moovpark.com/errors/not-found"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", ex.getMessage());
        return problemDetail;
    }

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
        if (ex.getErrorCode() != null) {
            problemDetail.setProperty("errorCode", ex.getErrorCode());
        }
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

    @ExceptionHandler(BotVerificationUnavailableException.class)
    public ProblemDetail handleBotVerificationUnavailable(BotVerificationUnavailableException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        problemDetail.setTitle("Human Verification Unavailable");
        problemDetail.setType(URI.create("https://moovpark.com/errors/bot-verification-unavailable"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", ex.getMessage());
        problemDetail.setProperty("errorCode", BotVerificationUnavailableException.ERROR_CODE);
        return problemDetail;
    }

    /** ai-service failures: 402 credits, 502 provider failure / invalid output, 503 unreachable. errorCode kept in body. */
    @ExceptionHandler(AiServiceException.class)
    public ProblemDetail handleAiServiceException(AiServiceException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(ex.getStatus(), ex.getMessage());
        problemDetail.setTitle("AI Service Error");
        problemDetail.setType(URI.create("https://moovpark.com/errors/ai-service"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", ex.getMessage());
        problemDetail.setProperty("errorCode", ex.getErrorCode());
        ex.getProperties().forEach(problemDetail::setProperty);
        return problemDetail;
    }

    /** Hai thao tác cùng sửa một dòng có {@code @Version}: bên sau được mời tải lại thay vì nhận lỗi 500. */
    @ExceptionHandler(org.springframework.dao.OptimisticLockingFailureException.class)
    public ProblemDetail handleStaleWrite(org.springframework.dao.OptimisticLockingFailureException ex) {
        String message = "Someone else just changed this. Refresh and try again.";
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, message);
        problemDetail.setTitle("Conflict");
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", message);
        problemDetail.setProperty("errorCode", "STALE_WRITE");
        return problemDetail;
    }

    @ExceptionHandler(BusinessException.class)
    public ProblemDetail handleBusinessException(BusinessException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problemDetail.setTitle("Business Error");
        problemDetail.setType(URI.create("https://moovpark.com/errors/business-error"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", ex.getMessage());
        // Chỉ khi có mã: client dịch theo errorCode, không có thì hiện message như cũ.
        if (ex.getErrorCode() != null) {
            problemDetail.setProperty("errorCode", ex.getErrorCode());
        }
        ex.getProperties().forEach(problemDetail::setProperty);
        return problemDetail;
    }

    @ExceptionHandler(ConflictException.class)
    public ProblemDetail handleConflictException(ConflictException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problemDetail.setTitle("Data Conflict");
        problemDetail.setType(URI.create("https://moovpark.com/errors/conflict"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", ex.getMessage());
        problemDetail.setProperty("errorCode", ex.getErrorCode());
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
        SQLException sql = SqlConstraints.findSqlException(ex);
        if (sql == null || !SqlConstraints.SQLSTATE_UNIQUE_VIOLATION.equals(sql.getSQLState())) {
            // FK / NOT NULL / CHECK / không phải lỗi SQL: đúng đường cũ — 500 + stack trace.
            return handleGlobalException(ex);
        }

        String constraint = SqlConstraints.constraintNameOf(sql);
        String message;
        if (CONSTRAINT_USERS_EMAIL_HASH.equals(constraint)) {
            message = "Email already exists.";
        } else if (CONSTRAINT_USERS_USERNAME_HASH.equals(constraint)) {
            message = "Username already exists.";
        } else {
            log.warn("Unique violation on constraint '{}' (no specific message mapped): {}",
                    constraint, sql.getMessage());
            message = "Duplicate data or constraint violation.";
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

    /**
     * ROLE-AUDIT Đợt F, truy gốc (23/09/2026): rà LẠI TOÀN BỘ danh sách exception Spring MVC /
     * Spring Security / Bean Validation tự sinh kèm status riêng, đối chiếu bytecode thật
     * (javap trên spring-web/webmvc/beans-6.2.3.jar, KHÔNG đoán qua tài liệu) để tìm nốt những
     * gì còn rơi vào {@link #handleGlobalException}. Đây là lần thứ 3 cùng một lớp lỗi bị phát
     * hiện riêng lẻ (credit-wallet 401→500 ở MỤC 0-A, rồi 34 endpoint ở F6) — làm một lần cho đủ
     * thay vì vá tiếp từng cái khi bị phát hiện.
     *
     * <p>{@code TypeMismatchException}: ném khi giá trị {@code @PathVariable}/{@code @RequestParam}
     * không convert được sang kiểu khai báo (vd {@code GET /api/students/abc} với {id} kiểu
     * {@code Long}) — lỗi CỦA CLIENT. Xác nhận qua javap: lớp này (và
     * {@code MethodArgumentTypeMismatchException} kế thừa nó) KHÔNG implement {@code ErrorResponse}
     * — khác với phần lớn exception MVC khác đã được Spring 6 gắn sẵn status, lớp này hoàn toàn
     * không tự mang status nào, dựa vào quy ước xử lý riêng của
     * {@code ResponseEntityExceptionHandler} (app này không kế thừa lớp đó — xem class Javadoc) —
     * nên trước bản vá này chắc chắn rơi thẳng xuống catch-all.</p>
     */
    @ExceptionHandler(TypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(TypeMismatchException ex) {
        String message = "Invalid value" + (ex.getPropertyName() != null ? " for '" + ex.getPropertyName() + "'" : "")
                + ": " + ex.getValue();
        log.debug("Type mismatch: {}", message);

        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, message);
        problemDetail.setTitle("Bad Request");
        problemDetail.setType(URI.create("https://moovpark.com/errors/bad-request"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", message);
        return problemDetail;
    }

    /**
     * {@code ConversionNotSupportedException} kế thừa {@link TypeMismatchException} nhưng bản
     * chất khác hẳn: KHÔNG có Converter/PropertyEditor nào đăng ký cho kiểu đích — lỗi cấu hình
     * CỦA SERVER, không phải giá trị sai của client. Giữ 500, đúng quy ước
     * {@code ResponseEntityExceptionHandler.handleConversionNotSupported} của chính Spring (khác
     * {@code handleTypeMismatch} ở trên). Khai riêng để KHÔNG bị rơi vào handler 400 phía trên qua
     * kế thừa — Spring chọn handler khớp kiểu cụ thể nhất với type thật của exception, nên khai
     * tường minh ở đây luôn thắng {@code TypeMismatchException} cho đúng riêng lớp con này.
     */
    @ExceptionHandler(ConversionNotSupportedException.class)
    public ProblemDetail handleConversionNotSupported(ConversionNotSupportedException ex) {
        return handleGlobalException(ex);
    }

    /**
     * {@code BindException} thô — request bind vào một object thường (implicit
     * {@code @ModelAttribute} cho param không phải {@code @RequestBody}) mà không có tham số
     * {@code BindingResult} theo sau để tự bắt lỗi. {@link MethodArgumentNotValidException} (case
     * {@code @Valid @RequestBody}, đã có handler riêng phía trên) là lớp con của chính
     * {@code BindException} — handler cụ thể hơn đó vẫn thắng cho đúng case của nó, đây chỉ bắt
     * phần còn lại. Hiện KHÔNG có endpoint nào trong app dùng kiểu bind ngầm này (rà bằng grep,
     * toàn bộ dùng {@code @RequestParam}/{@code @PathVariable} riêng lẻ hoặc {@code @RequestBody}
     * + {@code @Valid}) — thêm phòng hờ, cùng lý do với {@link #handleBeanValidation}.
     */
    @ExceptionHandler(BindException.class)
    public ProblemDetail handleBindException(BindException ex) {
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
     * Bean Validation trên tham số PHƯƠNG THỨC của một bean Spring quản lý (vd {@code @Validated}
     * trên {@code @Service}/{@code @Component} kèm {@code @Min}/{@code @Positive}...) — KHÁC với
     * validate tham số controller (case đó ra {@code HandlerMethodValidationException}, đã có
     * handler qua {@link #handleResponseStatusException} vì lớp đó kế thừa thẳng
     * {@link ResponseStatusException}, xác nhận qua javap). Cả
     * {@code jakarta.validation.ConstraintViolationException} (đường Hibernate Validator cổ điển)
     * lẫn {@code MethodValidationException} (đường mặc định mới của Spring 6.1+ cho bean thường)
     * đều KHÔNG implement {@code ErrorResponse} — không có handler thì rơi thẳng 500 cho một lỗi
     * rõ ràng là CỦA CLIENT (giá trị không đạt ràng buộc), giống hệt lớp lỗi đã vá 2 lần trước.
     *
     * <p>Hiện KHÔNG có bean nào trong app kích hoạt được 2 exception này — rà bằng grep,
     * {@code @Validated} chỉ xuất hiện đúng 1 chỗ ({@code AdminInvoiceController}, cấp
     * controller, 0 tham số nào gắn ràng buộc thật) — thêm phòng hờ để người sau gắn
     * {@code @Min}/{@code @Positive} vào một bean {@code @Validated} không lặp lại đúng lớp lỗi
     * này lần thứ 4.</p>
     */
    @ExceptionHandler({ConstraintViolationException.class, MethodValidationException.class})
    public ProblemDetail handleBeanValidation(Exception ex) {
        String message = "Validation failed for method parameters.";
        if (ex instanceof ConstraintViolationException cve && !cve.getConstraintViolations().isEmpty()) {
            message = cve.getConstraintViolations().stream()
                    .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .collect(Collectors.joining("; "));
        }
        log.debug("Bean validation failure ({}): {}", ex.getClass().getSimpleName(), message);

        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, message);
        problemDetail.setTitle("Validation Error");
        problemDetail.setType(URI.create("https://moovpark.com/errors/validation-error"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("message", message);
        return problemDetail;
    }

    /**
     * <p>Cả họ exception hạ tầng Spring MVC còn lại tự mang status riêng qua interface
     * {@link ErrorResponse} (Spring 6+) nhưng chưa có handler nào ở trên bắt riêng — CÙNG NGUYÊN
     * NHÂN với {@link ResponseStatusException} (MỤC 0-A) và
     * {@code MissingServletRequestParameterException}/{@code MultipartException}/
     * {@code HttpMessageNotReadableException} (F6): app này KHÔNG bật
     * {@code spring.mvc.problemdetails.enabled} (xác nhận grep toàn repo — 0 kết quả) và
     * {@code GlobalExceptionHandler} là {@code @RestControllerAdvice} thuần, không kế thừa
     * {@code ResponseEntityExceptionHandler} — nên KHÔNG exception MVC chuẩn nào được Spring tự
     * xử lý miễn phí, MỌI loại đều cần {@code @ExceptionHandler} tường minh hoặc rơi thẳng
     * catch-all. Một handler DÙNG CHUNG interface {@code ErrorResponse} (thay vì viết lại status
     * cho từng lớp — exception đã tự biết status đúng của nó rồi) đóng cả họ này một lần:</p>
     *
     * <ul>
     *   <li>{@link ServletRequestBindingException} (400) — che luôn { {@code MissingRequestValueException},
     *   {@code MissingPathVariableException}, {@code MissingRequestHeaderException},
     *   {@code MissingMatrixVariableException}, {@code MissingRequestCookieException} } qua kế
     *   thừa (xác nhận qua javap: cả 5 lớp con đều kế thừa thẳng lớp này, không lớp nào override
     *   {@code getStatusCode()} riêng — trừ {@code MissingServletRequestParameterException}, lớp
     *   con duy nhất ĐÃ có handler cụ thể hơn ở {@link #handleBadRequestBinding}, vẫn thắng đúng
     *   theo độ cụ thể).</li>
     *   <li>{@link MissingServletRequestPartException} (400) — thiếu file multipart bắt buộc.</li>
     *   <li>{@link HttpMediaTypeException} (415/406) — che luôn {@code HttpMediaTypeNotSupportedException}
     *   VÀ {@code HttpMediaTypeNotAcceptableException} qua kế thừa.</li>
     *   <li>{@link HttpRequestMethodNotSupportedException} (405) — gọi sai HTTP method (vd DELETE
     *   vào route chỉ có GET/POST).</li>
     *   <li>{@link NoHandlerFoundException} (404) — chỉ thật sự ném ra khi
     *   {@code spring.mvc.throw-exception-if-no-handler-found=true} (app này KHÔNG bật, dùng
     *   {@link NoResourceFoundException} — đã có handler riêng phía trên); giữ ở đây để không lặp
     *   lại lỗ hổng nếu cấu hình đó đổi sau này.</li>
     *   <li>{@link AsyncRequestTimeoutException} (503) — request async (SSE/DeferredResult) quá
     *   giờ.</li>
     *   <li>{@link ErrorResponseException} — lưới hứng chung cho MỌI lớp con trực tiếp KHÁC
     *   {@link ResponseStatusException} (đã có handler cụ thể hơn ở
     *   {@link #handleResponseStatusException}, vẫn thắng đúng theo độ cụ thể) — phòng hờ Spring
     *   phiên bản sau thêm lớp con mới.</li>
     * </ul>
     *
     * <p>ĐÃ KIỂM, KHÔNG đưa vào đây vì đúng là phải giữ 500 (server lỗi thật, không phải input
     * sai của client): {@code HttpMessageNotWritableException} (serialize response thất bại) và
     * {@code ConversionNotSupportedException} (ở trên, không có Converter đăng ký) — xác nhận qua
     * javap cả hai KHÔNG implement {@code ErrorResponse}, đúng chủ đích của Spring.</p>
     */
    @ExceptionHandler({
            ServletRequestBindingException.class,
            MissingServletRequestPartException.class,
            HttpMediaTypeException.class,
            HttpRequestMethodNotSupportedException.class,
            NoHandlerFoundException.class,
            AsyncRequestTimeoutException.class,
            ErrorResponseException.class
    })
    public ProblemDetail handleFrameworkErrorResponse(ErrorResponse ex) {
        HttpStatusCode status = ex.getStatusCode();
        ProblemDetail body = ex.getBody();
        String message = body.getDetail() != null ? body.getDetail() : status.toString();

        if (status.is5xxServerError()) {
            log.error("Framework ErrorResponse {} ({}): {}", status, ex.getClass().getSimpleName(), message,
                    (Throwable) ex);
        } else {
            log.debug("Framework ErrorResponse {} ({}): {}", status, ex.getClass().getSimpleName(), message);
        }

        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, message);
        problemDetail.setTitle(body.getTitle() != null ? body.getTitle() : status.toString());
        problemDetail.setType(URI.create("https://moovpark.com/errors/" + status.value()));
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
