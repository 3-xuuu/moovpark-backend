package com.moovpark.moovparkbackend.services.portal;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.SalesTerritoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Chốt chặn thật cho quyền xem/thao tác 1 investment — dùng chung bởi
 * {@code AdminInvestmentController} (mutation) và {@code AdminInvestmentQueryController} (đọc).
 * Xem PORTAL_SALES_TERRITORY_PLAN.md mục A4.
 *
 * WHY 1 hàm dùng chung thay vì lọc rải rác ở từng controller: lọc list mà quên
 * detail/comment/version là IDOR — sales nước A gõ thẳng ID hồ sơ nước B vẫn đọc được
 * nếu chỉ ẩn ở UI/list. Method-level check ở TỪNG endpoint nhận {id} mới là chốt chặn thật.
 */
@Component
@RequiredArgsConstructor
public class InvestmentAccessGuard {

    private final SalesTerritoryRepository territoryRepository;

    /**
     * @return true nếu user KHÔNG được xem/thao tác investment này.
     *   SYSTEM_ADMIN và SYSTEM_ACCOUNTANT (read-only, controller riêng gate rõ) luôn false.
     *   SYSTEM_SALES: được nếu là người phụ trách (assignedSalesId) HOẶC quốc gia hồ sơ
     *   nằm trong lãnh thổ của mình (sales thấy toàn bộ hồ sơ trong nước mình để liên hệ,
     *   không chỉ hồ sơ đã gán riêng).
     */
    public boolean forbidden(Investment investment, User user) {
        if (user == null) return true;
        if (user.getRoles().contains(UserRole.SYSTEM_ADMIN)) return false;
        if (user.getRoles().contains(UserRole.SYSTEM_ACCOUNTANT)) return false;
        if (!user.getRoles().contains(UserRole.SYSTEM_SALES)) return true;

        Long myId = Long.valueOf(user.getId());
        if (myId.equals(investment.getAssignedSalesId())) return false;

        String country = investment.getCountry();
        return country == null || !territoryRepository.existsByUserIdAndCountry(myId, country.toUpperCase());
    }

    /** Lọc danh sách cho list endpoint — SYSTEM_ADMIN/SYSTEM_ACCOUNTANT thấy hết. */
    public List<Investment> filterForUser(List<Investment> all, User user) {
        if (user == null) return List.of();
        if (user.getRoles().contains(UserRole.SYSTEM_ADMIN) || user.getRoles().contains(UserRole.SYSTEM_ACCOUNTANT)) {
            return all;
        }
        return all.stream().filter(inv -> !forbidden(inv, user)).toList();
    }
}
