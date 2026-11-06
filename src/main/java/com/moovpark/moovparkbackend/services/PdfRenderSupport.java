package com.moovpark.moovparkbackend.services;

import com.openhtmltopdf.bidi.support.ICUBidiReorderer;
import com.openhtmltopdf.bidi.support.ICUBidiSplitter;
import com.openhtmltopdf.bidi.support.ICUBreakers;
import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;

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
            registerBidiSupport(builder);
            builder.withHtmlContent(withFontFallback(html), null);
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
        registerScriptFonts(builder);
    }

    /** Font bổ sung cho chữ Thái và chữ Hán; chỉ được nạp khi PDF thực sự có ký tự thuộc hệ chữ đó. */
    private static final String[][] SCRIPT_FONTS = {
            {"Noto Sans Thai", "NotoSansThai"},
            {"Noto Sans SC", "NotoSansSC"},
    };

    /** Danh sách family chèn sau 'DejaVu Sans': renderer thử từng family theo từng ký tự. */
    private static final String FONT_STACK = "'DejaVu Sans','Noto Sans Thai','Noto Sans SC'";

    /**
     * Hệ chữ ngoài Latin. DejaVu Sans đã có Ả Rập (ICU lo ghép nét + chiều chữ ở {@link #registerBidiSupport}), nên chỉ
     * cần thêm Thái và Hán (bộ con GB2312, ~2,4 MB mỗi kiểu chữ — subset từ Noto Sans, giấy phép OFL, xem fonts/OFL.txt).
     */
    private void registerScriptFonts(PdfRendererBuilder builder) {
        for (String[] font : SCRIPT_FONTS) {
            builder.useFont(() -> getClass().getResourceAsStream("/fonts/" + font[1] + "-Regular.ttf"),
                    font[0], 400, FontStyle.NORMAL, true);
            builder.useFont(() -> getClass().getResourceAsStream("/fonts/" + font[1] + "-Bold.ttf"),
                    font[0], 700, FontStyle.NORMAL, true);
        }
    }

    /**
     * Bidi (chữ phải sang trái, trộn Latin + Ả Rập), ghép nét Ả Rập và ngắt dòng theo ICU. Chiều chữ của từng khối do
     * HTML quyết định bằng {@code dir="rtl"}. Spike 2026-10-14: Việt, Ả Rập, Hán, Thái đều đúng — không cần Chromium.
     */
    private void registerBidiSupport(PdfRendererBuilder builder) {
        builder.useUnicodeBidiSplitter(new ICUBidiSplitter.ICUBidiSplitterFactory());
        builder.useUnicodeBidiReorderer(new ICUBidiReorderer());
        builder.useUnicodeCharacterBreaker(new ICUBreakers.ICUCharacterBreaker(Locale.ENGLISH));
        builder.useUnicodeLineBreaker(new ICUBreakers.ICULineBreaker(Locale.ENGLISH));
    }

    /** Mọi PDF hiện khai 'DejaVu Sans' là family đầu: thêm family dự phòng cho Thái / Hán mà không sửa từng nơi gọi. */
    private static String withFontFallback(String html) {
        return html == null ? null : html.replace("'DejaVu Sans'", FONT_STACK);
    }

    /**
     * Đọc ảnh PNG đóng gói trong JAR thành data URI. PDF tự chứa nên render giống nhau ở mọi môi trường và không gọi
     * mạng. Trả null khi thiếu file để nơi gọi tự in chữ thay ảnh.
     */
    public static String classpathImageDataUri(String classpathPath) {
        try (java.io.InputStream in = PdfRenderSupport.class.getResourceAsStream(classpathPath)) {
            if (in == null) return null;
            return "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(in.readAllBytes());
        } catch (Exception e) {
            return null;
        }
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
