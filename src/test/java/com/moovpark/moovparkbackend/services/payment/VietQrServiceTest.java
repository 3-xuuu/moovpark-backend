package com.moovpark.moovparkbackend.services.payment;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Spec URL da xac minh truc tiep qua vietqr.io/danh-sach-api/link-tao-ma-nhanh/
 * (2026-08-16) — xem VietQrService javadoc. Test bao ve dung format + cac case
 * an toan (khong doan bankId/accountNo, cat content dung 50 ky tu addInfo).
 */
class VietQrServiceTest {

    private final VietQrService service = new VietQrService();

    @Test
    void buildsUrlWithAmountAndContent() {
        String url = service.buildQuickLinkUrl(
                "vietcombank", "0123456789", BigDecimal.valueOf(2_400_000), "hoc phi lop A1");

        assertThat(url).startsWith("https://img.vietqr.io/image/vietcombank-0123456789-compact2.png");
        assertThat(url).contains("amount=2400000");
        assertThat(url).contains("addInfo=hoc");
    }

    @Test
    void returnsNull_whenBankIdMissing() {
        assertThat(service.buildQuickLinkUrl(null, "0123456789", null, null)).isNull();
        assertThat(service.buildQuickLinkUrl("  ", "0123456789", null, null)).isNull();
    }

    @Test
    void returnsNull_whenAccountNoMissing() {
        assertThat(service.buildQuickLinkUrl("vietcombank", null, null, null)).isNull();
        assertThat(service.buildQuickLinkUrl("vietcombank", "  ", null, null)).isNull();
    }

    @Test
    void omitsAmountParam_whenAmountNullOrNonPositive() {
        String urlNull = service.buildQuickLinkUrl("vietcombank", "0123456789", null, "test");
        assertThat(urlNull).doesNotContain("amount=");

        String urlZero = service.buildQuickLinkUrl("vietcombank", "0123456789", BigDecimal.ZERO, "test");
        assertThat(urlZero).doesNotContain("amount=");

        String urlNegative = service.buildQuickLinkUrl("vietcombank", "0123456789", BigDecimal.valueOf(-100), "test");
        assertThat(urlNegative).doesNotContain("amount=");
    }

    @Test
    void omitsAddInfoParam_whenContentBlank() {
        String url = service.buildQuickLinkUrl("vietcombank", "0123456789", BigDecimal.TEN, null);
        assertThat(url).doesNotContain("addInfo=");

        String urlBlank = service.buildQuickLinkUrl("vietcombank", "0123456789", BigDecimal.TEN, "   ");
        assertThat(urlBlank).doesNotContain("addInfo=");
    }

    @Test
    void truncatesContentTo50Chars_hardVietQrLimit() {
        String longContent = "a".repeat(80);
        String url = service.buildQuickLinkUrl("vietcombank", "0123456789", null, longContent);

        assertThat(url).contains("addInfo=" + "a".repeat(50));
        assertThat(url).doesNotContain("a".repeat(51));
    }

    @Test
    void encodesVietnameseDiacriticsAndSpacesInContent() {
        String url = service.buildQuickLinkUrl("vietcombank", "0123456789", null, "Học phí tháng 8");

        // Khong con space/dau tho trong URL — da qua percent-encode.
        assertThat(url).doesNotContain(" ");
        assertThat(url).doesNotContain("ọ");
    }
}
