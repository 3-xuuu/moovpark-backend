package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.assessment.LayoutDocument;
import com.moovpark.moovparkbackend.assessment.LayoutDocument.Block;
import com.moovpark.moovparkbackend.assessment.LayoutDocument.Signer;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import com.moovpark.moovparkbackend.services.ReportLayoutData;
import com.moovpark.moovparkbackend.services.ReportLayoutData.Legend;
import com.moovpark.moovparkbackend.services.ReportLayoutData.LegendLevel;
import com.moovpark.moovparkbackend.services.ReportLayoutData.Row;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * PDF học bạ dựng theo phiếu giấy mẫu: thanh tiêu đề, khung học viên, bảng chú giải mức, môn = thanh màu + ô kết quả tô màu mức,
 * nhận xét chung (san hô), trao đổi với gia đình (vàng cam). Kiểm cả chữ lẫn MÀU thật được vẽ ra trang — màu là phần dễ mất im lặng.
 */
class ReportLayoutCardPdfTest {

    private static final int EXCELLENT = 0x9fd3f5;
    private static final int GOOD = 0xa8d5a2;
    private static final int APPRECIATION_BAR = 0xe0806a;
    private static final int FAMILY_BAR = 0xf0b04a;

    private final ReportLayoutPdfService service = new ReportLayoutPdfService(new PdfRenderSupport());

    private static Map<String, String> vi(String text) {
        return Map.of("vi", text);
    }

    private static ReportLayoutData data(String firstLevelColor) {
        List<Row> items = List.of(
                new Row(0, vi("Nghe"), "A", null, firstLevelColor, false),
                new Row(1, vi("Hiểu hội thoại ngắn"), "A", null, firstLevelColor, false),
                new Row(1, vi("Cô Hoa"), "Con tập trung tốt trong giờ nghe.", null, null, true),
                new Row(0, vi("Nói"), "B", null, "#a8d5a2", false),
                new Row(1, vi("Tham gia hội thoại"), "B", null, "#a8d5a2", false));
        List<Legend> legend = List.of(new Legend(vi("Mức đạt"), List.of(
                new LegendLevel("A", vi("Xuất sắc"), "#9fd3f5", "90 → 100"),
                new LegendLevel("B", vi("Tốt"), "#a8d5a2", "70 → 90"))));
        return new ReportLayoutData("Trung tâm Moov", "Nguyễn An", "Lớp A", "Tiếng Anh", "Cô Hoa", vi("Học kỳ 1"), null,
                "Con học tốt, cần luyện thêm kỹ năng viết.", items, List.of(), List.of(), List.of(), List.of(), List.of(),
                LocalDate.of(2026, 10, 1), List.of(), List.of(), null, null, null, null, LocalDate.of(2012, 6, 7), legend);
    }

    private static LayoutDocument document() {
        return new LayoutDocument(null, null, new LayoutDocument.LocaleConfig("vi", null, null), List.of(
                new Block("HEADER", null, null, null, null),
                new Block("STUDENT_INFO", null, null, null, null),
                new Block("GRADE_TABLE", null, null, null, null),
                new Block("COMMENT", null, null, null, null),
                new Block("SIGNATURES", vi("Trao đổi với gia đình"), null,
                        List.of(new Signer(vi("Giáo viên"), "Cô Hoa"), new Signer(vi("Phụ huynh"), null)), null)));
    }

    private static int countNear(List<BufferedImage> pages, int rgb) {
        int hits = 0;
        for (BufferedImage page : pages) hits += countNear(page, rgb);
        return hits;
    }

    private static int countNear(BufferedImage page, int rgb) {
        int hits = 0;
        for (int y = 0; y < page.getHeight(); y++) {
            for (int x = 0; x < page.getWidth(); x++) {
                int p = page.getRGB(x, y);
                if (Math.abs((p >> 16 & 0xFF) - (rgb >> 16 & 0xFF)) <= 6 && Math.abs((p >> 8 & 0xFF) - (rgb >> 8 & 0xFF)) <= 6
                        && Math.abs((p & 0xFF) - (rgb & 0xFF)) <= 6) hits++;
            }
        }
        return hits;
    }

    @Test
    @DisplayName("PDF học bạ có đủ chữ các phần và các mảng màu: mức đạt, nhận xét chung, trao đổi gia đình")
    void rendersCardSectionsWithLevelColours() throws Exception {
        byte[] pdf = service.render(document(), data("#9fd3f5"), "vi");
        String dir = System.getenv("REPORT_PROBE_DIR");   // tuỳ chọn: ghi PDF / ảnh trang ra để xem bằng mắt
        try (PDDocument document = PDDocument.load(pdf)) {
            PDFRenderer renderer = new PDFRenderer(document);
            // Khối nào vừa trang thì ở lại, khối không vừa (không ngắt giữa) sang trang sau: đếm màu trên MỌI trang.
            List<BufferedImage> pages = new java.util.ArrayList<>();
            for (int i = 0; i < document.getNumberOfPages(); i++) pages.add(renderer.renderImageWithDPI(i, 72));
            if (dir != null) {
                java.nio.file.Files.write(java.nio.file.Path.of(dir, "card.pdf"), pdf);
                ImageIO.write(new PDFRenderer(document).renderImageWithDPI(0, 100), "png", new File(dir, "card-page.png"));
            }
            String text = new PDFTextStripper().getText(document).replaceAll("\\s+", " ");
            assertThat(text).contains("Nguyễn An", "07/06/2012", "Học kỳ 1", "Bảng mã đánh giá", "Xuất sắc", "90 → 100",
                    "Hiểu hội thoại ngắn", "Con tập trung tốt trong giờ nghe.", "Trao đổi với gia đình", "Phụ huynh");

            // Mỗi màu phải được VẼ: ô chú giải + thanh môn + ô tiêu chí (A), ô B, thanh san hô, thanh vàng cam.
            assertThat(countNear(pages, EXCELLENT)).as("màu mức A").isGreaterThan(300);
            assertThat(countNear(pages, GOOD)).as("màu mức B").isGreaterThan(300);
            assertThat(countNear(pages, APPRECIATION_BAR)).as("thanh nhận xét chung").isGreaterThan(500);
            assertThat(countNear(pages, FAMILY_BAR)).as("thanh trao đổi với gia đình").isGreaterThan(500);
        }
    }

    @Test
    @DisplayName("Màu mức sai dạng (có thể là chuỗi chèn CSS) bị bỏ qua, PDF vẫn dựng được")
    void malformedLevelColourIsIgnored() throws Exception {
        byte[] pdf = service.render(document(), data("red;}body{display:none"), "vi");
        try (PDDocument document = PDDocument.load(pdf)) {
            assertThat(new PDFTextStripper().getText(document)).contains("Hiểu hội thoại ngắn");
        }
    }
}
