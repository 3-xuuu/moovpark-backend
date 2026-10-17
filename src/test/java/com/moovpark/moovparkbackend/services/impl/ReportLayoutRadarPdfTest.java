package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.assessment.LayoutDocument;
import com.moovpark.moovparkbackend.assessment.LayoutDocument.Block;
import com.moovpark.moovparkbackend.assessment.ReportSignature;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Khối RADAR của PDF học bạ phải có ẢNH radar thật (mạng nhện), không chỉ bảng số. Ảnh trống / mất là lỗi im lặng: PDF vẫn sinh ra,
 * chỉ còn bảng "Kỳ này / Đầu vào / Trung bình lớp" và một khoảng trắng bên trái (xem PdfRenderSupport).
 */
class ReportLayoutRadarPdfTest {

    private final ReportLayoutPdfService service = new ReportLayoutPdfService(new PdfRenderSupport(), new QRCodeServiceImpl());

    private static ReportLayoutData data() {
        List<Axis> axes = List.of(
                new Axis(Map.of("vi", "Nghe"), 0.85, 0.70, 0.75),
                new Axis(Map.of("vi", "Nói"), 0.90, 0.80, 0.70),
                new Axis(Map.of("vi", "Đọc"), 0.75, 0.70, 0.80),
                new Axis(Map.of("vi", "Viết"), 0.60, 0.50, 0.65));
        return new ReportLayoutData("Trung tâm", "Nguyễn An", "Lớp A", "Chương trình", "Cô Hoa", Map.of("vi", "Kỳ 1"), null, "Tốt",
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), LocalDate.of(2026, 10, 1),
                axes, List.of(), null, null, null, "PLACEMENT", List.of(), null, null, null, null, List.of());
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

            // Ảnh phải thật sự được VẼ: vùng giữa phía trên trang (nơi đặt biểu đồ, bảng số nằm bên dưới) có nhiều điểm không trắng.
            var page = new PDFRenderer(document).renderImageWithDPI(0, 72);
            int ink = 0;
            for (int y = (int) (page.getHeight() * 0.10); y < page.getHeight() * 0.38; y++) {
                for (int x = (int) (page.getWidth() * 0.25); x < page.getWidth() * 0.75; x++) {
                    if ((page.getRGB(x, y) & 0xFFFFFF) != 0xFFFFFF) ink++;
                }
            }
            assertThat(ink).as("vùng ảnh radar không được để trắng").isGreaterThan(400);
        }
    }

    @Test
    @DisplayName("Nhãn trục Việt / Thái / Hán / Ả Rập và nhãn quá dài đều không làm hỏng PDF; ảnh vẫn có")
    void labelsInAnyScriptStillRenderTheChart() throws Exception {
        List<Axis> axes = List.of(
                new Axis(Map.of("vi", "Nghe hiểu và phản xạ nhanh trong giao tiếp hằng ngày"), 0.85, 0.70, null),
                new Axis(Map.of("vi", "การพูด"), 0.90, 0.80, null),
                new Axis(Map.of("vi", "口语表达能力"), 0.75, 0.70, null),
                new Axis(Map.of("vi", "القراءة والفهم"), 0.60, 0.50, null),
                new Axis(Map.of("vi", "SPORTS DEVELOPMENT (PICKLEBALL)"), 0.55, 0.50, null),
                new Axis(Map.of("vi", "Viết"), 0.95, 0.50, null));
        ReportLayoutData data = new ReportLayoutData("Trung tâm", "Nguyễn An", "Lớp A", "Chương trình", "Cô Hoa", Map.of("vi", "Kỳ 1"), null, "Tốt",
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), LocalDate.of(2026, 10, 1),
                axes, List.of(), null, null, null, "PREVIOUS", List.of(), null, null, null, null, List.of());
        LayoutDocument doc = new LayoutDocument(null, null, new LayoutDocument.LocaleConfig("vi", null, null),
                List.of(new Block("RADAR", Map.of("vi", "Biểu đồ năng lực"), null, null, null)));
        byte[] pdf = service.render(doc, data, "vi");
        String dir = System.getenv("RADAR_PROBE_DIR");
        if (dir != null) {
            try (PDDocument d = PDDocument.load(pdf)) {
                ImageIO.write(new PDFRenderer(d).renderImageWithDPI(0, 110), "png", new File(dir, "radar-scripts.png"));
            }
        }
        try (PDDocument document = PDDocument.load(pdf)) {
            long images = 0;
            for (COSName name : document.getPage(0).getResources().getXObjectNames()) {
                if (document.getPage(0).getResources().getXObject(name) instanceof PDImageXObject) images++;
            }
            assertThat(images).isGreaterThanOrEqualTo(1);
        }
    }

    @Test
    @DisplayName("Bản phát hành in chuỗi xác nhận điện tử, revision, hash và QR")
    void publishedRevisionIncludesElectronicApprovalProof() {
        ReportLayoutData base = data();
        String hash = "a".repeat(64);
        ReportLayoutData signed = new ReportLayoutData(base.centerName(), base.studentName(), base.className(),
                base.programName(), base.teacherName(), base.periodName(), base.level(), base.comment(), base.items(),
                base.classifications(), base.customFields(), base.strengths(), base.improvements(), base.nextSteps(),
                base.releasedOn(), base.radar(), base.progress(), base.attendance(), base.classSize(), base.rank(),
                base.radarPreviousKind(),
                List.of(new ReportSignature(7, "Cô Hoa", "TEACHER", "SUBMIT", 0,
                        LocalDateTime.of(2026, 10, 1, 9, 30), null)),
                4, hash, "12345678-1234-1234-1234-123456789012", null, List.of());
        LayoutDocument doc = new LayoutDocument(null, null, new LayoutDocument.LocaleConfig("vi", null, null), List.of());

        String html = service.html(doc, signed, "vi");

        assertThat(html).contains("Cô Hoa", "Phiên bản", " 4<br/>", hash, "Quét để xác minh", "data:image/png;base64,");
    }

    @Test
    @DisplayName("Ô ký nhận nét ký tay + dấu ký điện tử; ô không tiêu đề là ô người duyệt; phụ huynh để trống")
    void signatureBoxesShowHandwrittenInkAndStamp() throws Exception {
        ReportLayoutData base = data();
        String ink = new com.moovpark.moovparkbackend.assessment.SignatureInk(300, 120,
                List.of(List.of(new double[]{10, 90}, new double[]{80, 20}, new double[]{150, 100}))).toPngDataUri();
        var at = LocalDateTime.of(2026, 10, 17, 9, 33);
        ReportLayoutData signed = new ReportLayoutData(base.centerName(), base.studentName(), base.className(),
                base.programName(), base.teacherName(), base.periodName(), base.level(), base.comment(), base.items(),
                base.classifications(), base.customFields(), base.strengths(), base.improvements(), base.nextSteps(),
                base.releasedOn(), base.radar(), base.progress(), base.attendance(), base.classSize(), base.rank(),
                base.radarPreviousKind(),
                List.of(new ReportSignature(7, "Cô Hoa", "TEACHER", "SUBMIT", 0, at, ink),
                        new ReportSignature(8, "Thầy Giám Đốc", "OWNER", "APPROVE", 1, at.plusHours(1), ink)),
                1, null, null, null, List.of());
        var teacher = new LayoutDocument.Signer(java.util.Map.of("vi", "Giáo viên"), null);
        var untitled = new LayoutDocument.Signer(null, null);
        var parent = new LayoutDocument.Signer(java.util.Map.of("vi", "Phụ huynh"), null);
        LayoutDocument doc = new LayoutDocument(null, null, new LayoutDocument.LocaleConfig("vi", null, null),
                List.of(new LayoutDocument.Block("SIGNATURES", null, null, List.of(teacher, untitled, parent), null)));

        String html = service.html(doc, signed, "vi");

        assertThat(html).contains("Cô Hoa", "Thầy Giám Đốc", "Học vụ / Giám đốc", "Đã ký điện tử", "sig-ink");
        assertThat(html.split("sig-ink\" src").length - 1).as("teacher + approver boxes carry ink, parent does not").isEqualTo(2);
        assertThat(service.render(doc, signed, "vi")).isNotEmpty();
    }
}
