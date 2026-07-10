package com.moovpark.moovparkbackend.services;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Hạ tầng dùng chung cho mọi PDF render bằng OpenHTMLtoPDF.
 *
 * <p>WHY tồn tại: hai thứ dưới đây từng là bug thật, và cả hai đều <b>im lặng</b> —
 * PDF vẫn sinh ra, chỉ là chữ vỡ hoặc ảnh trắng. Trước đó mỗi PDF service tự chép
 * lại chúng, nên bản chép thứ ba sẽ là lần thứ ba đi tìm cùng một lỗi.</p>
 *
 * <p><b>XHTML strict:</b> renderer parse bằng XML parser → HTML gọi vào đây phải
 * well-formed (self-close thẻ rỗng, escape &amp; &lt; &gt;). Không hỗ trợ flexbox —
 * layout nhiều cột phải dùng {@code <table>}.</p>
 */
@Slf4j
@Component
public class PdfRenderSupport {

    /** Cùng base-dir với FileService — nguồn để dựng file: URI (xem resolveImageSrc). */
    @Value("${app.upload.base-dir:wwwroot}")
    private String uploadBaseDir;

    /**
     * HTML → PDF bytes. Bọc lỗi thành {@link IllegalStateException} để advice trả 500 chuẩn.
     *
     * @param what nhãn ngắn cho log ("report", "certificate"...) — chỉ dùng khi lỗi.
     * @param id   id của bản ghi đang render; null nếu không có (vd báo cáo theo tháng).
     */
    public byte[] toPdf(String html, String what, Integer id) {
        try (ByteArrayOutputStream os = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            registerFonts(builder);
            builder.withHtmlContent(html, null);
            builder.toStream(os);
            builder.run();
            return os.toByteArray();
        } catch (Exception e) {
            log.error("Failed to render {} PDF (id={})", what, id, e);
            throw new IllegalStateException("Could not render " + what + " PDF", e);
        }
    }

    /**
     * Nhúng font Unicode (DejaVu Sans).
     *
     * <p>WHY BẮT BUỘC: 14 font chuẩn của PDF (Helvetica...) chỉ có Latin-1 → ký tự
     * tiếng Việt ("ũ", "ầ"...) và dấu ✓ render thành ".notdef", hiện ra "#". Đây là
     * nguyên nhân "Vũ"→"V#" và checkbox ✓→"#".</p>
     *
     * <p>subset=true → chỉ nhúng glyph thực dùng → PDF nhẹ. Load từ classpath để chạy
     * được trong jar (Docker/Linux), không phụ thuộc font hệ điều hành.</p>
     */
    private void registerFonts(PdfRendererBuilder builder) {
        builder.useFont(() -> getClass().getResourceAsStream("/fonts/DejaVuSans.ttf"),
                "DejaVu Sans", 400, FontStyle.NORMAL, true);
        builder.useFont(() -> getClass().getResourceAsStream("/fonts/DejaVuSans-Bold.ttf"),
                "DejaVu Sans", 700, FontStyle.NORMAL, true);
    }

    /**
     * Đổi giá trị ảnh đã lưu thành {@code src} dùng được trong OpenHTMLtoPDF.
     *
     * <p>WHY: FileService trả PATH TƯƠNG ĐỐI ("/uploads/x.png"); {@link #toPdf} gọi
     * {@code withHtmlContent(html, null)} (không base URI) nên renderer không resolve
     * được path tương đối → ảnh trắng (bug "logo không hiện"). Ở đây:</p>
     * <ul>
     *   <li>http/https/file: → giữ nguyên (vd cloudinary).</li>
     *   <li>path tương đối → file: URI tuyệt đối trỏ thẳng vào đĩa (không qua HTTP,
     *       không cần token).</li>
     *   <li>file không tồn tại → null (bỏ qua ảnh, không làm vỡ cả PDF).</li>
     * </ul>
     */
    public String resolveImageSrc(String stored) {
        if (stored == null || stored.isBlank()) return null;
        String s = stored.trim();
        if (s.startsWith("http://") || s.startsWith("https://") || s.startsWith("file:")) {
            return s;
        }
        String rel = s.startsWith("/") ? s.substring(1) : s;
        try {
            Path p = Paths.get(uploadBaseDir, rel).toAbsolutePath().normalize();
            if (!Files.exists(p)) {
                log.warn("Image not found for PDF render: {}", p);
                return null;
            }
            return p.toUri().toString();
        } catch (Exception e) {
            log.warn("Cannot resolve image src [{}]: {}", stored, e.getMessage());
            return null;
        }
    }

    /** Escape cho XHTML well-formed. Mọi text người dùng phải đi qua đây. */
    public static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
