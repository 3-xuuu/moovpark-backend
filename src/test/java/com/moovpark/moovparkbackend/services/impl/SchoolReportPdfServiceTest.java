package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiPoint;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiSummary;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.TargetVsActual;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Render thật một bản báo cáo rồi bóc chữ ra khỏi PDF.
 *
 * <p>WHY bóc chữ chứ không chỉ đếm byte: hai lỗi cũ của lớp PDF đều IM LẶNG — file
 * vẫn sinh ra, kích thước vẫn hợp lý, chỉ là tiếng Việt biến thành "#" (thiếu font
 * Unicode) hoặc ảnh trắng. Một assert "bytes.length > 0" sẽ xanh trong cả hai ca.</p>
 *
 * <p>Không nạp Spring context: {@link SchoolReportPdfService} chỉ phụ thuộc
 * {@link PdfRenderSupport}, còn field {@code uploadBaseDir} không được chạm tới khi
 * báo cáo không có ảnh.</p>
 */
class SchoolReportPdfServiceTest {

    private SchoolReportPdfService service;

    @BeforeEach
    void setUp() {
        service = new SchoolReportPdfService(new PdfRenderSupport());
    }

    @Test
    void render_producesPdfWithVietnameseTextIntact() throws Exception {
        byte[] pdf = service.render(sampleData(), "vi");

        // Chữ ký file PDF — bắt trường hợp renderer trả về rác.
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        String text = extractText(pdf);

        // Tiếng Việt có dấu phải sống sót. "Doanh thu" không dấu nên vô dụng ở đây;
        // tên trường và nhãn có dấu mới thực sự ép font phải có glyph.
        // Nhãn ô KPI đi qua `text-transform:uppercase` nên khớp bản hoa.
        assertThat(text).contains("BÁO CÁO THÁNG");
        assertThat(text).contains("TỈ LỆ CHUYỂN ĐỔI");
        assertThat(text).contains("Trường Mầm non Hoa Sữa");
        assertThat(text).contains("Nguyễn Thị Lan");

        // Kỳ hiển thị dạng người đọc, không phải yyyy-MM thô.
        assertThat(text).contains("07/2026").doesNotContain("2026-07");

        // SLA 120 phút phải in "2h", không phải "120 phút".
        assertThat(text).contains("Ngưỡng phản hồi của trường: 2h");

        // WON_COUNT in số trần ("12"), KHÔNG đi qua bộ format tiền — đúng lỗi "3 ₫" ở web.
        assertThat(text).contains("Số lead chốt 12 10 120%");

        // Con số cảnh báo bằng 0 vẫn phải in ra — bảng trống và bảng toàn 0 khác nhau.
        assertThat(text).contains("PHỤ HUYNH ĐANG CHỜ");
    }

    @Test
    void render_survivesEmptySalesAndZeroRevenue() throws Exception {
        // Trường mới tinh: chưa nhân viên, chưa doanh thu. Bar chart chia cho max=0.
        SchoolReportPdfService.MonthlyReportData data = SchoolReportPdfService.MonthlyReportData.builder()
                .schoolName("Trung tâm Mới")
                .period("2026-07")
                .slaMinutes(120)
                .overall(emptySummary())
                .salesRows(List.of())
                .trend(List.of(KpiPoint.builder()
                        .period("2026-07").revenue(BigDecimal.ZERO)
                        .wonCount(0).totalLeads(0).convertRate(0).build()))
                .build();

        String text = extractText(service.render(data, "vi"));

        assertThat(text).contains("Trung tâm Mới");
        assertThat(text).contains("Chưa có nhân viên tư vấn nào");
    }

    @Test
    void render_supportsFrenchAndSpanishRegionalLocales() throws Exception {
        String french = extractText(service.render(sampleData(), "fr-FR"));
        assertThat(french).contains("RAPPORT MENSUEL", "TAUX DE CONVERSION", "Points d’attention");

        String spanish = extractText(service.render(sampleData(), "es_MX"));
        assertThat(spanish).contains("INFORME MENSUAL", "TASA DE CONVERSIÓN", "Requiere atención");
    }

    // ──────────────────────── fixtures ────────────────────────

    /** pdfbox 2.x: {@code PDDocument.load(byte[])}. Bản 3 đổi sang {@code Loader.loadPDF}. */
    private static String extractText(byte[] pdf) throws Exception {
        try (PDDocument doc = PDDocument.load(pdf)) {
            return new PDFTextStripper().getText(doc);
        }
    }

    private static SchoolReportPdfService.MonthlyReportData sampleData() {
        KpiSummary overall = KpiSummary.builder()
                .staffName("Trường Mầm non Hoa Sữa")
                .period("2026-07")
                .totalLeads(38).wonCount(12).lostCount(6)
                .convertRate(32).revenue(new BigDecimal("240000000"))
                .avgResponseMinutes(45).leadSlaBreaches(3).activityCount(154)
                .messagesSent(210).avgReplyMinutes(18).replySlaBreaches(2).awaitingReply(0)
                .targets(List.of(
                        TargetVsActual.builder().metric("REVENUE")
                                .target(new BigDecimal("300000000"))
                                .actual(new BigDecimal("240000000"))
                                .attainmentPct(80).build(),
                        TargetVsActual.builder().metric("WON_COUNT")
                                .target(new BigDecimal("10")).actual(new BigDecimal("12"))
                                .attainmentPct(120).build()))
                .build();

        KpiSummary lan = KpiSummary.builder()
                .staffId(7).staffName("Nguyễn Thị Lan").role("SALES").period("2026-07")
                .totalLeads(20).wonCount(8).lostCount(3).convertRate(40)
                .revenue(new BigDecimal("120000000")).avgResponseMinutes(30)
                .leadSlaBreaches(1).activityCount(80)
                .messagesSent(0).avgReplyMinutes(null).replySlaBreaches(0).awaitingReply(0)
                .targets(List.of())
                .build();

        return SchoolReportPdfService.MonthlyReportData.builder()
                .schoolName("Trường Mầm non Hoa Sữa")
                .period("2026-07")
                .slaMinutes(120)
                .overall(overall)
                .salesRows(List.of(lan))
                .trend(List.of(
                        KpiPoint.builder().period("2026-06").revenue(new BigDecimal("180000000"))
                                .wonCount(9).totalLeads(30).convertRate(30).build(),
                        KpiPoint.builder().period("2026-07").revenue(new BigDecimal("240000000"))
                                .wonCount(12).totalLeads(38).convertRate(32).build()))
                .build();
    }

    private static KpiSummary emptySummary() {
        return KpiSummary.builder()
                .staffName("Trung tâm Mới").period("2026-07")
                .totalLeads(0).wonCount(0).lostCount(0).convertRate(0)
                .revenue(BigDecimal.ZERO).avgResponseMinutes(null)
                .leadSlaBreaches(0).activityCount(0)
                .messagesSent(0).avgReplyMinutes(null).replySlaBreaches(0).awaitingReply(0)
                .targets(List.of())
                .build();
    }
}
