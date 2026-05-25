package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Partner;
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
     * Quy tắc hiện tại:
     *   country = "VN" → VNPAY
     *   khác        → STRIPE
     *
     * WHY default Stripe thay vì throw error?
     * -> Stripe support nhiều card quốc tế (US, EU, SG, MY...) → safe default.
     *    Nếu partner để country null (data cũ), không nên block thanh toán,
     *    cho fallback Stripe để giữ revenue.
     */
    public PaymentGateway resolveFor(Partner partner) {
        PaymentProvider provider = isVietnam(partner) ? PaymentProvider.VNPAY : PaymentProvider.STRIPE;
        return resolve(provider);
    }

    /** Resolve trực tiếp theo provider — dùng cho callback endpoint (controller đã biết provider). */
    public PaymentGateway resolve(PaymentProvider provider) {
        PaymentGateway gateway = gateways.get(provider);
        if (gateway == null) {
            throw new BusinessException("Payment gateway chưa được implement: " + provider);
        }
        return gateway;
    }

    private boolean isVietnam(Partner partner) {
        return partner != null && "VN".equalsIgnoreCase(partner.getCountry());
    }
}
