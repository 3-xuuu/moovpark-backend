package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmForm;
import com.moovpark.moovparkbackend.repositories.CrmFormRepository;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.crm.CrmFormTheme.Theme;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import java.util.Set;

/**
 * Lưu giao diện riêng của form và nhận ảnh logo, ảnh bìa.
 *
 * <p>WHY chỉ nhận URL thuộc kho công khai của hệ thống: logo và ảnh bìa hiện trên trang công khai và trong thư gửi khách.
 * Cho dán link ngoài tức là cho người soạn form nhúng ảnh tuỳ ý (ảnh theo dõi người xem, ảnh bị đổi nội dung về sau). Chỉ
 * nhận URL do chính {@link #upload} trả về thì ảnh đã qua kiểm tra loại tệp, chữ ký tệp và dung lượng.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmFormThemeService {

    public static final long MAX_LOGO_BYTES = 2L * 1024 * 1024;
    public static final long MAX_COVER_BYTES = 5L * 1024 * 1024;
    private static final int URL_MAX = 500;
    private static final int FOOTER_MAX = 1000;
    /** Chỉ định dạng mọi ứng dụng thư đều hiển thị: không SVG (có thể mang script), không HEIC, không video. */
    private static final Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp", "image/gif");

    public enum ImageKind { LOGO, COVER }

    /**
     * Cài đặt gửi lên. null = giữ nguyên; chuỗi rỗng = gỡ (đưa về mặc định MoovPark). Dùng chuỗi rỗng thay cho danh sách
     * {@code clear} vì mọi trường đều là chuỗi nên không có gì nhập nhằng.
     */
    public record ThemeInput(String logoUrl, String coverUrl, String accentColor, String backgroundColor, String footerText) {
    }

    private final CrmFormRepository forms;
    private final FileService fileService;
    private final CrmAuditService auditService;
    private final CrmFormConfig config;

    @Value("${app.gcs.public-base-url}")
    private String publicBaseUrl;

    @Transactional
    public Theme save(Integer formId, ThemeInput in, Integer actorUserId) {
        requireEnabled();
        CrmForm form = forms.findById(formId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy form " + formId));
        if (in.logoUrl() != null) form.setThemeLogoUrl(imageUrl(in.logoUrl(), "logo"));
        if (in.coverUrl() != null) form.setThemeCoverUrl(imageUrl(in.coverUrl(), "cover"));
        if (in.accentColor() != null) form.setThemeAccent(color(in.accentColor(), "accent"));
        if (in.backgroundColor() != null) form.setThemeBackground(color(in.backgroundColor(), "background"));
        if (in.footerText() != null) form.setThemeFooter(footer(in.footerText()));
        form.setUpdatedBy(actorUserId);
        forms.save(form);
        auditService.record(CrmAuditService.FORM_CHANGED, actorUserId, null, null, Map.of("formId", formId, "op", "THEME"));
        return CrmFormTheme.of(form);
    }

    /** Nhận một ảnh, trả URL công khai để web đưa vào {@link #save}. Không tự gắn vào form: người dùng còn có thể bỏ. */
    public String upload(Integer formId, ImageKind kind, MultipartFile file) {
        requireEnabled();
        if (!forms.existsById(formId)) throw new ResourceNotFoundException("Không tìm thấy form " + formId);
        if (file == null || file.isEmpty()) throw invalid("CRM_FORM_THEME_IMAGE_INVALID", "Chưa chọn ảnh");
        long max = kind == ImageKind.LOGO ? MAX_LOGO_BYTES : MAX_COVER_BYTES;
        if (file.getSize() > max) {
            throw invalid("CRM_FORM_THEME_IMAGE_TOO_LARGE", "Ảnh tối đa " + (max / 1024 / 1024) + " MB");
        }
        if (!IMAGE_TYPES.contains(file.getContentType())) {
            throw invalid("CRM_FORM_THEME_IMAGE_INVALID", "Chỉ nhận ảnh JPG, PNG, WebP hoặc GIF");
        }
        // saveImageFile kiểm lại chữ ký tệp (không tin Content-Type do trình duyệt khai).
        return fileService.saveImageFile(file, "crm-forms", max);
    }

    private void requireEnabled() {
        if (!config.enabled()) throw new ResourceNotFoundException("Tính năng form chưa bật");
    }

    private String imageUrl(String raw, String what) {
        String url = raw.trim();
        if (url.isEmpty()) return null;
        boolean ours = url.startsWith(publicBaseUrl + "/");
        if (!ours || url.length() > URL_MAX || url.chars().anyMatch(c -> c <= ' ' || c == '"' || c == '\'' || c == '<' || c == '>')) {
            throw invalid("CRM_FORM_THEME_IMAGE_INVALID", "Ảnh " + what + " phải là ảnh đã tải lên hệ thống");
        }
        return url;
    }

    private static String color(String raw, String what) {
        String c = raw.trim();
        if (c.isEmpty()) return null;
        if (!CrmFormTheme.isHex(c)) throw invalid("CRM_FORM_THEME_COLOR_INVALID", "Màu " + what + " phải dạng #RRGGBB");
        return CrmFormTheme.normalizeColor(c);
    }

    private static String footer(String raw) {
        String t = raw.strip();
        if (t.length() > FOOTER_MAX) throw invalid("CRM_FORM_THEME_FOOTER_TOO_LONG", "Chân trang tối đa " + FOOTER_MAX + " ký tự");
        return t.isEmpty() ? null : t;
    }

    private static BusinessException invalid(String code, String message) {
        return new BusinessException(code, message);
    }
}
