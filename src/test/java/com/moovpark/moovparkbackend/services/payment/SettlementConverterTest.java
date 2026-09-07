package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.services.payment.dto.CheckoutPreparation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Quy đổi tiền là chỗ sai một lần là mất tiền thật hoặc thu nhầm khách, nên
 * phần số học được khoá lại bằng test thay vì tin vào đọc code.
 *
 * <p>PHẠM VI: thuần số học + mutate invoice, không chạm DB/gateway — converter
 * vốn không có phụ thuộc nào ngoài một giá trị tỷ giá.</p>
 */
class SettlementConverterTest {

    private static final BigDecimal RATE = new BigDecimal("26000");

    private SettlementConverter converter;
    private UsdVndMarketRateProvider rateProvider;

    @BeforeEach
    void setUp() {
        rateProvider = mock(UsdVndMarketRateProvider.class);
        when(rateProvider.currentRate()).thenReturn(RATE);
        converter = new SettlementConverter(rateProvider);
    }

    @Test
    void toVnd_convertsUsdCentsUsingRate() {
        // $99.00 = 9900 cents → 99 × 26.000 = 2.574.000 ₫
        assertEquals(2_574_000L, converter.toVnd(9900L, "USD"));
        // Gói năm $990.00
        assertEquals(25_740_000L, converter.toVnd(99_000L, "USD"));
        // Partner phụ $49.00
        assertEquals(1_274_000L, converter.toVnd(4900L, "USD"));
    }

    @Test
    void toVnd_handlesLegacySgdInvoicesTheSameWay() {
        // Đơn cũ mang nhãn "SGD" vẫn là currency 2 chữ số thập phân → cùng công thức.
        // Đây là lý do dùng CurrencyResolver.minorUnitsPerMajor thay vì hardcode "USD".
        assertEquals(converter.toVnd(9900L, "USD"), converter.toVnd(9900L, "SGD"));
    }

    @Test
    void toVnd_roundsHalfUpToWholeDong() {
        // 1 cent = 0,01 × 26.000 = 260 ₫ (chia hết, không phát sinh lẻ)
        assertEquals(260L, converter.toVnd(1L, "USD"));
        // 3 cents = 0,03 × 26.000 = 780 ₫
        assertEquals(780L, converter.toVnd(3L, "USD"));
    }

    @Test
    void toVnd_throwsWhenRateMissing() {
        when(rateProvider.currentRate()).thenReturn(null);
        // Thà chặn hẳn checkout còn hơn tạo đơn với số tiền 0 hoặc sai.
        assertThrows(BusinessException.class, () -> converter.toVnd(9900L, "USD"));
    }

    @Test
    void toSettlement_isNoOpForVndOrder() {
        CheckoutPreparation prep = prep("VND", 2_400_000L);

        CheckoutPreparation result = converter.toSettlement(prep);

        assertSame(prep, result, "Đơn VND không được tạo object mới");
        assertNull(result.invoice().getDisplayCurrency(), "Đơn VND không có quy đổi nên không stamp display*");
        assertNull(result.invoice().getFxRate());
        assertEquals(new BigDecimal("2400000"), result.invoice().getTotalAmount());
    }

    @Test
    void toSettlement_convertsAndKeepsQuotedAmountOnInvoice() {
        CheckoutPreparation prep = prep("USD", 9900L);

        CheckoutPreparation result = converter.toSettlement(prep);

        // Số tiền gửi sang gateway = VND, vì VNPAY chỉ nhận VND.
        assertEquals(2_574_000L, result.amount());
        assertEquals("VND", result.currency());

        InvoiceSubscription invoice = result.invoice();
        // total_amount PHẢI là VND: PaymentServiceImpl.verifyAmount so sánh thẳng
        // giá trị này với số tiền VNPAY báo. Để nguyên 9900 là mọi đơn quốc tế
        // rớt vào nhánh "Amount mismatch" dù khách đã trả tiền.
        assertEquals(0, new BigDecimal("2574000").compareTo(invoice.getTotalAmount()));
        assertEquals("VND", invoice.getCurrency());

        // Giá niêm yết được giữ lại để hiển thị / xuất hoá đơn / đối soát.
        assertEquals("USD", invoice.getDisplayCurrency());
        assertEquals(0, new BigDecimal("9900").compareTo(invoice.getDisplayAmount()));
        assertEquals(0, RATE.compareTo(invoice.getFxRate()));
    }

    @Test
    void toSettlement_carriesDescriptionAndMetadataThrough() {
        CheckoutPreparation prep = prep("USD", 9900L);

        CheckoutPreparation result = converter.toSettlement(prep);

        assertEquals("MoovPark Professional - Monthly", result.description());
        assertEquals(prep.metadata(), result.metadata());
    }

    private CheckoutPreparation prep(String currency, long amount) {
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .orderId("SUB0000240c88e546")
                .email("center@example.com")
                .currency(currency)
                .totalAmount(BigDecimal.valueOf(amount))
                .build();
        return new CheckoutPreparation(invoice, amount, currency,
                "MoovPark Professional - Monthly", Map.of("purchaseType", "UPGRADE"));
    }
}
