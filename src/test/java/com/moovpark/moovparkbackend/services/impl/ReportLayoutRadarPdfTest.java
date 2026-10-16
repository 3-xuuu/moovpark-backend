package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.assessment.LayoutDocument;
import com.moovpark.moovparkbackend.assessment.LayoutDocument.Block;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import com.moovpark.moovparkbackend.services.ReportLayoutData;
import com.moovpark.moovparkbackend.services.ReportLayoutData.Axis;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.File;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Khối RADAR của PDF học bạ phải có ẢNH radar thật (mạng nhện), không chỉ bảng số. Ảnh trống / mất là lỗi im lặng: PDF vẫn sinh ra,
 * chỉ còn bảng "Kỳ này / Đầu vào / Trung bình lớp" và một khoảng trắng bên trái (xem PdfRenderSupport).
 */
class ReportLayoutRadarPdfTest {

    private final ReportLayoutPdfService service = new ReportLayoutPdfService(new PdfRenderSupport());

    private static ReportLayoutData data() {
        List<Axis> axes = List.of(
                new Axis(Map.of("vi", "Nghe"), 0.85, 0.70, 0.75),
                new Axis(Map.of("vi", "Nói"), 0.90, 0.80, 0.70),
                new Axis(Map.of("vi", "Đọc"), 0.75, 0.70, 0.80),
                new Axis(Map.of("vi", "Viết"), 0.60, 0.50, 0.65));
        return new ReportLayoutData("Trung tâm", "Nguyễn An", "Lớp A", "Chương trình", "Cô Hoa", Map.of("vi", "Kỳ 1"), null, "Tốt",
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), LocalDate.of(2026, 10, 1),
                axes, List.of(), null, null, null, "PLACEMENT");
    }

    @Test
    @DisplayName("Khối RADAR nhúng ảnh radar vào PDF và ảnh có nội dung (không trắng)")
    void radarBlockEmbedsARealChartImage() throws Exception {
        LayoutDocument doc = new LayoutDocument(null, null, new LayoutDocument.LocaleConfig("vi", null, null),
                List.of(new Block("RADAR", Map.of("vi", "Biểu đồ năng lực"), null, null, null)));
        byte[] pdf = service.render(doc, data(), "vi");
        String dir = System.getenv("RADAR_PROBE_DIR");   // tuỳ chọn: ghi PDF / ảnh trang ra để xem bằng mắt
        if (dir != null) {
            java.nio.file.Files.write(java.nio.file.Path.of(dir, "radar.pdf"), pdf);
            try (PDDocument d = PDDocument.load(pdf)) {
                ImageIO.write(new PDFRenderer(d).renderImageWithDPI(0, 90), "png", new File(dir, "radar-page.png"));
            }
        }

        try (PDDocument document = PDDocument.load(pdf)) {
            int images = 0;
            for (COSName name : document.getPage(0).getResources().getXObjectNames()) {
                if (document.getPage(0).getResources().getXObject(name) instanceof PDImageXObject image) {
                    images++;
                    assertThat(image.getWidth()).isGreaterThanOrEqualTo(100);
                }
            }
            assertThat(images).as("ảnh radar phải nằm trong PDF").isGreaterThanOrEqualTo(1);

            // Ảnh phải thật sự được VẼ: nửa trái của trang (nơi đặt ảnh, bảng chú giải nằm bên phải) có nhiều điểm không trắng.
            var page = new PDFRenderer(document).renderImageWithDPI(0, 72);
            int ink = 0;
            for (int y = 0; y < page.getHeight() / 2; y++) {
                for (int x = 0; x < page.getWidth() / 3; x++) {
                    if ((page.getRGB(x, y) & 0xFFFFFF) != 0xFFFFFF) ink++;
                }
            }
            assertThat(ink).as("vùng ảnh radar không được để trắng").isGreaterThan(400);
        }
    }
}
