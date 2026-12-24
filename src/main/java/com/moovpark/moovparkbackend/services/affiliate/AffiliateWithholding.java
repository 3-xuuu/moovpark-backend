package com.moovpark.moovparkbackend.services.affiliate;

import com.moovpark.moovparkbackend.models.enums.AffiliateEntityKind;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Quy tắc khấu trừ thuế thu nhập cá nhân khi chi hoa hồng cho đối tác giới thiệu.
 *
 * <p><b>WHY gom vào một lớp riêng?</b> Trước đây mức mặc định nằm rải ở 2 nơi
 * tạo tài khoản (admin tạo tay / KOL tự đăng ký) và phép tính nằm ở nơi thứ ba
 * (lúc lập phiếu chi). Ba nơi đã lệch nhau thật: đường tự đăng ký quên set mức,
 * để trống, và lúc chi thì "để trống" bị hiểu thành 0% — KOL cá nhân được
 * chuyển nguyên số gộp, không khấu trừ đồng nào. Gom lại một chỗ để quy tắc
 * thuế chỉ có duy nhất một nguồn.</p>
 *
 * <p><b>Căn cứ:</b> khoản 2 Điều 50 Nghị định 253/2026/NĐ-CP (hiệu lực 01/07/2026, thay ngưỡng 2 triệu cũ) — tổ chức chi trả thu nhập
 * cho cá nhân KHÔNG ký hợp đồng lao động phải khấu trừ 10% trên thu nhập trước
 * khi trả, áp dụng cho mỗi lần chi trả <b>từ 5 triệu đồng trở lên</b>. Dưới mức
 * đó thì không khấu trừ.</p>
 *
 * <p><b>Ngoài phạm vi lớp này</b> (phải do người phụ trách đặt tay trên từng tài
 * khoản):</p>
 * <ul>
 *   <li><b>Cá nhân không cư trú</b> — tỷ lệ khác 10%, tuỳ loại thu nhập và hiệp
 *       định tránh đánh thuế hai lần với nước sở tại.</li>
 *   <li><b>Cá nhân có bản cam kết 08/CK-TNCN</b> (thu nhập cả năm chưa tới mức
 *       chịu thuế) — đặt mức 0% cho riêng người đó.</li>
 *   <li><b>Hộ/cá nhân kinh doanh có mã số thuế riêng</b> — nghĩa vụ thuế khác
 *       với cá nhân thông thường.</li>
 * </ul>
 */
public final class AffiliateWithholding {

    private AffiliateWithholding() {}

    /**
     * Ngưỡng chi trả bắt đầu phải khấu trừ, đơn vị VND.
     *
     * <p>Chỉ so sánh cho phiếu chi bằng VND: phiếu ngoại tệ gần như luôn là chi
     * cho người ở nước ngoài, thuộc nhóm phải đặt tỷ lệ tay (xem javadoc lớp),
     * nên áp ngưỡng nội địa vào đó là sai.</p>
     */
    public static final long VND_WITHHOLDING_THRESHOLD = 5_000_000L;

    /**
     * Tỷ lệ mặc định gợi ý khi mở tài khoản — người phụ trách sửa được theo hợp đồng.
     *
     * <p><b>Trả về {@code null} với đối tác NGOÀI Việt Nam.</b> Chi tiền ra nước
     * ngoài không dùng mức 10% nội địa: khoản đó rơi vào thuế nhà thầu nước ngoài
     * (Thông tư 103/2014/TT-BTC), và mức thực tế còn phụ thuộc pháp nhân nào của
     * MoovPark đứng ra chi, nước cư trú của đối tác, và hiệp định tránh đánh thuế
     * hai lần giữa hai nước. Không có con số nào đoán được cho đủ mọi trường hợp,
     * nên ở đây KHÔNG đoán — để trống, và lúc lập phiếu chi hệ thống chặn lại
     * buộc người phụ trách quyết định. Đoán sai thì hoặc MoovPark nộp thiếu thuế,
     * hoặc trừ oan tiền của đối tác.</p>
     *
     * @param countryCode mã quốc gia 2 ký tự trên hồ sơ. Để trống = chưa khai;
     *                    coi như Việt Nam vì MoovPark là pháp nhân Việt Nam và
     *                    luồng tự đăng ký hiện chưa hỏi quốc gia. Người phụ trách
     *                    vẫn phải đối chiếu lại ở bước duyệt hồ sơ.
     */
    public static BigDecimal defaultPercentFor(AffiliateEntityKind entityKind, String countryCode) {
        if (!isVietnam(countryCode)) return null;

        // Tổ chức tự kê khai thuế và xuất hoá đơn cho MoovPark → không khấu trừ TNCN.
        return entityKind == AffiliateEntityKind.ORGANIZATION
                ? BigDecimal.ZERO
                : BigDecimal.TEN;
    }

    /** Hồ sơ thuộc diện áp quy định thuế trong nước. Chưa khai quốc gia = coi như Việt Nam. */
    public static boolean isVietnam(String countryCode) {
        return countryCode == null || countryCode.isBlank() || "VN".equalsIgnoreCase(countryCode.trim());
    }

    /**
     * Tỷ lệ THỰC ÁP cho một lần chi cụ thể — đã xét ngưỡng miễn khấu trừ.
     *
     * @param configuredPercent tỷ lệ đặt trên tài khoản (không được null — người
     *                          gọi phải chặn trước, "chưa cấu hình" KHÔNG đồng
     *                          nghĩa với 0%)
     * @param grossAmount       tổng gộp của lần chi này, đơn vị nhỏ nhất của currency
     * @param currency          loại tiền của phiếu chi
     */
    public static BigDecimal effectivePercent(BigDecimal configuredPercent, long grossAmount, String currency) {
        if (configuredPercent == null || configuredPercent.signum() <= 0) return BigDecimal.ZERO;
        if (isBelowVndThreshold(grossAmount, currency)) return BigDecimal.ZERO;
        return configuredPercent;
    }

    /** Lần chi này có nằm dưới ngưỡng phải khấu trừ không. */
    public static boolean isBelowVndThreshold(long grossAmount, String currency) {
        return "VND".equalsIgnoreCase(currency) && grossAmount < VND_WITHHOLDING_THRESHOLD;
    }

    /**
     * Số thuế khấu trừ. Làm tròn XUỐNG — trừ thiếu vài đồng thì đối tác nhận
     * nhỉnh hơn, đúng quy ước làm tròn của toàn hệ thống (xem PromoCode#computeDiscount).
     */
    public static long amount(BigDecimal effectivePercent, long grossAmount) {
        if (effectivePercent == null || effectivePercent.signum() <= 0 || grossAmount <= 0) return 0L;
        return BigDecimal.valueOf(grossAmount)
                .multiply(effectivePercent)
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN)
                .longValue();
    }
}
