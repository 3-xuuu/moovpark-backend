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
 * <h3>Phạm vi từ 2026-10-07</h3>
 * Partner quốc tế giờ trả qua PayPal bằng USD — KHÔNG đi qua converter này nữa
 * ({@code PaymentServiceImpl.prepareForGateway} bỏ qua khi cổng nhận được currency
 * niêm yết). Converter chỉ còn chạy khi PayPal tắt/thiếu cấu hình và đơn USD rơi về
 * VNPAY.
 *
 * <h3>WHY tồn tại component này?</h3>
 * Giai đoạn 2026-09-03 → 2026-10-07 mọi checkout subscription đều đi qua VNPAY (xem
 * {@link PaymentGatewayResolver#resolveFor}). Giá quốc tế niêm yết USD hoặc, từ
 * 2026-09-05, EUR cho Eurozone (xem CurrencyResolver.resolveSubscriptionCurrency)
 * nhưng cổng chỉ thu được VND → phải có một điểm quy đổi DUY NHẤT, có kiểm soát,
 * với tỷ giá RIÊNG cho từng currency (EUR ≠ USD, không được suy 1 tỷ giá ra tỷ giá kia).
 *
 * <h3>Tỷ giá thị trường nhưng vẫn đối soát được</h3>
 * USD/VND được lấy qua {@link UsdVndMarketRateProvider}, cache theo giờ và có mức
 * fallback cấu hình sẵn. Tỷ giá dùng tại thời điểm tạo checkout được snapshot vào
 * {@code invoice.fxRate}; vì vậy biến động sau đó không làm thay đổi hóa đơn cũ.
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
     * <p>{@code APP_PRICING_USD_TO_VND_RATE} (mặc định 26000) chỉ còn là fallback
     * khi live-rate chưa có API key hoặc vendor tạm thời không khả dụng.</p>
     */
    private final UsdVndMarketRateProvider usdVndMarketRateProvider;

    public SettlementConverter(UsdVndMarketRateProvider usdVndMarketRateProvider) {
        this.usdVndMarketRateProvider = usdVndMarketRateProvider;
    }

    /**
     * Ngưỡng lệch tối đa giữa tỷ giá KHÁCH ĐÃ THẤY và tỷ giá hiện tại mà hệ thống
     * vẫn chấp nhận thu theo giá đã báo.
     *
     * <p>Chặn hai phía cùng lúc. Phía khách: lệch trong ngưỡng thì thu ĐÚNG số đã
     * hiện trên màn xác nhận, không âm thầm đổi số. Phía ta: client là thứ không
     * tin được — không có trần này thì ai đó sửa request gửi {@code quotedFxRate=1}
     * là mua gói $99 với giá 1₫.</p>
     *
     * <p>2% đủ rộng cho biến động USD/VND trong một phiên mua hàng (thực tế dưới
     * 0,5%/ngày) và đủ hẹp để mọi mức chênh đáng ngờ đều bị chặn.</p>
     */
    @Value("${app.pricing.fx-quote-tolerance-percent:2}")
    private BigDecimal fxQuoteTolerancePercent;

    /**
     * Quy đổi CheckoutPreparation sang tiền thực thu nếu cần, dùng tỷ giá HIỆN TẠI.
     *
     * <p>Chỉ dùng cho luồng không có giá niêm yết nào đã hiện cho khách trước đó.
     * Mọi checkout bắt nguồn từ một màn hình có hiện "≈ ₫X" PHẢI đi qua
     * {@link #toSettlement(CheckoutPreparation, BigDecimal)} — xem javadoc ở đó.</p>
     */
    public CheckoutPreparation toSettlement(CheckoutPreparation prep) {
        return toSettlement(prep, null);
    }

    /**
     * Quy đổi CheckoutPreparation sang tiền thực thu nếu cần.
     *
     * <h3>WHY cần {@code quotedFxRate} thay vì cứ lấy tỷ giá hiện tại?</h3>
     * Tỷ giá USD/VND là tỷ giá THỊ TRƯỜNG có cache theo giờ
     * ({@link UsdVndMarketRateProvider}), nên nó ĐỔI được giữa hai lời gọi:
     * <ol>
     *   <li>FE dựng màn xác nhận, gọi {@link #currentRate(String)} qua
     *       {@code SubscriptionResponses.settlementRate} và hiện cho khách
     *       "Bạn sẽ được tính phí ₫2.574.000 (≈ $99, tỷ giá 26.000)".</li>
     *   <li>Khách bấm Thanh toán — có thể vài phút sau, có thể qua ranh giới cache.
     *       Nếu ở đây lại hỏi tỷ giá lần nữa thì số tiền thật sự trừ KHÁC số vừa
     *       hiện, mà khách không hề được báo.</li>
     * </ol>
     * Snapshot {@code invoice.fxRate} KHÔNG giải quyết chuyện này: nó chỉ giữ lại
     * tỷ giá đã dùng để đối soát hoá đơn ĐÃ phát hành, tức là ghi lại sau khi số
     * tiền đã bị đổi. Muốn khách trả đúng số đã thấy thì FE phải gửi kèm chính tỷ
     * giá nó đã hiển thị, và đó là tham số này.
     *
     * @param quotedFxRate tỷ giá FE đã hiển thị cho khách. Null = client cũ chưa
     *                     gửi, hoặc luồng không hiện giá trước — rơi về tỷ giá hiện
     *                     tại (hành vi cũ). Lệch quá {@link #fxQuoteTolerancePercent}
     *                     thì TỪ CHỐI, không tự ý thu theo số nào cả.
     * @return chính prep truyền vào khi đơn đã là VND (không tạo rác); bản mới đã
     *         quy đổi khi đơn là ngoại tệ. Invoice bên trong bị MUTATE tại chỗ —
     *         cố ý, vì caller sẽ save đúng instance đó ngay sau đây.
     * @throws BusinessException khi tỷ giá khách thấy đã lệch quá ngưỡng
     */
    public CheckoutPreparation toSettlement(CheckoutPreparation prep, BigDecimal quotedFxRate) {
        String quoted = prep.currency();
        if (quoted == null || SETTLEMENT_CURRENCY.equalsIgnoreCase(quoted)) {
            return prep;
        }

        BigDecimal appliedRate = resolveApplicableRate(quoted, quotedFxRate);
        long settlementAmount = toVnd(prep.amount(), quoted, appliedRate);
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
        return toVnd(quotedAmountMinor, quotedCurrency, rateFor(quotedCurrency));
    }

    /**
     * Bản nhận tỷ giá TƯỜNG MINH.
     *
     * <p><b>WHY tách ra?</b> {@code toSettlement} phải dùng CÙNG MỘT con số cho cả
     * số tiền thu lẫn {@code invoice.fxRate}. Nếu để mỗi bên tự gọi
     * {@code rateFor()} thì hai lời gọi có thể rơi vào hai bên ranh giới cache và
     * hoá đơn sẽ ghi một tỷ giá không khớp với số tiền ngay trên chính nó — sai
     * lệch nhỏ nhưng làm hỏng đối soát và không cách nào giải thích với khách.</p>
     */
    public long toVnd(long quotedAmountMinor, String quotedCurrency, BigDecimal rate) {
        int minorUnits = CurrencyResolver.minorUnitsPerMajor(quotedCurrency);
        return BigDecimal.valueOf(quotedAmountMinor)
                .divide(BigDecimal.valueOf(minorUnits), 6, RoundingMode.HALF_UP)
                .multiply(rate)
                .setScale(0, RoundingMode.HALF_UP)
                .longValue();
    }

    /**
     * Tỷ giá áp dụng cho 1 currency niêm yết.
     *
     * <p>Chỉ còn MỘT nhánh: mọi currency niêm yết đều là USD (và nhãn "SGD" trên
     * hoá đơn cũ, cùng một đồng tiền). Tầng giá EUR đã bị bỏ — xem
     * {@code CurrencyResolver.resolveSubscriptionCurrency}, hàm đó không còn trả
     * EUR nên không đơn mới nào tới được đây với currency đó.</p>
     */
    private BigDecimal rateFor(String quotedCurrency) {
        BigDecimal rate = usdVndMarketRateProvider.currentRate();
        if (rate == null || rate.signum() <= 0) {
            throw new BusinessException(
                    "No exchange rate configured for " + quotedCurrency + " — cannot collect payment for international orders.");
        }
        return rate;
    }

    /**
     * Tỷ giá đang áp dụng cho 1 currency — FE cần để hiện "≈ ₫X" trước khi user
     * bấm thanh toán. {@code currency} null hoặc không nhận diện được → coi như USD.
     *
     * <p>Con số FE nhận ở đây chính là con số nó phải gửi ngược lại làm
     * {@code quotedFxRate} lúc checkout — xem
     * {@link #toSettlement(CheckoutPreparation, BigDecimal)}.</p>
     */
    public BigDecimal currentRate(String currency) {
        return rateFor(currency == null ? "USD" : currency);
    }

    /**
     * Chọn tỷ giá thật sự dùng để thu tiền: ưu tiên tỷ giá KHÁCH ĐÃ THẤY, miễn là
     * nó chưa lệch quá ngưỡng so với thị trường hiện tại.
     *
     * <p><b>WHY thu theo tỷ giá cũ chứ không phải tỷ giá mới nhất?</b> Khách chỉ
     * đồng ý với con số họ nhìn thấy. Trong ngưỡng vài phần trăm, chênh lệch nhỏ
     * hơn nhiều so với thiệt hại của việc trừ một số tiền khác số đã báo.</p>
     *
     * <p><b>WHY từ chối thay vì im lặng dùng tỷ giá mới khi lệch quá ngưỡng?</b>
     * Lệch lớn nghĩa là hoặc thị trường vừa biến động mạnh, hoặc request bị sửa.
     * Cả hai trường hợp đều KHÔNG được tự quyết hộ khách: bắt tải lại trang để họ
     * nhìn thấy giá mới rồi tự bấm đồng ý lần nữa.</p>
     */
    private BigDecimal resolveApplicableRate(String quotedCurrency, BigDecimal quotedFxRate) {
        BigDecimal current = rateFor(quotedCurrency);
        if (quotedFxRate == null || quotedFxRate.signum() <= 0) {
            return current;
        }

        BigDecimal drift = quotedFxRate.subtract(current).abs()
                .divide(current, 6, RoundingMode.HALF_UP)
                .movePointRight(2);
        if (drift.compareTo(fxQuoteTolerancePercent) > 0) {
            log.warn("Từ chối checkout vì tỷ giá lệch: quoted={}, current={}, drift={}%, tolerance={}%",
                    quotedFxRate, current, drift, fxQuoteTolerancePercent);
            throw new BusinessException(
                    "The exchange rate has just changed — please reload the page to see the new amount.");
        }
        return quotedFxRate;
    }
}
