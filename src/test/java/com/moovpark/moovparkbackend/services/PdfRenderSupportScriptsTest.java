package com.moovpark.moovparkbackend.services;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** H3 spike (docs/HOC_BA_DIEN_TU_PLAN.md §8): PDF phải đủ Việt, Ả Rập (RTL), Hán, Thái mà không cần Chromium. */
class PdfRenderSupportScriptsTest {

    private final PdfRenderSupport pdf = new PdfRenderSupport();

    private static String page(String body) {
        return "<html xmlns=\"http://www.w3.org/1999/xhtml\"><head><meta charset=\"utf-8\"/>"
                + "<style>body{font-family:'DejaVu Sans',Arial,sans-serif;font-size:12pt}</style></head><body>"
                + body + "</body></html>";
    }

    private static List<String> fontNames(byte[] bytes) throws Exception {
        List<String> names = new ArrayList<>();
        try (PDDocument doc = PDDocument.load(bytes)) {
            for (var name : doc.getPage(0).getResources().getFontNames()) {
                PDFont font = doc.getPage(0).getResources().getFont(name);
                names.add(font.getName());
            }
        }
        return names;
    }

    private static String text(byte[] bytes) throws Exception {
        try (PDDocument doc = PDDocument.load(bytes)) {
            return new PDFTextStripper().getText(doc);
        }
    }

    @Test
    @DisplayName("Chỉ Latin / Việt: không nạp font Thái, Hán")
    void vietnameseUsesOnlyDejaVu() throws Exception {
        byte[] bytes = pdf.toPdf(page("<p>Học bạ điện tử — Nguyễn Thị Ánh Tuyết</p>"), "test", null);

        assertThat(fontNames(bytes)).allMatch(n -> n.contains("DejaVu"));
        assertThat(text(bytes)).contains("Nguyễn Thị Ánh Tuyết");
    }

    @Test
    @DisplayName("Hán và Thái rơi về font Noto; chữ trích ra đúng")
    void chineseAndThaiFallBackToNoto() throws Exception {
        byte[] bytes = pdf.toPdf(page("<p>学生成绩册：张伟，英语 95 分。</p><p>สมุดรายงานผลการเรียน นายสมชาย</p>"), "test", null);

        assertThat(fontNames(bytes)).anyMatch(n -> n.contains("NotoSansSC"));
        assertThat(fontNames(bytes)).anyMatch(n -> n.contains("NotoSansThai"));
        assertThat(text(bytes)).contains("学生成绩册").contains("สมุดรายงานผลการเรียน");
    }

    @Test
    @DisplayName("Ả Rập dir=rtl: sinh PDF, có chữ Ả Rập trong văn bản trích ra")
    void arabicRendersRightToLeft() throws Exception {
        byte[] bytes = pdf.toPdf(page("<p dir=\"rtl\">الطالب: John Smith — النتيجة: A+ (95)</p>"), "test", null);

        assertThat(bytes).isNotEmpty();
        assertThat(text(bytes)).contains("John Smith").containsPattern("[\u0600-\u06FF\uFB50-\uFEFF]");
    }
}
