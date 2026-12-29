package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.TuitionPaymentProviderRequests.SavePayOsRequest;
import com.moovpark.moovparkbackend.dto.request.TuitionPaymentProviderRequests.SaveStripeRequest;
import com.moovpark.moovparkbackend.dto.request.TuitionPaymentProviderRequests.SaveVnPayRequest;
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
import com.moovpark.moovparkbackend.services.payment.dto.StripeWebhookPayload;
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

    /**
     * ROLE-AUDIT Đợt F4 (23/09/2026): trước đây KHÔNG có {@code @PreAuthorize}
     * nào (khác 4 endpoint còn lại trong controller này) — dựa hoàn toàn vào
     * URL-level {@code AUTHENTICATED_FALLBACK_ROUTES} (mở cho cả 14 role, kể
     * cả PARENT/TEACHER). Không lộ credential thật, nhưng "trung tâm có đang
     * dùng vendor thu tiền nào" vẫn là thông tin vận hành, không phải việc của
     * phụ huynh/giáo viên — hẹp còn STAFF_ROLES, khớp mức độ với phần còn lại
     * của controller (owner+delegation cho ghi, staff cho đọc).
     */
    @Operation(summary = "Trạng thái kết nối hiện tại (không lộ apiKey/checksumKey)")
    @GetMapping
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC','ACCOUNTANT','HR')")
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

    /**
     * WHY endpoint riêng cho VNPAY thay vì 1 endpoint chung nhận "provider + map credential"?
     * -> Mỗi vendor có tập field bắt buộc khác nhau (PayOS 3, VNPAY 2). Endpoint chung
     *    thì validate phải làm bằng tay trong service (đọc map, tự check khoá) và mất
     *    hoàn toàn Bean Validation + tài liệu OpenAPI. Hai endpoint với hai record là
     *    cách duy nhất giữ được lỗi 400 rõ ràng cho từng field thiếu.
     */
    @Operation(summary = "Kết nối/cập nhật tài khoản VNPAY của trung tâm (GHI ĐÈ cấu hình vendor cũ)")
    @PostMapping("/vnpay")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    public ResponseEntity<Void> saveVnPay(
            @Valid @RequestBody SaveVnPayRequest request,
            @AuthenticationPrincipal User user) {
        Integer partnerId = getPartnerId(user);
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_PAYMENT_PROVIDER);
        providerService.saveVnPay(partnerId, request);
        return ResponseEntity.ok().build();
    }

    /**
     * WHY endpoint riêng cho Stripe (thứ ba) thay vì gộp?
     * -> Cùng lý do đã ghi ở {@link #saveVnPay}: mỗi vendor một tập field bắt buộc
     *    khác nhau (PayOS 3, VNPAY 2, Stripe 3 với tên hoàn toàn khác). Gộp thành một
     *    endpoint nhận map sẽ mất Bean Validation và lỗi 400 theo từng field.
     */
    @Operation(summary = "Kết nối/cập nhật tài khoản Stripe của trung tâm (cho center ngoài VN)")
    @PostMapping("/stripe")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    public ResponseEntity<Void> saveStripe(
            @Valid @RequestBody SaveStripeRequest request,
            @AuthenticationPrincipal User user) {
        Integer partnerId = getPartnerId(user);
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_PAYMENT_PROVIDER);
        providerService.saveStripe(partnerId, request);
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
            var resolved = gatewayResolver.resolveForWebhook(partnerId);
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

        boolean applied = result.isSuccess() && applyToSource(result, "PAYOS");
        markFailedIfRejected(result);

        auditLogger.logIpnInbound("PAYOS", result.orderId(), extractClientIp(httpRequest), true,
                Map.of("partnerId", String.valueOf(partnerId),
                        "amount", String.valueOf(result.paidAmount()),
                        "transactionId", String.valueOf(result.transactionId()),
                        "applied", String.valueOf(applied)),
                result.outcome().name(), result.message());

        return ResponseEntity.ok(Map.of("received", true));
    }

    /**
     * VNPAY IPN cho luồng thu HỌC PHÍ của center.
     *
     * <p><b>Ba khác biệt so với {@link #payosWebhook} — đọc kỹ trước khi sửa:</b></p>
     * <ol>
     *   <li><b>GET + query params, không phải POST JSON.</b> Spec VNPAY 2.1.0 quy định
     *       IPN là GET; tham số nằm trên query string và đều tham gia chuỗi ký.</li>
     *   <li><b>Response phải đúng khuôn {@code {RspCode, Message}}.</b> Trả sai khuôn
     *       thì VNPAY coi như chưa nhận được và retry nhiều lần. Đặc biệt: đơn đã xử
     *       lý trước đó phải trả "02" chứ không phải lỗi, nếu không sẽ retry mãi.</li>
     *   <li><b>RspCode KHÔNG phản ánh giao dịch thành công hay không</b> — nó chỉ trả
     *       lời "merchant đã nhận và xử lý IPN đúng chưa". Giao dịch bị khách huỷ vẫn
     *       là "00". Mirror {@code PaymentController.ipnVnPay}.</li>
     * </ol>
     *
     * <p><b>WHY endpoint này KHÔNG qua {@code VnPayIpnInterceptor} (whitelist IP như
     * IPN subscription)?</b> Whitelist IP ở luồng subscription là yêu cầu go-live cho
     * merchant CỦA MOOVPARK. Ở đây mỗi center là một merchant riêng và dải IP VNPAY
     * dùng để gọi họ là như nhau — nhưng rào chắn thật sự vẫn là chữ ký HMAC-SHA512
     * ký bằng hashSecret của chính center đó. {@code {partnerId}} trên path CHỈ để
     * biết lấy credential nào ra giải mã, KHÔNG phải cơ chế bảo mật.</p>
     */
    @Operation(summary = "VNPAY IPN thu học phí (server-to-server) — verify chữ ký bằng hashSecret của center")
    @GetMapping("/webhook/vnpay/{partnerId}")
    public ResponseEntity<Map<String, String>> vnpayWebhook(
            @PathVariable Integer partnerId,
            @RequestParam Map<String, String> params,
            HttpServletRequest httpRequest) {
        String clientIp = extractClientIp(httpRequest);
        PaymentVerification result;
        try {
            var resolved = gatewayResolver.resolveForWebhook(partnerId);
            result = resolved.gateway().verifyWebhook(params, resolved.credentials());
        } catch (Exception ex) {
            log.error("VNPAY tuition IPN lỗi khi resolve/verify: partnerId={}", partnerId, ex);
            auditLogger.logIpnInbound("VNPAY_TUITION", params.get("vnp_TxnRef"), clientIp, true,
                    params, "99", ex.getMessage());
            return ResponseEntity.ok(Map.of("RspCode", "99", "Message", "Unknown error"));
        }

        boolean applied = result.isSuccess() && applyToSource(result, "VNPAY");
        markFailedIfRejected(result);

        // WHY "00" cho cả CANCELLED/FAILED? Xem javadoc: RspCode nói về việc NHẬN IPN,
        // không phải kết cục giao dịch. Chỉ chữ ký sai mới là "97".
        String rspCode = switch (result.outcome()) {
            case SUCCESS -> applied ? "00" : unappliedVnPayCode(result);
            case CANCELLED, FAILED -> "00";
            case INVALID -> "97";
        };
        String message = result.message() != null ? result.message() : "Confirm Success";
        if (result.outcome() == PaymentVerification.Outcome.SUCCESS && !applied) {
            // Do not claim success for a payment that was not applied.
            message = switch (rspCode) {
                case "01" -> "Order not found";
                case "04" -> "Invalid amount";
                default -> "Order already confirmed";
            };
        }

        auditLogger.logIpnInbound("VNPAY_TUITION", result.orderId(), clientIp, true,
                params, rspCode, message);

        log.info("VNPAY tuition IPN: partnerId={}, outcome={}, orderCode={}, applied={}, rspCode={}",
                partnerId, result.outcome(), result.orderId(), applied, rspCode);

        return ResponseEntity.ok(Map.of("RspCode", rspCode, "Message", message));
    }

    /**
     * Stripe webhook thu học phí cho center quốc tế.
     *
     * <p><b>WHY {@code @RequestBody String} chứ không phải {@code Object} như PayOS?</b>
     * Stripe ký HMAC trên ĐÚNG chuỗi byte body. Để Spring deserialize thành Map rồi
     * gateway serialize lại là đổi thứ tự khoá và khoảng trắng — chữ ký sẽ luôn sai,
     * mọi webhook bị từ chối, dù credential hoàn toàn đúng. Body thô cộng header
     * {@code Stripe-Signature} được gói vào {@link StripeWebhookPayload}.</p>
     *
     * <p><b>WHY {@code Stripe-Signature} là {@code required = false}?</b> Để một request
     * thiếu header đi vào cùng đường xử lý và trả về INVALID có ghi audit, thay vì bị
     * Spring chặn bằng 400 trước khi vào controller — 400 đó không để lại dấu vết nào
     * để điều tra khi center cấu hình sai.</p>
     *
     * <p>Ba tính chất còn lại GIỐNG HỆT {@link #payosWebhook}, đọc javadoc ở đó:
     * {@code partnerId} trên path chỉ để chọn credential (KHÔNG phải rào bảo mật, rào
     * thật là chữ ký), luôn trả 200 kể cả khi lỗi (tránh retry storm), và định tuyến
     * nghiệp vụ qua {@code TuitionPaymentApplyDispatcher} vì controller không biết đơn
     * thuộc nguồn nào.</p>
     */
    @Operation(summary = "Stripe webhook (server-to-server) — verify chữ ký rồi tự động xác nhận nghiệp vụ nguồn")
    @PostMapping("/webhook/stripe/{partnerId}")
    public ResponseEntity<Map<String, Object>> stripeWebhook(
            @PathVariable Integer partnerId,
            @RequestBody String rawBody,
            @RequestHeader(value = "Stripe-Signature", required = false) String signature,
            HttpServletRequest httpRequest) {
        String clientIp = extractClientIp(httpRequest);
        PaymentVerification result;
        try {
            var resolved = gatewayResolver.resolveForWebhook(partnerId);
            result = resolved.gateway().verifyWebhook(
                    new StripeWebhookPayload(rawBody, signature), resolved.credentials());
        } catch (Exception ex) {
            log.error("Stripe tuition webhook lỗi khi resolve/verify: partnerId={}", partnerId, ex);
            auditLogger.logIpnInbound("STRIPE_TUITION", null, clientIp, true,
                    Map.of("partnerId", String.valueOf(partnerId)),
                    "ERROR", ex.getMessage());
            return ResponseEntity.ok(Map.of("received", true));
        }

        log.info("Stripe tuition webhook: partnerId={}, outcome={}, orderId={}, amount={}",
                partnerId, result.outcome(), result.orderId(), result.paidAmount());

        boolean applied = result.isSuccess() && applyToSource(result, "STRIPE");
        markFailedIfRejected(result);

        auditLogger.logIpnInbound("STRIPE_TUITION", result.orderId(), clientIp, true,
                Map.of("partnerId", String.valueOf(partnerId),
                        "amount", String.valueOf(result.paidAmount()),
                        "transactionId", String.valueOf(result.transactionId()),
                        "applied", String.valueOf(applied)),
                result.outcome().name(), result.message());

        return ResponseEntity.ok(Map.of("received", true));
    }

    /**
     * orderId = TuitionPaymentIntent.id (String hoá) — xem
     * RegistrationServiceImpl/GuestOrderServiceImpl.createPaymentIntent. Lỗi
     * parse/áp dụng KHÔNG được throw ra ngoài — webhook luôn trả 200 cho
     * vendor (idempotent, tránh retry storm), audit log giữ lại để tự đối
     * soát sau.
     *
     * @param providerTag nhãn vendor ghi vào lịch sử áp dụng ("PAYOS" | "VNPAY" | "STRIPE").
     *                    Trước đây hardcode "PAYOS" — giữ nguyên sau khi thêm VNPAY
     *                    sẽ ghi sai nguồn tiền trong audit trail của center.
     */
    private void markFailedIfRejected(PaymentVerification result) {
        // TC-C-09 / TC-E-05: a cancelled checkout is as dead as a rejected one (VNPAY refuses a reused TxnRef).
        // Both close the intent as FAILED, not CANCELLED, so a later SUCCESS for the same order is still applied.
        if (result.outcome() != PaymentVerification.Outcome.FAILED
                && result.outcome() != PaymentVerification.Outcome.CANCELLED) return;
        try {
            applyDispatcher.markFailed(Long.parseLong(result.orderId()));
        } catch (NumberFormatException ex) {
            log.warn("Tuition webhook {} với orderId không phải intent id: {}", result.outcome(), result.orderId());
        }
    }

    /** SUCCESS IPN that was not applied: 01 order not found, 04 invalid amount, 02 already confirmed. */
    private String unappliedVnPayCode(PaymentVerification result) {
        try {
            long intentId = Long.parseLong(result.orderId());
            long paid = result.paidAmount() != null ? result.paidAmount() : 0L;
            return switch (applyDispatcher.classifyUnapplied(intentId, paid)) {
                case ORDER_NOT_FOUND -> "01";
                case AMOUNT_MISMATCH -> "04";
                case ALREADY_PROCESSED -> "02";
            };
        } catch (RuntimeException ex) { // non-numeric orderId (NumberFormatException) or lookup failure
            return "01";
        }
    }

    private boolean applyToSource(PaymentVerification result, String providerTag) {
        try {
            Long intentId = Long.parseLong(result.orderId());
            long paidAmount = result.paidAmount() != null ? result.paidAmount() : 0L;
            return applyDispatcher.apply(intentId, paidAmount, result.transactionId(), providerTag);
        } catch (Exception ex) {
            log.error("{} webhook: áp dụng thanh toán thất bại, orderId={}", providerTag, result.orderId(), ex);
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
