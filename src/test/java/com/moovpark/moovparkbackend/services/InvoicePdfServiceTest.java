package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class InvoicePdfServiceTest {

    @Test
    void htmlCarriesTheKeyFactsAndEscapesUserText() {
        Invoice i = Invoice.builder().id(73).status(InvoiceStatus.CONFIRMED).paymentMethod(InvoicePaymentMethod.CASH)
                .amount(new BigDecimal("400000.00")).currencyCode("VND").note("<b>x</b> & y").build();

        String html = InvoicePdfService.html(i, "Trung tam A&B", "Nguyen Van A");

        assertThat(html).contains("#73", "CONFIRMED", "400000 VND", "CASH", "Nguyen Van A", "Trung tam A&amp;B")
                .contains("&lt;b&gt;x&lt;/b&gt; &amp; y").doesNotContain("<b>x</b>");
    }

    @Test
    void renderedPdfIsARealPdf() {
        PdfRenderSupport support = new PdfRenderSupport();
        Invoice i = Invoice.builder().id(1).status(InvoiceStatus.CONFIRMED).amount(new BigDecimal("1000")).build();
        byte[] pdf = support.toPdf(InvoicePdfService.html(i, "MoovPark", "Nguyễn Văn Ấ"), "invoice", 1);
        assertThat(new String(pdf, 0, 5, java.nio.charset.StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
    }
}
