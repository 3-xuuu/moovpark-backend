package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.models.enums.PartnerType;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Danh sách template hợp lệ cho {@code TenantSetting.templateKey} — dùng chung giữa
 * validate ghi (PartnerServiceImpl) và resolve đọc (TenantServiceImpl).
 *
 * WHY 1 nguồn duy nhất thay vì Set.of() lặp lại ở 2 nơi?
 *   → Thêm template mới chỉ sửa đúng 1 dòng ở đây. Lệch danh sách giữa validate và
 *     resolve là lỗi im lặng (ghi được giá trị mà render không nhận, hoặc ngược lại).
 */
public final class TenantTemplateKeys {

    /**
     * Mẫu được phép theo loại tài khoản: tổ hợp chỉ dùng mẫu tổ hợp, trung tâm chỉ dùng mẫu trung tâm.
     *
     * WHY chia theo loại ở đây chứ không ở từng nơi gọi? Có hai đường ghi (cập nhật hồ sơ, lưu nháp)
     * và hai đường đọc (trang live, xem trước). Mỗi nơi tự chia là sẽ có nơi quên.
     */
    private static final Map<PartnerType, Set<String>> BY_TYPE = Map.of(
            PartnerType.COMPLEX, Set.of("STANDARD", "RESORT", "FLAGSHIP"),
            PartnerType.CENTER, Set.of("CENTER", "PLAYFUL"));

    public static final Set<String> VALID = BY_TYPE.values().stream()
            .flatMap(Set::stream)
            .collect(Collectors.toUnmodifiableSet());

    public static boolean isValid(String key) {
        return key != null && VALID.contains(key.toUpperCase());
    }

    /**
     * Mẫu có dùng được cho loại tài khoản này không. Loại không có website riêng (PARTNER) hoặc
     * chưa có loại thì chỉ kiểm tra tên mẫu, vì không trang công khai nào render theo giá trị đó.
     */
    public static boolean isValidFor(PartnerType type, String key) {
        if (!isValid(key)) return false;
        Set<String> allowed = type != null ? BY_TYPE.get(type) : null;
        return allowed == null || allowed.contains(key.toUpperCase());
    }

    private TenantTemplateKeys() {}
}
