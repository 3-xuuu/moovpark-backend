package com.moovpark.moovparkbackend.utils;

import java.util.Set;

/**
 * Danh sách template hợp lệ cho {@code TenantSetting.templateKey} — dùng chung giữa
 * validate ghi (PartnerServiceImpl) và resolve đọc (TenantServiceImpl).
 *
 * WHY 1 nguồn duy nhất thay vì Set.of() lặp lại ở 2 nơi?
 *   → Thêm template mới chỉ sửa đúng 1 dòng ở đây. Lệch danh sách giữa validate và
 *     resolve là lỗi im lặng (ghi được giá trị mà render không nhận, hoặc ngược lại).
 */
public final class TenantTemplateKeys {

    public static final Set<String> VALID = Set.of("STANDARD", "FLAGSHIP", "RESORT", "CENTER", "PLAYFUL");

    public static boolean isValid(String key) {
        return key != null && VALID.contains(key.toUpperCase());
    }

    private TenantTemplateKeys() {}
}
