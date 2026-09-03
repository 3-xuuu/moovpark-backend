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
     * <p><b>Quy tắc HIỆN TẠI (từ 2026-09-03): MỌI partner → VNPAY, không phân biệt
     * country.</b></p>
     *
     * <p><b>WHY dồn hết về VNPAY, không dùng Stripe nữa?</b><br>
     * Stripe mới chỉ chạy sandbox và chưa thể lên live: Stripe không nhận merchant
     * là pháp nhân Việt Nam, mà pháp nhân nước ngoài thì chưa có. Để nguyên nhánh
     * {@code else → STRIPE} nghĩa là mọi partner ngoài VN bấm "Nâng cấp" sẽ đi vào
     * một cổng không thu được tiền thật.</p>
     *
     * <p><b>HỆ QUẢ phải hiểu rõ:</b> VNPAY chỉ nhận VND (xem VnPayGateway). Đơn của
     * khách quốc tế được niêm yết USD nhưng THU BẰNG VND theo tỷ giá cố định — việc
     * quy đổi do {@link SettlementConverter} làm, ngay trước khi gọi gateway. Khách
     * quốc tế trả bằng thẻ Visa/Master nước ngoài vẫn được, ngân hàng của họ tự quy
     * đổi ngoại tệ.</p>
     *
     * <p><b>WHY KHÔNG xoá luôn StripeGateway?</b> Ba lý do:
     * (1) invoice Stripe cũ trong DB vẫn cần {@code verifyCallback}/{@code queryTransaction}
     *     để đối soát — xoá bean là {@link #resolve} ném lỗi khi callback đơn cũ về;
     * (2) tương lai mở lại Stripe chỉ cần sửa đúng method này;
     * (3) route callback {@code /stripe} vẫn phải sống.
     * Bean vẫn được Spring đăng ký, chỉ là KHÔNG còn đường nào tạo checkout mới qua nó.</p>
     */
    public PaymentGateway resolveFor(Partner partner) {
        // isVietnam() tạm thời không còn quyết định gateway, nhưng GIỮ LẠI: khi Stripe
        // lên live thì đây là chỗ duy nhất phải sửa để tách nhánh trở lại.
        return resolve(PaymentProvider.VNPAY);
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
