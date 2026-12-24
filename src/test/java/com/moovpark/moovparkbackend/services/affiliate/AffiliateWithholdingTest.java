package com.moovpark.moovparkbackend.services.affiliate;

import com.moovpark.moovparkbackend.models.enums.AffiliateEntityKind;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Khoa quy tac khau tru thue TNCN — khoan 2 Dieu 50 Nghi dinh 253/2026/ND-CP.
 *
 * <p>Doi mot con so o day la doi NGHIA VU THUE cua MoovPark, khong phai doi mot
 * chi tiet ky thuat. Moi test dat ten theo tinh huong doi thuc de nguoi khong
 * lam ky thuat doc van hieu dang bao ve dieu gi.</p>
 */
class AffiliateWithholdingTest {

    private static final BigDecimal TEN_PERCENT = BigDecimal.TEN;

    // ─────────── Muc mac dinh luc mo tai khoan ───────────

    @Test
    void caNhanVietNam_macDinhKhauTru10PhanTram() {
        assertThat(AffiliateWithholding.defaultPercentFor(AffiliateEntityKind.INDIVIDUAL, "VN"))
                .isEqualByComparingTo("10");
    }

    @Test
    void toChucVietNam_khongKhauTruViTuKeKhaiThue() {
        assertThat(AffiliateWithholding.defaultPercentFor(AffiliateEntityKind.ORGANIZATION, "VN"))
                .isEqualByComparingTo("0");
    }

    @Test
    void chuaKhaiQuocGia_coiNhuVietNam() {
        // Form tu dang ky chua hoi quoc gia. MoovPark la phap nhan Viet Nam nen
        // mac dinh trong nuoc la suy doan hop ly nhat — nguoi duyet ho so doi chieu lai.
        assertThat(AffiliateWithholding.defaultPercentFor(AffiliateEntityKind.INDIVIDUAL, null))
                .isEqualByComparingTo("10");
        assertThat(AffiliateWithholding.defaultPercentFor(AffiliateEntityKind.INDIVIDUAL, "  "))
                .isEqualByComparingTo("10");
    }

    // ─────────── Doi tac ngoai Viet Nam: KHONG doan ───────────

    @Test
    void doiTacNuocNgoai_khongDatMucMacDinh() {
        // Tra null = "chua cau hinh" → lap phieu chi se bi chan, buoc nguoi phu
        // trach quyet dinh. Dat bua 10% cho nguoi nuoc ngoai la tru oan tien ho
        // hoac lam MoovPark nop sai thue nha thau.
        assertThat(AffiliateWithholding.defaultPercentFor(AffiliateEntityKind.INDIVIDUAL, "SG")).isNull();
        assertThat(AffiliateWithholding.defaultPercentFor(AffiliateEntityKind.ORGANIZATION, "DE")).isNull();
        assertThat(AffiliateWithholding.defaultPercentFor(AffiliateEntityKind.INDIVIDUAL, "US")).isNull();
    }

    @Test
    void maQuocGiaVietNam_khongPhanBietHoaThuong() {
        assertThat(AffiliateWithholding.isVietnam("vn")).isTrue();
        assertThat(AffiliateWithholding.isVietnam("VN")).isTrue();
        assertThat(AffiliateWithholding.isVietnam("sg")).isFalse();
    }

    // ─────────── Nguong 5 trieu dong ───────────

    @Test
    void chiDung5Trieu_daPhaiKhauTru() {
        // "Tu 5 trieu tro len" — dung 5 trieu la DA thuoc dien khau tru.
        BigDecimal percent = AffiliateWithholding.effectivePercent(TEN_PERCENT, 5_000_000L, "VND");

        assertThat(percent).isEqualByComparingTo("10");
        assertThat(AffiliateWithholding.amount(percent, 5_000_000L)).isEqualTo(500_000L);
    }

    @Test
    void chiDuoi5Trieu_khongKhauTru() {
        BigDecimal percent = AffiliateWithholding.effectivePercent(TEN_PERCENT, 4_999_999L, "VND");

        assertThat(percent).isEqualByComparingTo("0");
        assertThat(AffiliateWithholding.amount(percent, 4_999_999L)).isZero();
    }

    @Test
    void chiTrenNguong_khauTruBinhThuong() {
        BigDecimal percent = AffiliateWithholding.effectivePercent(TEN_PERCENT, 8_000_000L, "VND");

        assertThat(AffiliateWithholding.amount(percent, 8_000_000L)).isEqualTo(800_000L);
    }

    // ─────────── Ngoai te: nguong noi dia KHONG duoc ap ───────────

    @Test
    void phieuNgoaiTe_khongApNguongVnd() {
        // 100.00 USD = 10000 cents, nho hon con so 5.000.000 nhung day la USD.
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
