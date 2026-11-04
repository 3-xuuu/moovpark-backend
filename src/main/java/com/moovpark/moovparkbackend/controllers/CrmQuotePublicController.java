package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.PublicRejectQuote;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.PublicQuoteView;
import com.moovpark.moovparkbackend.services.crm.CrmQuoteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Link báo giá công khai cho khách: xem, đồng ý hoặc từ chối bằng token ký trong URL.
 *
 * <p>Không cần đăng nhập, nên token là toàn bộ hàng rào: HMAC che id và không đoán được (xem
 * {@link com.moovpark.moovparkbackend.services.crm.CrmQuoteTokenService}). Response chỉ có nội dung báo giá, không có id
 * deal, người tạo hay lịch sử duyệt nội bộ.</p>
 *
 * <p>WHY GET chỉ đọc, POST mới đổi trạng thái: trình quét link trong hộp thư có thể tự mở GET; nếu GET chấp nhận luôn
 * thì khách "đồng ý" mà không bấm gì. Cùng lý do với trang huỷ đăng ký.</p>
 */
@RestController
@RequestMapping("/api/crm/quotes/public")
@RequiredArgsConstructor
@Tag(name = "CRM quote public", description = "Khách xem, chấp nhận hoặc từ chối báo giá bằng link ký")
public class CrmQuotePublicController {

    private final CrmQuoteService quoteService;

    @Operation(summary = "[PUBLIC] Xem báo giá bằng token")
    @GetMapping("/{token}")
    public ResponseEntity<PublicQuoteView> view(@PathVariable String token) {
        return ResponseEntity.ok(quoteService.publicView(token));
    }

    @Operation(summary = "[PUBLIC] Khách chấp nhận báo giá (deal chuyển WON)")
    @PostMapping("/{token}/accept")
    public ResponseEntity<PublicQuoteView> accept(@PathVariable String token) {
        return ResponseEntity.ok(quoteService.accept(token));
    }

    @Operation(summary = "[PUBLIC] Khách từ chối báo giá")
    @PostMapping("/{token}/reject")
    public ResponseEntity<PublicQuoteView> reject(@PathVariable String token,
                                                  @Valid @RequestBody(required = false) PublicRejectQuote request) {
        return ResponseEntity.ok(quoteService.rejectByCustomer(token, request == null ? null : request.reason()));
    }
}
