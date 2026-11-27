package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class InvoicePdfServiceTest {

    private static final InvoicePdfService.Seller SELLER =
            new InvoicePdfService.Seller("Trung tam A&B", "0312345678", "12 Le Loi", "0900000000");

    @Test
    void htmlCarriesTheKeyFactsInTheChosenLanguageAndEscapesUserText() {
        Invoice i = Invoice.builder().id(73).status(InvoiceStatus.CONFIRMED).paymentMethod(InvoicePaymentMethod.CASH)
                .amount(new BigDecimal("400000.00")).currencyCode("VND").note("<b>x</b> & y").build();

        String html = InvoicePdfService.html(i, SELLER, "Nguyen Van A", "vi");

        // Nhãn tiếng Việt thay cho tên enum thô; tên bên bán và ghi chú đều được escape.
        assertThat(html).contains("#73", "Biên lai thu tiền", "Đã thanh toán", "Tiền mặt", "Nguyen Van A",
                        "Trung tam A&amp;B", "0312345678", "400.000").doesNotContain("400.000,00")
                .contains("&lt;b&gt;x&lt;/b&gt; &amp; y").doesNotContain("<b>x</b>", "CONFIRMED", "CASH");
    }

    @Test
    void vatRequestShowsBuyerBlockAndUnknownLanguageFallsBackToEnglish() {
        Invoice i = Invoice.builder().id(5).status(InvoiceStatus.CONFIRMED).amount(new BigDecimal("100"))
                .currencyCode("USD").invoiceRequested(true).companyName("ACME Ltd").taxCode("123").einvoiceStatus("PENDING").build();

        String html = InvoicePdfService.html(i, SELLER, null, "xx");

        assertThat(html).contains("Payment receipt", "Buyer (for VAT invoice)", "ACME Ltd", "Requested, pending");
    }

    @Test
    void receiptWithoutVatRequestHasNoBuyerBlock() {
        Invoice i = Invoice.builder().id(6).status(InvoiceStatus.CONFIRMED).amount(new BigDecimal("100")).build();

        assertThat(InvoicePdfService.html(i, SELLER, null, "en")).doesNotContain("Buyer (for VAT invoice)");
    }

    @Test
    void everyLanguageRendersARealPdf() {
        PdfRenderSupport support = new PdfRenderSupport();
        Invoice i = Invoice.builder().id(1).status(InvoiceStatus.CONFIRMED).paymentMethod(InvoicePaymentMethod.BANK_TRANSFER)
                .amount(new BigDecimal("1000000")).currencyCode("VND").invoiceRequested(true).companyName("Công ty Ấ")
                .taxCode("0312345678").einvoiceStatus("ISSUED").einvoiceNumber("C26TAA-1").build();
        for (String lang : new String[]{"en", "vi", "zh", "th", "id", "ms", "fr", "es"}) {
            byte[] pdf = support.toPdf(InvoicePdfService.html(i, SELLER, "Nguyễn Văn Ấ", lang), "invoice", 1);
            assertThat(new String(pdf, 0, 5, java.nio.charset.StandardCharsets.ISO_8859_1)).as(lang).isEqualTo("%PDF-");
        }
    }
}
