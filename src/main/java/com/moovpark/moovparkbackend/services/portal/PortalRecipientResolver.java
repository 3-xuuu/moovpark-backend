package com.moovpark.moovparkbackend.services.portal;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * SEAM duy nhất quyết định "mail admin của luồng portal đi tới đâu" — xem
 * PORTAL_NOTIFICATIONS_PLAN.md mục 3.3. Khi thêm vai trò SYSTEM_SALES (task riêng,
 * mục 6 kế hoạch) chỉ sửa hàm {@link #adminRecipients}, KHÔNG đụng 10 điểm publish
 * event hay listener.
 *
 * Thứ tự ưu tiên hôm nay:
 *   1. {@code Investment.assignedSalesId} → email user đó (cột đã có, role SYSTEM_SALES chưa có
 *      — thực tế luôn null cho tới khi task riêng gán được giá trị này).
 *   2. Property {@code app.portal.admin-notification-email} nếu cấu hình.
 *   3. Mọi user role SYSTEM_ADMIN.
 */
@Component
@RequiredArgsConstructor
public class PortalRecipientResolver {

    private final UserRepository userRepository;

    /** Email nội bộ nhận thông báo portal — property riêng cho luồng này (đặt tên
     *  cùng namespace {@code app.portal.*} như {@code app.portal.url} sẵn có). */
    @Value("${app.portal.admin-notification-email:}")
    private String configuredAdminEmail;

    public List<String> adminRecipients(Investment investment) {
        if (investment.getAssignedSalesId() != null) {
            return userRepository.findById(Math.toIntExact(investment.getAssignedSalesId()))
                    .map(User::getEmail)
                    .map(List::of)
                    .orElseGet(this::fallbackAdminRecipients);
        }
        return fallbackAdminRecipients();
    }

    private List<String> fallbackAdminRecipients() {
        if (configuredAdminEmail != null && !configuredAdminEmail.isBlank()) {
            return List.of(configuredAdminEmail.trim());
        }
        List<String> systemAdmins = userRepository.findByRole(UserRole.SYSTEM_ADMIN)
                .stream()
                .map(User::getEmail)
                .filter(email -> email != null && !email.isBlank())
                .toList();
        return systemAdmins;
    }

    public String investorRecipient(Investment investment) {
        return investment.getEmail();
    }
}
