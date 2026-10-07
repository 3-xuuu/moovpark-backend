package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * PaymentGatewayResolver — chọn PaymentGateway dựa trên Partner.country.
 *
 * WHY constructor injection List<PaymentGateway>?
 * -> Spring tự collect mọi bean implements PaymentGateway. Thêm gateway mới
 *    (MomoGateway, BillplzGateway) chỉ cần tạo class + @Component, KHÔNG sửa
 *    resolver. Open/Closed Principle.
 *
 * WHY map provider() → gateway thay vì if/else on country trong resolver?
 * -> Decouple: resolver chỉ biết "country → provider". Mapping "provider →
 *    implementation" do Spring DI tự lo. Sau này admin có thể override
 *    mapping qua DB config (vd dùng Stripe cho VN B2B) → chỉ sửa 1 chỗ.
 */
@Component
@Slf4j
public class PaymentGatewayResolver {

    private final Map<PaymentProvider, PaymentGateway> gateways;

    public PaymentGatewayResolver(List<PaymentGateway> implementations) {
        // Build registry tại startup. Lombok @RequiredArgsConstructor không
        // dùng được vì cần transform List → Map.
        this.gateways = implementations.stream()
                .collect(Collectors.toMap(PaymentGateway::provider, Function.identity()));
        log.info("Registered payment gateways: {}", gateways.keySet());
    }

    /**
     * Resolve gateway theo Partner — đây là entry point chính cho business code.
     *
     * <p><b>Quy tắc HIỆN TẠI (từ 2026-10-07):</b></p>
     * <ul>
     *   <li>Partner VN → VNPAY, thu VND như cũ.</li>
     *   <li>Partner quốc tế → PAYPAL, thu thẳng USD theo giá niêm yết, KHÔNG quy đổi.</li>
     *   <li>PayPal chưa cấu hình/bị tắt ({@link PaymentGateway#isAvailable()} false) →
     *       quốc tế rơi về VNPAY + quy đổi VND qua {@link SettlementConverter} như giai
     *       đoạn 2026-09-03 → 2026-10-07. Có van xả, không bao giờ chặn khách mua gói.</li>
     * </ul>
     *
     * <p><b>WHY vẫn không dùng Stripe?</b> Stripe không nhận merchant pháp nhân Việt Nam,
     * chỉ chạy được sandbox. Bean StripeGateway vẫn giữ để callback/đối soát đơn Stripe
     * cũ không vỡ, nhưng không còn đường nào tạo checkout mới qua nó.</p>
     */
    public PaymentGateway resolveFor(Partner partner) {
        return resolveForCountry(partner == null ? null : partner.getCountry());
    }

    /**
     * Cùng quy tắc với {@link #resolveFor(Partner)} nhưng nhận country trực tiếp — dùng
     * cho màn tổng quan gói (sub-partner hiển thị theo country của Center cha).
     *
     * <p>WHY chia theo {@link CurrencyResolver#isVietnam} (giống bảng giá)? Gói niêm
     * yết VND đúng cho partner VN, USD cho mọi nước khác kể cả country null. Chọn cổng
     * theo cùng một điều kiện thì cổng luôn nhận được đúng currency niêm yết.</p>
     */
    public PaymentGateway resolveForCountry(String country) {
        if (CurrencyResolver.isVietnam(country)) {
            return resolve(PaymentProvider.VNPAY);
        }
        PaymentGateway paypal = gateways.get(PaymentProvider.PAYPAL);
        if (paypal != null && paypal.isAvailable()) {
            return paypal;
        }
        return resolve(PaymentProvider.VNPAY);
    }

    /** Resolve trực tiếp theo provider — dùng cho callback endpoint (controller đã biết provider). */
    public PaymentGateway resolve(PaymentProvider provider) {
        PaymentGateway gateway = gateways.get(provider);
        if (gateway == null) {
            throw new BusinessException("Payment gateway not implemented: " + provider);
        }
        return gateway;
    }
}
