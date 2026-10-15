package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.models.enums.PointType;
import com.moovpark.moovparkbackend.services.points.PointReceiptService.CompanyInvoice;
import com.moovpark.moovparkbackend.services.points.PointReceiptService.Line;
import com.moovpark.moovparkbackend.services.points.PointReceiptService.ReceiptView;
import com.moovpark.moovparkbackend.services.points.PointReceiptService.Seller;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PointReceiptPdfServiceTest {

    private final PointReceiptPdfService service = new PointReceiptPdfService(null);
    private final Seller seller = new Seller("ACME <b>CO</b>", "0123456789", "1 Lê Lợi", null, null, "Cảm ơn quý khách");

    private ReceiptView spend(boolean copy, String status) {
        return new ReceiptView("SPEND", "S26-000123", status, copy, LocalDateTime.of(2026, 10, 15, 9, 30), seller,
                "Quầy nước", "An", "Lan", "VND", new BigDecimal("1000"), "điểm", PointType.PAID,
                List.of(new Line("Trà <sữa>", 50, 2, 100, List.of("Size: L"), "ít đá")),
                100, BigDecimal.ZERO, 400, null, null, null, null, null, "VAT_AT_TOPUP", null);
    }

    private ReceiptView topup(boolean withVat, CompanyInvoice company) {
        return new ReceiptView("TOPUP", "T26-000045", "PAID", false, LocalDateTime.of(2026, 10, 15, 9, 30), seller,
                "Trụ sở", "An", "Lan", "VND", new BigDecimal("1000"), "điểm", PointType.PAID,
                List.of(new Line("Gói 500k", 550, 1, 550, List.of(), null)), 550, new BigDecimal("500000"), 550, "Gói 500k",
                "CASH", withVat ? new BigDecimal("8.00") : null, withVat ? new BigDecimal("462962.96") : null,
                withVat ? new BigDecimal("37037.04") : null, "MONEY_RECEIPT", company);
    }

    @Test
    void usesTheCustomerLanguageAndFallsBackToEnglish() {
        assertThat(service.html(spend(false, "COMPLETED"), "vi")).contains("Biên nhận trừ điểm").contains("Điểm nạp đã trừ");
        assertThat(service.html(spend(false, "COMPLETED"), "zh")).contains("积分小票");
        assertThat(service.html(spend(false, "COMPLETED"), "xx")).contains("Points receipt");
        assertThat(service.html(spend(false, "COMPLETED"), null)).contains("Points receipt");
    }

    @Test
    void escapesEverythingTheUserTyped() {
        String html = service.html(spend(false, "COMPLETED"), "en");
        assertThat(html).doesNotContain("<b>CO</b>").contains("ACME &lt;b&gt;CO&lt;/b&gt;");
        assertThat(html).contains("Trà &lt;sữa&gt;").contains("+ Size: L").contains("* ít đá");
    }

    @Test
    void copyAndVoidedBannersAreShownOnlyWhenRelevant() {
        assertThat(service.html(spend(true, "VOIDED"), "vi")).contains("BẢN SAO").contains("ĐÃ HUỶ");
        String original = service.html(spend(false, "COMPLETED"), "vi");
        assertThat(original).doesNotContain("BẢN SAO").doesNotContain("ĐÃ HUỶ");
    }

    @Test
    void spendReceiptHasNoMoneyOrTaxLines() {
        String html = service.html(spend(false, "COMPLETED"), "en");
        assertThat(html).doesNotContain("Amount before tax").doesNotContain("Total paid").contains("Balance left")
                .contains("VAT invoice was issued when points were topped up");
    }

    @Test
    void topupReceiptPrintsTheServerComputedTaxOnlyWhenConfigured() {
        String withVat = service.html(topup(true, null), "en");
        assertThat(withVat).contains("Amount before tax").contains("8%").contains("VAT is calculated on the top-up");
        String noVat = service.html(topup(false, null), "en");
        assertThat(noVat).doesNotContain("Amount before tax").doesNotContain("VAT rate").contains("Receipt for money received");
    }

    @Test
    void companyInvoiceLineShowsRequestedOrIssuedNumber() {
        assertThat(service.html(topup(true, new CompanyInvoice(true, "PENDING", null)), "en")).contains("Company invoice: requested");
        assertThat(service.html(topup(true, new CompanyInvoice(true, "ISSUED", "1C26TAA-1")), "en")).contains("Company invoice no. 1C26TAA-1");
        assertThat(service.html(topup(true, new CompanyInvoice(false, null, null)), "en")).doesNotContain("Company invoice");
    }
}
