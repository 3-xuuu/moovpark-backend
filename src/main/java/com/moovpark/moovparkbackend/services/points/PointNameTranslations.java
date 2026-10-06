package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Dịch tự động tên của ví điểm (docs/WALLET_POINTS_PLAN.md §7.16): đơn vị điểm, gói nạp, món, chiến dịch.
 *
 * <p>Lưu xong thì bắn {@link TranslatableContentSavedEvent} — {@code TranslationListener} dịch sau khi commit, ghi cột
 * {@code *_i18n}, tạo hàng duyệt bản dịch; "Dịch bổ sung" quét lại qua {@code DatabaseTenantTranslationCatalog}. Ngôn ngữ
 * nguồn / đích theo cài đặt ngôn ngữ của root (listener tự tra).</p>
 */
@Component
@RequiredArgsConstructor
public class PointNameTranslations {

    public static final String PROGRAM = "point_program";
    public static final String PACKAGE = "point_topup_package";
    public static final String CATALOG_ITEM = "point_catalog_item";
    public static final String CAMPAIGN = "point_topup_campaign";

    private final ApplicationEventPublisher eventPublisher;

    /** Gọi SAU khi lưu (cần id). Tên rỗng: listener dọn bản dịch cũ. */
    public void saved(String entityType, Integer id, String field, String text, Integer rootId) {
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(entityType, id, field, text, null, rootId));
    }

    /** Tên theo ngôn ngữ app; thiếu bản dịch thì về tên gốc. {@code lang} null = tên gốc. */
    public static String pick(Map<String, String> i18n, String source, String lang) {
        if (lang == null) return source;
        String hit = i18n != null ? i18n.get(lang) : null;
        return hit != null && !hit.isBlank() && source != null && !source.isBlank() ? hit : source;
    }

    /** {@code ?lang=} của app → mã hỗ trợ, hoặc {@code null} khi app không gửi (giữ tên gốc như trước). */
    public static String lang(String raw) {
        return raw == null || raw.isBlank() ? null : LocalizationHelper.resolveLangCode(raw);
    }
}
