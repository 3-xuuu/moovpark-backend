package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.services.payment.dto.CheckoutPreparation;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * SettlementConverter — quy đổi đơn NIÊM YẾT bằng ngoại tệ sang số tiền THỰC THU
 * bằng VND, vì {@link com.moovpark.moovparkbackend.services.payment.impl.VnPayGateway}
 * chỉ chấp nhận {@code vnp_CurrCode = "VND"}.
 *
 * <h3>WHY tồn tại component này?</h3>
 * Từ 2026-09-03 mọi checkout subscription đều đi qua VNPAY (xem
 * {@link PaymentGatewayResolver#resolveFor}). Giá quốc tế niêm yết USD hoặc, từ
 * 2026-09-05, EUR cho Eurozone (xem CurrencyResolver.resolveSubscriptionCurrency)
 * nhưng cổng chỉ thu được VND → phải có một điểm quy đổi DUY NHẤT, có kiểm soát,
 * với tỷ giá RIÊNG cho từng currency (EUR ≠ USD, không được suy 1 tỷ giá ra tỷ giá kia).
 *
 * <h3>WHY tỷ giá CỐ ĐỊNH trong config, KHÔNG gọi API tỷ giá?</h3>
 * Cùng lý do đã ghi trong javadoc {@code PlanPricing}: tỷ giá biến động từng giờ.
 * Nếu gọi API, hai user bấm mua cách nhau 1 phút có thể ra hai số tiền khác nhau,
 * và số tiền trên invoice không tái lập được khi đối soát. Tỷ giá cố định do admin
 * đặt qua env → deterministic, kiểm toán được, và đổi tỷ giá là một hành động có
 * chủ đích (deploy) chứ không phải chuyện xảy ra sau lưng.
 *
 * <h3>WHY quy đổi ở tầng PaymentService, KHÔNG ở SubscriptionService?</h3>
 * SubscriptionService là tầng NGHIỆP VỤ: giá, promo, quota — toàn bộ phải tính bằng
 * đúng currency niêm yết (mã giảm giá FIXED cho khách quốc tế là USD, không phải VND).
 * Quy đổi sang tiền thực thu là mối quan tâm của HẠ TẦNG thanh toán, phụ thuộc vào
 * việc cổng nào nhận tiền tệ nào. Đặt ở đây thì ngày Stripe lên live, bỏ 1 lệnh gọi
 * là xong, tầng nghiệp vụ không phải sửa dòng nào.
 *
 * <h3>GOTCHA — vì sao PHẢI ghi đè cả {@code invoice.totalAmount}?</h3>
 * {@code PaymentServiceImpl.verifyAmount()} so sánh {@code invoice.totalAmount} với
 * số tiền VNPAY báo đã trả (đơn vị VND). Nếu invoice vẫn giữ 9900 (USD cents) trong
 * khi VNPAY báo 2574000 (VND) thì MỌI đơn quốc tế sẽ rớt vào nhánh "Amount mismatch"
 * → đánh FAILED oan dù khách đã trả tiền. Số tiền niêm yết được giữ lại ở
 * {@code displayCurrency}/{@code displayAmount} để hiển thị và xuất hoá đơn.
 */
@Component
@Slf4j
public class SettlementConverter {

    /** Tiền tệ mà cổng thanh toán hiện tại (VNPAY) thực sự thu được. */
    public static final String SETTLEMENT_CURRENCY = "VND";

    /**
     * Tỷ giá 1 USD = ? VND, dùng cho MỌI đơn quốc tế.
     *
     * <p>Đặt qua env {@code APP_PRICING_USD_TO_VND_RATE}. Default 26000 là mức an
     * toàn (cao hơn tỷ giá liên ngân hàng một chút) để không bị lỗ khi tỷ giá trượt
     * giữa hai lần deploy. Admin nên rà lại mỗi quý.</p>
     */
    @Value("${app.pricing.usd-to-vnd-rate:26000}")
    private BigDecimal usdToVndRate;

    /**
     * Tỷ giá 1 EUR = ? VND, dùng cho đơn khách Eurozone (xem
     * CurrencyResolver.resolveSubscriptionCurrency). Tách riêng khỏi usdToVndRate
     * vì EUR/VND ≠ USD/VND — không được suy ra 1 tỷ giá từ tỷ giá kia.
     *
     * <p>Default 30000 là mức tròn admin chọn, lấy từ tỷ giá THẬT Vietcombank ngày 2026-09-05 (mua
     * 29.495 / bán 31.050₫/EUR, trung bình ~30.273₫) — KHÔNG phải suy từ
     * usdToVndRate. 2 hằng số usd/eur-to-vnd-rate PHẢI cùng nguồn thị trường
     * tại 1 thời điểm để tỷ lệ giữa chúng phản ánh đúng EUR/USD thật (30000/26000
     * ≈ 1,154 USD/EUR — khớp mặt bằng EUR luôn mạnh hơn USD). Đổi 1 trong 2 số
     * mà không rà lại số kia sẽ làm khách Eurozone và khách USD trả 2 mức giá
     * trị VND thực khác nhau cho CÙNG 1 gói niêm yết cùng USD-cents gốc — xem
     * migration V20260905_06 (backfill giá EUR list dùng đúng tỷ lệ 2 số này).</p>
     */
    @Value("${app.pricing.eur-to-vnd-rate:30000}")
    private BigDecimal eurToVndRate;

    /**
     * Quy đổi CheckoutPreparation sang tiền thực thu nếu cần.
     *
     * @return chính prep truyền vào khi đơn đã là VND (không tạo rác); bản mới đã
     *         quy đổi khi đơn là ngoại tệ. Invoice bên trong bị MUTATE tại chỗ —
     *         cố ý, vì caller sẽ save đúng instance đó ngay sau đây.
     */
    public CheckoutPreparation toSettlement(CheckoutPreparation prep) {
        String quoted = prep.currency();
        if (quoted == null || SETTLEMENT_CURRENCY.equalsIgnoreCase(quoted)) {
            return prep;
        }

        long settlementAmount = toVnd(prep.amount(), quoted);
        BigDecimal appliedRate = rateFor(quoted);
        InvoiceSubscription invoice = prep.invoice();

        // Giữ lại số tiền NIÊM YẾT trước khi ghi đè — cần cho email, hoá đơn, đối soát.
        invoice.setDisplayCurrency(quoted);
        invoice.setDisplayAmount(invoice.getTotalAmount());
        invoice.setFxRate(appliedRate);

        invoice.setCurrency(SETTLEMENT_CURRENCY);
        invoice.setTotalAmount(BigDecimal.valueOf(settlementAmount));

        log.info("Settlement conversion: orderId={}, quoted={} {} -> charged={} VND (rate={})",
                invoice.getOrderId(), prep.amount(), quoted, settlementAmount, appliedRate);

        return new CheckoutPreparation(invoice, settlementAmount, SETTLEMENT_CURRENCY,
                prep.description(), prep.metadata());
    }

    /**
     * Quy đổi số tiền ở ĐƠN VỊ NHỎ NHẤT của ngoại tệ → VND nguyên.
     *
     * <p>Ví dụ: 9900 (=$99.00) × 26000 ÷ 100 = 2.574.000 ₫.</p>
     *
     * <p>WHY {@code RoundingMode.HALF_UP} về VND nguyên (không làm tròn lên nghìn)?
     * VNPAY nhận số nguyên VND; làm tròn thêm về nghìn sẽ khiến số tiền lệch khỏi
     * giá niêm yết một cách khó giải thích với khách. HALF_UP là quy tắc làm tròn
     * quen thuộc nhất và sai số tối đa 0,5 ₫.</p>
     */
    public long toVnd(long quotedAmountMinor, String quotedCurrency) {
        BigDecimal rate = rateFor(quotedCurrency);
        int minorUnits = CurrencyResolver.minorUnitsPerMajor(quotedCurrency);
        return BigDecimal.valueOf(quotedAmountMinor)
                .divide(BigDecimal.valueOf(minorUnits), 6, RoundingMode.HALF_UP)
                .multiply(rate)
                .setScale(0, RoundingMode.HALF_UP)
                .longValue();
    }

    /**
     * Tỷ giá áp dụng cho 1 currency niêm yết — EUR dùng eurToVndRate, mọi
     * currency khác (USD, và "SGD" cho invoice cũ) dùng usdToVndRate.
     */
    private BigDecimal rateFor(String quotedCurrency) {
        BigDecimal rate = "EUR".equalsIgnoreCase(quotedCurrency) ? eurToVndRate : usdToVndRate;
        if (rate == null || rate.signum() <= 0) {
            throw new BusinessException(
                    "Chưa cấu hình tỷ giá quy đổi cho " + quotedCurrency + " — không thể thu tiền đơn quốc tế.");
        }
        return rate;
    }

    /**
     * Tỷ giá đang áp dụng cho 1 currency — FE cần để hiện "≈ ₫X" trước khi user
     * bấm thanh toán. {@code currency} null hoặc không nhận diện được → coi như USD.
     */
    public BigDecimal currentRate(String currency) {
        return rateFor(currency == null ? "USD" : currency);
    }
}
