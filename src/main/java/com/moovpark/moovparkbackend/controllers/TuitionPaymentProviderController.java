package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.TuitionPaymentProviderRequests.SavePayOsRequest;
import com.moovpark.moovparkbackend.dto.response.TuitionPaymentProviderResponses.ProviderStatus;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.payment.PaymentAuditLogger;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentApplyDispatcher;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentProviderService;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Center tự kết nối vendor thu học phí (PayOS trước — xem
 * {@code services.payment.TuitionPaymentGateway} javadoc, HOÀN TOÀN tách
 * biệt {@code /api/payments/*} = subscription billing của MoovPark).
 *
 * WHY save/delete gác 2 tầng (@PreAuthorize role + DelegationGuard)?
 * -> Đây là thao tác CHẠM CREDENTIAL (api-key/checksum-key), nhạy cảm hơn hẳn
 *    khai STK hiển thị. 2 tầng chặn 2 lớp rủi ro KHÁC nhau, không thừa:
 *    - @PreAuthorize giữ role vận hành (RECEPTION/ACCOUNTANT/SALES... của
 *      CHÍNH trung tâm đó) ra ngoài. DelegationGuard KHÔNG chặn được nhóm này
 *      vì partner của họ là root → guard no-op.
 *    - DelegationGuard chặn zone (role PARTNER) chưa được root uỷ quyền
 *      MANAGE_PAYMENT_PROVIDER — role gate không phân biệt được zone nào đã
 *      được bật quyền.
 *    Bỏ 1 trong 2 là mở đúng 1 lỗ: bỏ role → lễ tân đổi được cổng thu tiền;
 *    bỏ guard → mọi zone tự ý đổi cổng thu tiền.
 */
@RestController
@RequestMapping("/api/partner/tuition-payment-provider")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Partner - Tuition Payment Provider", description = "Per-tenant PayOS/SePay/Casso connection for tuition collection")
public class TuitionPaymentProviderController {

    private final TuitionPaymentProviderService providerService;
    private final TuitionPaymentGatewayResolver gatewayResolver;
    private final PartnerService partnerService;
    private final PaymentAuditLogger auditLogger;
    private final TuitionPaymentApplyDispatcher applyDispatcher;
    private final DelegationGuard delegationGuard;

    @Operation(summary = "Trạng thái kết nối hiện tại (không lộ apiKey/checksumKey)")
    @GetMapping
    public ResponseEntity<ProviderStatus> getStatus(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(providerService.getStatus(getPartnerId(user)));
    }

    @Operation(summary = "Kết nối/cập nhật tài khoản PayOS")
    @PostMapping("/payos")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    public ResponseEntity<Void> savePayOs(
            @Valid @RequestBody SavePayOsRequest request,
            @AuthenticationPrincipal User user) {
        Integer partnerId = getPartnerId(user);
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_PAYMENT_PROVIDER);
        providerService.savePayOs(partnerId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Ngắt kết nối vendor hiện tại")
    @DeleteMapping
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal User user) {
        Integer partnerId = getPartnerId(user);
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_PAYMENT_PROVIDER);
        providerService.delete(partnerId);
        return ResponseEntity.noContent().build();
    }

    /**
     * PayOS gọi server-to-server — KHÔNG kèm JWT (giống VNPAY IPN), phải
     * whitelist public ở {@code security.Endpoints.PUBLIC_POST_ENDPOINTS}.
     * Bảo mật = chữ ký PayOS verify trong {@code PayOsGateway.verifyWebhook}
     * (SDK tự tính, xem javadoc class đó) — {@code {partnerId}} trong path
     * CHỈ để biết dùng credential nào giải mã, KHÔNG phải rào chắn.
     *
     * WHY partnerId nằm trong URL, không suy ra từ payload?
     * -> Payload webhook PayOS không mang tenantId (đã xác minh field list
     *    WebhookData). Mỗi center tự đăng ký ĐÚNG URL này (kèm partnerId của
     *    họ) trong dashboard my.payos.vn riêng — tự nhiên tách tenant mà
     *    không cần đoán ngược từ nội dung.
     *
     * WHY LUÔN trả 200 kể cả khi lỗi?
     * -> Mirror PaymentController.ipnVnPay: trả lỗi (4xx/5xx) cho vendor có
     *    thể khiến họ retry vô hạn — kể cả lỗi KHÔNG tự sửa được bằng retry
     *    (vd center chưa cấu hình credential, chữ ký luôn sai vì lưu nhầm
     *    key) sẽ chỉ tạo vòng lặp gọi vô ích. Audit log là nơi phát hiện lỗi
     *    thật, không phải HTTP status trả cho PayOS.
     *
     * WHY dispatcher thay vì gọi thẳng 1 service cụ thể?
     * -> orderId chỉ là TuitionPaymentIntent.id — controller không biết đơn
     *    đó thuộc Registration hay GuestOrder (hay nguồn khác sau này).
     *    {@link TuitionPaymentApplyDispatcher} tự đọc sourceType rồi route
     *    đúng chỗ, xem javadoc class đó.
     */
    @Operation(summary = "PayOS webhook (server-to-server) — verify chữ ký rồi tự động xác nhận nghiệp vụ nguồn")
    @PostMapping("/webhook/payos/{partnerId}")
    public ResponseEntity<Map<String, Object>> payosWebhook(
            @PathVariable Integer partnerId,
            @RequestBody Object rawPayload,
            HttpServletRequest httpRequest) {
        PaymentVerification result;
        try {
            var resolved = gatewayResolver.resolveFor(partnerId);
            result = resolved.gateway().verifyWebhook(rawPayload, resolved.credentials());
        } catch (Exception ex) {
            log.error("PayOS webhook lỗi khi resolve/verify: partnerId={}", partnerId, ex);
            auditLogger.logIpnInbound("PAYOS", null, extractClientIp(httpRequest), true,
                    Map.of("partnerId", String.valueOf(partnerId), "rawPayload", String.valueOf(rawPayload)),
                    "ERROR", ex.getMessage());
            return ResponseEntity.ok(Map.of("received", true));
        }

        log.info("PayOS webhook: partnerId={}, outcome={}, orderId={}, amount={}",
                partnerId, result.outcome(), result.orderId(), result.paidAmount());

        boolean applied = result.isSuccess() && applyToSource(result);

        auditLogger.logIpnInbound("PAYOS", result.orderId(), extractClientIp(httpRequest), true,
                Map.of("partnerId", String.valueOf(partnerId),
                        "amount", String.valueOf(result.paidAmount()),
                        "transactionId", String.valueOf(result.transactionId()),
                        "applied", String.valueOf(applied)),
                result.outcome().name(), result.message());

        return ResponseEntity.ok(Map.of("received", true));
    }

    /**
     * orderId PayOS = TuitionPaymentIntent.id (String hoá) — xem
     * RegistrationServiceImpl/GuestOrderServiceImpl.createPaymentIntent. Lỗi
     * parse/áp dụng KHÔNG được throw ra ngoài — webhook luôn trả 200 cho
     * PayOS (idempotent, tránh retry storm), audit log giữ lại để tự đối
     * soát sau.
     */
    private boolean applyToSource(PaymentVerification result) {
        try {
            Long intentId = Long.parseLong(result.orderId());
            long paidAmount = result.paidAmount() != null ? result.paidAmount() : 0L;
            return applyDispatcher.apply(intentId, paidAmount, result.transactionId(), "PAYOS");
        } catch (Exception ex) {
            log.error("PayOS webhook: áp dụng thanh toán thất bại, orderId={}", result.orderId(), ex);
            return false;
        }
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }

    private String extractClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        return ip;
    }
}
