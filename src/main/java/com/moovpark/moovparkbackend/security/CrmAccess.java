package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;

/**
 * Ai được làm gì trong CRM, gom về một chỗ.
 *
 * <p>WHY: biểu thức {@code hasAnyRole(...)} từng được chép vào từng controller (liên hệ, chiến dịch, mẫu thư, bộ lọc,
 * nhập file, tài khoản marketing). Thêm một vai trò hay siết một quyền phải nhớ sửa cả sáu nơi, sót một nơi là lỗ hổng
 * im lặng. Các hằng {@code @PreAuthorize} và các hàm {@code can...} (dùng cho dữ liệu trả về web và kiểm tra trong
 * service) cùng nằm ở đây để không lệch nhau.</p>
 */
public final class CrmAccess {

    /** Mọi nhân viên CRM: admin, sales hệ thống, marketing hệ thống. */
    public static final String ALL_CRM = "hasAnyRole('SYSTEM_ADMIN','SYSTEM_SALES','SYSTEM_MARKETING')";
    public static final String MARKETING = "hasAnyRole('SYSTEM_ADMIN','SYSTEM_MARKETING')";
    public static final String SALES = "hasAnyRole('SYSTEM_ADMIN','SYSTEM_SALES')";
    public static final String ADMIN = "hasRole('SYSTEM_ADMIN')";

    private CrmAccess() {
    }

    public static boolean isCrmUser(User user) {
        return has(user, UserRole.SYSTEM_ADMIN) || has(user, UserRole.SYSTEM_SALES) || has(user, UserRole.SYSTEM_MARKETING);
    }

    /** Xem số liệu cả đội (báo cáo, kết quả chiến dịch của mọi người). Sales chỉ thấy phần của mình. */
    public static boolean canViewTeam(User user) {
        return has(user, UserRole.SYSTEM_ADMIN) || has(user, UserRole.SYSTEM_MARKETING);
    }

    /** Bấm "Hiện" để xem email/SĐT đầy đủ (có nhật ký và giới hạn mỗi ngày). */
    public static boolean canReveal(User user) {
        return isCrmUser(user);
    }

    /** Xuất file ĐẦY ĐỦ (không che email/SĐT). Chỉ admin; bản che thì mọi nhân viên CRM xuất được. */
    public static boolean canExport(User user) {
        return has(user, UserRole.SYSTEM_ADMIN);
    }

    /** Mở lại gửi chiến dịch sau khi cầu dao tạm dừng. */
    public static boolean canResume(User user) {
        return has(user, UserRole.SYSTEM_ADMIN);
    }

    /** Ghi nhận khách ĐÃ đồng ý nhận thư marketing: lời khẳng định pháp lý nên giữ hẹp. */
    public static boolean canGrantConsent(User user) {
        return has(user, UserRole.SYSTEM_ADMIN) || has(user, UserRole.SYSTEM_MARKETING);
    }

    /** Được làm người phụ trách khách hay người nhận việc: sales hoặc admin còn hoạt động. */
    public static boolean canOwn(User user) {
        return user.isEnabled() && (has(user, UserRole.SYSTEM_SALES) || has(user, UserRole.SYSTEM_ADMIN));
    }

    /** Phase 7a: marketing soạn chuỗi nhưng KHÔNG đăng ký khách; sales và admin đăng ký. */
    public static boolean canEnrollSequence(User user) {
        return has(user, UserRole.SYSTEM_ADMIN) || has(user, UserRole.SYSTEM_SALES);
    }

    private static boolean has(User user, UserRole role) {
        return user.getRoles() != null && user.getRoles().contains(role);
    }
}
