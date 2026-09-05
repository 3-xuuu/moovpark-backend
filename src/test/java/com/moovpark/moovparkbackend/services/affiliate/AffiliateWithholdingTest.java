package com.moovpark.moovparkbackend.services.affiliate;

import com.moovpark.moovparkbackend.models.enums.AffiliateEntityKind;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Khoa quy tac khau tru thue TNCN — Dieu 25 Thong tu 111/2013/TT-BTC.
 *
 * <p>Doi mot con so o day la doi NGHIA VU THUE cua MoovPark, khong phai doi mot
 * chi tiet ky thuat. Moi test dat ten theo tinh huong doi thuc de nguoi khong
 * lam ky thuat doc van hieu dang bao ve dieu gi.</p>
 */
class AffiliateWithholdingTest {

    private static final BigDecimal TEN_PERCENT = BigDecimal.TEN;

    // ─────────── Muc mac dinh luc mo tai khoan ───────────

    @Test
    void caNhan_macDinhKhauTru10PhanTram() {
        assertThat(AffiliateWithholding.defaultPercentFor(AffiliateEntityKind.INDIVIDUAL))
                .isEqualByComparingTo("10");
    }

    @Test
    void toChuc_khongKhauTruVìTuKeKhaiThue() {
        assertThat(AffiliateWithholding.defaultPercentFor(AffiliateEntityKind.ORGANIZATION))
                .isEqualByComparingTo("0");
    }

    // ─────────── Nguong 2 trieu dong ───────────

    @Test
    void chiDung2Trieu_daPhaiKhauTru() {
        // "Tu 2 trieu tro len" — dung 2 trieu la DA thuoc dien khau tru.
        BigDecimal percent = AffiliateWithholding.effectivePercent(TEN_PERCENT, 2_000_000L, "VND");

        assertThat(percent).isEqualByComparingTo("10");
        assertThat(AffiliateWithholding.amount(percent, 2_000_000L)).isEqualTo(200_000L);
    }

    @Test
    void chiDuoi2Trieu_khongKhauTru() {
        BigDecimal percent = AffiliateWithholding.effectivePercent(TEN_PERCENT, 1_999_999L, "VND");

        assertThat(percent).isEqualByComparingTo("0");
        assertThat(AffiliateWithholding.amount(percent, 1_999_999L)).isZero();
    }

    @Test
    void chiTrenNguong_khauTruBinhThuong() {
        BigDecimal percent = AffiliateWithholding.effectivePercent(TEN_PERCENT, 5_000_000L, "VND");

        assertThat(AffiliateWithholding.amount(percent, 5_000_000L)).isEqualTo(500_000L);
    }

    // ─────────── Ngoai te: nguong noi dia KHONG duoc ap ───────────

    @Test
    void phieuNgoaiTe_khongApNguongVnd() {
        // 100.00 USD = 10000 cents, nho hon con so 2.000.000 nhung day la USD.
        // Ap nguong VND vao se mien khau tru oan cho moi phieu ngoai te.
        BigDecimal percent = AffiliateWithholding.effectivePercent(TEN_PERCENT, 10_000L, "USD");

        assertThat(percent).isEqualByComparingTo("10");
        assertThat(AffiliateWithholding.amount(percent, 10_000L)).isEqualTo(1_000L);
    }

    @Test
    void phieuEur_cungKhongApNguongVnd() {
        assertThat(AffiliateWithholding.effectivePercent(TEN_PERCENT, 5_000L, "EUR"))
                .isEqualByComparingTo("10");
    }

    // ─────────── Ty le dat rieng tren tung ho so ───────────

    @Test
    void mucRieng0PhanTram_duocTonTrong() {
        // Vd ca nhan co ban cam ket 08/CK-TNCN — nguoi phu trach dat 0% cho rieng ho.
        assertThat(AffiliateWithholding.effectivePercent(BigDecimal.ZERO, 50_000_000L, "VND"))
                .isEqualByComparingTo("0");
    }

    @Test
    void mucRieng20PhanTram_duocTonTrong() {
        // Vd ca nhan khong cu tru.
        BigDecimal percent = AffiliateWithholding.effectivePercent(
                new BigDecimal("20"), 10_000_000L, "VND");

        assertThat(AffiliateWithholding.amount(percent, 10_000_000L)).isEqualTo(2_000_000L);
    }

    // ─────────── Lam tron ───────────

    @Test
    void lamTronXuong_doiTacNhanNhinhHon() {
        // 10% cua 2.000.005 = 200.000,5 -> khau tru 200.000, khong phai 200.001.
        assertThat(AffiliateWithholding.amount(TEN_PERCENT, 2_000_005L)).isEqualTo(200_000L);
    }

    @Test
    void tongBangKhong_khongKhauTru() {
        assertThat(AffiliateWithholding.amount(TEN_PERCENT, 0L)).isZero();
    }
}
