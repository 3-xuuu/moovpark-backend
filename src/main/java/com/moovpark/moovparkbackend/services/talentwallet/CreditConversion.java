package com.moovpark.moovparkbackend.services.talentwallet;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Quy đổi Moov Credits ⇄ tiền thật (đơn vị nhỏ nhất) của ví Talent. Số dư trong DB luôn là tiền thật; Credits chỉ là cách hiện
 * và định giá (TALENT_PLAN "Quyết định mới 2026-11-20"):
 *
 * <ul>
 *   <li>VND: 1 Credit = 1.000 đ.</li>
 *   <li>USD: 1 Credit = 5 cent (0,05 USD).</li>
 * </ul>
 *
 * <p>WHY tỷ lệ cố định chứ không theo tỷ giá: Credits là đơn vị giá của MoovPark, cùng một hành động luôn bằng số Credits như
 * nhau ở mọi nước; chỉ số tiền thật khi nạp là khác.</p>
 */
public final class CreditConversion {

    private static final long VND_PER_CREDIT = 1_000L;
    private static final long USD_CENTS_PER_CREDIT = 5L;

    private CreditConversion() {}

    /** Số đơn vị nhỏ nhất của loại tiền tương ứng 1 Credit (VND đồng hoặc USD cent). */
    public static long minorPerCredit(String currency) {
        return "VND".equalsIgnoreCase(currency) ? VND_PER_CREDIT : USD_CENTS_PER_CREDIT;
    }

    /** Credits → tiền thật (đơn vị nhỏ nhất). */
    public static long toMinor(String currency, long credits) {
        return Math.multiplyExact(credits, minorPerCredit(currency));
    }

    /**
     * Tiền thật (đơn vị nhỏ nhất) → Credits. Chia hết thì trả số nguyên (200, không phải 200.00 hay 2E+2); chỉ khi không chia hết
     * (phí 5% của một buổi có thể không tròn Credit) mới trả phần lẻ, tối đa 2 chữ số, cắt bớt.
     */
    public static BigDecimal toCredits(String currency, long minor) {
        long per = minorPerCredit(currency);
        if (minor % per == 0) return BigDecimal.valueOf(minor / per);
        return BigDecimal.valueOf(minor).divide(BigDecimal.valueOf(per), 2, RoundingMode.DOWN).stripTrailingZeros();
    }
}
