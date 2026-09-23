package com.moovpark.moovparkbackend.exceptions;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
