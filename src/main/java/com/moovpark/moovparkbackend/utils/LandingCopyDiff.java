package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.models.TenantSetting;

import java.util.HashMap;
import java.util.Map;

/**
 * LandingCopyDiff — diff + ghi đè {@code TenantSetting.landingCopy}, dùng chung
 * giữa 2 đường ghi khác nhau: save live (PartnerServiceImpl.updateProfile) và
 * xuất bản draft (TenantServiceImpl.publishDraft).
 *
 * WHY tách ra khỏi PartnerServiceImpl (trước đây logic này inline)?
 *   → publishDraft() cần CHÍNH XÁC cùng semantics (blank=xoá, key ".icon" không
 *     tính "changed", dọn i18n cache mồ côi) nhưng 2 nguồn sourceLang/partnerId
 *     khác nhau (updateProfile lấy từ req hiện tại; publishDraft lấy từ context
 *     publish). Không tách sẽ phải chép lại y hệt 20 dòng — 2 bản dễ lệch khi
 *     1 bên được sửa mà quên bên kia.
 *
 * WHY method mutate `setting` in-place thay vì pure function trả record mới?
 *   → Caller cả 2 nơi đều đã có sẵn `setting` (managed entity trong transaction),
 *     Hibernate dirty-checking tự flush khi commit — mutate trực tiếp khớp pattern
 *     đã dùng xuyên suốt codebase (vd toBrandingTheme đọc field trực tiếp).
 *
 * WHY KHÔNG publish TranslatableContentSavedEvent ở đây?
 *   → Event cần entityId/sourceLang/partnerId của TenantSetting ĐÃ SAVE (id có
 *     thể chưa có nếu setting là entity mới) — caller biết rõ hơn khi nào an
 *     toàn để publish (sau save, trong @TransactionalEventListener AFTER_COMMIT
 *     context). Trộn side-effect publish vào 1 util tĩnh sẽ ẩn effect + khó test.
 */
public final class LandingCopyDiff {

    /**
     * Diff `incoming` với `setting.landingCopy` hiện tại, ghi đè trực tiếp lên
     * `setting` (landingCopy + dọn landingCopyI18n mồ côi).
     *
     * @return key THẬT SỰ thay đổi giá trị (loại key ".icon") — caller dùng để
     *         publish sự kiện dịch lại, KHÔNG bao gồm key chỉ bị xoá (blank).
     */
    public static Map<String, String> apply(TenantSetting setting, Map<String, String> incoming) {
        Map<String, String> current = setting.getLandingCopy() != null
                ? new HashMap<>(setting.getLandingCopy())
                : new HashMap<>();
        Map<String, String> changed = new HashMap<>();

        for (Map.Entry<String, String> e : incoming.entrySet()) {
            String key = e.getKey();
            String val = e.getValue();
            if (val == null || val.isBlank()) {
                current.remove(key); // xoá override
            } else if (!val.equals(current.get(key))) {
                current.put(key, val);
                // Key ".icon" = tên lucide (code token) — KHÔNG dịch, Azure sẽ phá token.
                if (!key.endsWith(".icon")) changed.put(key, val);
            }
        }

        setting.setLandingCopy(current);
        // Dọn i18n cache cho key đã bị xoá → không còn override mồ côi.
        if (setting.getLandingCopyI18n() != null) {
            Map<String, Map<String, String>> i18n = new HashMap<>(setting.getLandingCopyI18n());
            i18n.keySet().retainAll(current.keySet());
            setting.setLandingCopyI18n(i18n);
        }

        return changed;
    }

    private LandingCopyDiff() {}
}
