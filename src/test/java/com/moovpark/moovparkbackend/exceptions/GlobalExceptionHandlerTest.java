package com.moovpark.moovparkbackend.exceptions;

import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.ConversionNotSupportedException;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.method.MethodValidationException;
import org.springframework.validation.method.MethodValidationResult;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Đợt E, Bước 1 MỤC 0-A việc 1 — {@link ResponseStatusException} (status THẬT do code
 * chủ động ném: 401 sai service-key, 404 not found, 409 conflict, 502 upstream lỗi...)
 * trước đây KHÔNG có handler riêng, rơi xuống {@link GlobalExceptionHandler#handleGlobalException}
 * — handler bắt-tất-cả luôn ép 500, bất kể status thật của exception là gì. Phát hiện khi
 * đối chiếu docker log prod: {@code AiCreditWalletController.verify()} ném đúng 401, nhưng
 * client nhận 500 (xem docs/security/ROLE-FIX-LOG.md, Đợt E MỤC 0-A).
 *
 * <p>Unit test thuần (không Spring context) — gọi thẳng method handler, không qua MockMvc,
 * vì mục tiêu là khoá lại HÀNH VI CỦA HANDLER (map status → ProblemDetail), không phải
 * dây nối URL/controller cụ thể nào (phần đó đã có {@code AiServiceKeyStatusIT} kiểm qua
 * HTTP thật cho riêng ca 401 của credit-wallet).</p>
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void responseStatusException401_preservesStatus() {
        ProblemDetail pd = handler.handleResponseStatusException(
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid AI service key"));

        assertEquals(401, pd.getStatus());
        assertEquals("Invalid AI service key", pd.getDetail());
    }

    @Test
    void responseStatusException403_preservesStatus() {
        ProblemDetail pd = handler.handleResponseStatusException(
                new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed"));

        assertEquals(403, pd.getStatus());
        assertEquals("Not allowed", pd.getDetail());
    }

    @Test
    void responseStatusException409_preservesStatus() {
        ProblemDetail pd = handler.handleResponseStatusException(
                new ResponseStatusException(HttpStatus.CONFLICT, "Đã đạt tối đa 5 câu hỏi gợi ý"));

        assertEquals(409, pd.getStatus());
    }

    @Test
    void responseStatusException404_preservesStatus() {
        ProblemDetail pd = handler.handleResponseStatusException(
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Suggested question not found"));

        assertEquals(404, pd.getStatus());
    }

    @Test
    void responseStatusException502_preservesStatus() {
        ProblemDetail pd = handler.handleResponseStatusException(
                new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Không tạo được phòng live HybeLive."));

        assertEquals(502, pd.getStatus());
    }

    /**
     * ROLE-AUDIT Đợt F6 (23/09/2026) — phát hiện điều tra 34 endpoint trả 500 "bất
     * ngờ" trong contract test MỤC 1: cả 34 cùng 1 nguyên nhân — thiếu
     * {@code @RequestParam} bắt buộc, không phải bug nghiệp vụ riêng lẻ nào. Cùng
     * lớp lỗi "status thật bị catch-all ép thành 500" đã vá cho
     * {@link ResponseStatusException} ở MỤC 0-A.
     */
    @Test
    void businessException_withErrorCode_exposesErrorCodeForClientTranslation() {
        ProblemDetail pd = handler.handleBusinessException(
                new BusinessException("PAYMENT_GATEWAY_UNAVAILABLE", "Could not create the PayOS payment link."));

        assertEquals(400, pd.getStatus());
        assertEquals("PAYMENT_GATEWAY_UNAVAILABLE", pd.getProperties().get("errorCode"));
        assertEquals("Could not create the PayOS payment link.", pd.getProperties().get("message"));
    }

    @Test
    void businessException_withoutErrorCode_omitsErrorCode() {
        ProblemDetail pd = handler.handleBusinessException(new BusinessException("Amount must be greater than 0."));

        assertEquals(400, pd.getStatus());
        assertFalse(pd.getProperties().containsKey("errorCode"));
    }

    @Test
    void missingServletRequestParameter_mapsTo400NotUnhandled500() {
        ProblemDetail pd = handler.handleBadRequestBinding(
                new MissingServletRequestParameterException("partnerId", "Integer"));

        assertEquals(400, pd.getStatus());
    }

    @Test
    void multipartException_mapsTo400NotUnhandled500() {
        ProblemDetail pd = handler.handleBadRequestBinding(
                new MultipartException("Current request is not a multipart request"));

        assertEquals(400, pd.getStatus());
    }

    @Test
    void httpMessageNotReadableException_mapsTo400NotUnhandled500() {
        ProblemDetail pd = handler.handleBadRequestBinding(
                new HttpMessageNotReadableException("Required request body is missing"));

        assertEquals(400, pd.getStatus());
    }

    @Test
    void genericException_stillMapsTo500() {
        // Lỗi thật (không chủ động ném status) vẫn phải rơi xuống handleGlobalException -> 500.
        // Không đổi hành vi này — đây là lưới chặn cuối, không phải nơi cần lộ status chi tiết.
        ProblemDetail pd = handler.handleGlobalException(new RuntimeException("unexpected boom"));

        assertEquals(500, pd.getStatus());
    }

    /*
     * ROLE-AUDIT Đợt F, truy gốc (23/09/2026) — rà lại toàn bộ exception Spring MVC / Spring
     * Security / Bean Validation tự sinh kèm status riêng, đối chiếu bytecode thật (javap trên
     * spring-web/webmvc/beans-6.2.3.jar). Mỗi loại bổ sung dưới đây có đúng 1 test khẳng định
     * đúng mã, không phải 500 — xem docs/security/ROLE-FIX-LOG.md để biết vì sao từng loại.
     */

    @Test
    void typeMismatchException_mapsTo400NotUnhandled500() {
        ProblemDetail pd = handler.handleTypeMismatch(
                new TypeMismatchException("abc", Long.class));

        assertEquals(400, pd.getStatus());
    }

    @Test
    void conversionNotSupportedException_staysAt500_notFalselyDowngradedTo400() {
        // Lớp con của TypeMismatchException nhưng nghĩa khác hẳn: KHÔNG có Converter đăng ký —
        // lỗi cấu hình của server, không phải giá trị sai của client. Phải giữ 500.
        ProblemDetail pd = handler.handleConversionNotSupported(
                new ConversionNotSupportedException("abc", Long.class, new RuntimeException("no converter")));

        assertEquals(500, pd.getStatus());
    }

    @Test
    void bindException_mapsTo400NotUnhandled500() {
        ProblemDetail pd = handler.handleBindException(
                new BindException(new Object(), "target"));

        assertEquals(400, pd.getStatus());
    }

    @Test
    void constraintViolationException_mapsTo400NotUnhandled500() {
        ProblemDetail pd = handler.handleBeanValidation(
                new ConstraintViolationException("size must be between 1 and 100", Set.of()));

        assertEquals(400, pd.getStatus());
    }

    @Test
    void methodValidationException_mapsTo400NotUnhandled500() {
        ProblemDetail pd = handler.handleBeanValidation(
                new MethodValidationException(MethodValidationResult.emptyResult()));

        assertEquals(400, pd.getStatus());
    }

    @Test
    void servletRequestBindingException_mapsTo400NotUnhandled500() {
        // Che luôn MissingRequestValueException/MissingPathVariableException/
        // MissingRequestHeaderException/MissingMatrixVariableException/MissingRequestCookieException
        // qua kế thừa (xác nhận qua javap, không unit-test riêng từng lớp con — cùng handler).
        ProblemDetail pd = handler.handleFrameworkErrorResponse(
                new ServletRequestBindingException("Missing required value"));

        assertEquals(400, pd.getStatus());
    }

    @Test
    void missingServletRequestPartException_mapsTo400NotUnhandled500() {
        ProblemDetail pd = handler.handleFrameworkErrorResponse(
                new MissingServletRequestPartException("file"));

        assertEquals(400, pd.getStatus());
    }

    @Test
    void httpMediaTypeNotSupportedException_mapsTo415NotUnhandled500() {
        ProblemDetail pd = handler.handleFrameworkErrorResponse(
                new HttpMediaTypeNotSupportedException("Content-Type not supported"));

        assertEquals(415, pd.getStatus());
    }

    @Test
    void httpMediaTypeNotAcceptableException_mapsTo406NotUnhandled500() {
        ProblemDetail pd = handler.handleFrameworkErrorResponse(
                new HttpMediaTypeNotAcceptableException("No acceptable representation"));

        assertEquals(406, pd.getStatus());
    }

    @Test
    void httpRequestMethodNotSupportedException_mapsTo405NotUnhandled500() {
        ProblemDetail pd = handler.handleFrameworkErrorResponse(
                new HttpRequestMethodNotSupportedException("DELETE"));

        assertEquals(405, pd.getStatus());
    }

    @Test
    void noHandlerFoundException_mapsTo404NotUnhandled500() {
        ProblemDetail pd = handler.handleFrameworkErrorResponse(
                new NoHandlerFoundException("GET", "/api/does-not-exist", new HttpHeaders()));

        assertEquals(404, pd.getStatus());
    }

    @Test
    void asyncRequestTimeoutException_mapsTo503NotUnhandled500() {
        ProblemDetail pd = handler.handleFrameworkErrorResponse(new AsyncRequestTimeoutException());

        assertEquals(503, pd.getStatus());
    }

    @Test
    void errorResponseException_preservesCustomStatus_notUnhandled500() {
        // Lưới hứng chung cho lớp con trực tiếp KHÁC ResponseStatusException (đã có handler
        // riêng cụ thể hơn, vẫn thắng đúng — xem responseStatusException* ở trên).
        ProblemDetail pd = handler.handleFrameworkErrorResponse(
                new ErrorResponseException(HttpStatus.SERVICE_UNAVAILABLE));

        assertEquals(503, pd.getStatus());
    }
}
