package com.moovpark.moovparkbackend.services.portal;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.StaffTerritory;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Chốt chặn thật cho quyền xem/thao tác 1 investment — dùng chung bởi
 * {@code AdminInvestmentController} (mutation), {@code AdminInvestmentQueryController} (đọc)
 * và {@code AdminInvestmentFinanceController} (nghiệp vụ kế toán).
 * Xem PORTAL_FLOW_HARDENING_PLAN.md mục P2.
 *
 * WHY 1 hàm dùng chung thay vì lọc rải rác ở từng controller: lọc list mà quên
 * detail/comment/version/payment là IDOR — sales/kế toán nước A gõ thẳng ID hồ sơ
 * nước B vẫn đọc/ghi được nếu chỉ ẩn ở UI/list. Method-level check ở TỪNG endpoint
 * nhận {id} mới là chốt chặn thật.
 */
@Component
@RequiredArgsConstructor
public class InvestmentAccessGuard {

    private final StaffTerritoryRepository territoryRepository;

    /**
     * @return true nếu user KHÔNG được xem/thao tác investment này.
     *   SYSTEM_ADMIN luôn false (thấy hết).
     *   SYSTEM_SALES / SYSTEM_ACCOUNTANT: được nếu là người phụ trách (assignedSalesId,
     *   chỉ áp dụng cho sales) HOẶC quốc gia hồ sơ nằm trong lãnh thổ của mình theo
     *   ĐÚNG role đó (staff_territories.role) — kế toán VN không tự nhiên thấy hồ sơ TH
     *   chỉ vì có sales TH phụ trách.
     */
    public boolean forbidden(Investment investment, User user) {
        if (user == null) return true;
        if (user.getRoles().contains(UserRole.SYSTEM_ADMIN)) return false;

        boolean isSales = user.getRoles().contains(UserRole.SYSTEM_SALES);
        boolean isAccountant = user.getRoles().contains(UserRole.SYSTEM_ACCOUNTANT);
        if (!isSales && !isAccountant) return true;

        Long myId = Long.valueOf(user.getId());
        String country = investment.getCountry();

        if (isSales) {
            if (myId.equals(investment.getAssignedSalesId())) return false;
            if (country != null && territoryRepository.existsByUserIdAndCountryAndRole(
                    myId, country.toUpperCase(), UserRole.SYSTEM_SALES.name())) return false;
        }
        if (isAccountant) {
            if (country != null && territoryRepository.existsByUserIdAndCountryAndRole(
                    myId, country.toUpperCase(), UserRole.SYSTEM_ACCOUNTANT.name())) return false;
        }
        return true;
    }

    /** Lọc danh sách cho list endpoint — SYSTEM_ADMIN thấy hết, còn lại lọc qua {@link #forbidden}. */
    public List<Investment> filterForUser(List<Investment> all, User user) {
        if (user == null) return List.of();
        if (user.getRoles().contains(UserRole.SYSTEM_ADMIN)) return all;
        boolean isSales = user.getRoles().contains(UserRole.SYSTEM_SALES);
        boolean isAccountant = user.getRoles().contains(UserRole.SYSTEM_ACCOUNTANT);
        if (!isSales && !isAccountant) return List.of();

        // Cùng luật với forbidden(), nhưng nạp lãnh thổ của user 1 lần
        // (trước: 1–2 câu exists cho MỖI investment).
        Long myId = Long.valueOf(user.getId());
        Set<String> salesCountries = isSales ? countriesOf(myId, UserRole.SYSTEM_SALES) : Set.of();
        Set<String> accountantCountries = isAccountant ? countriesOf(myId, UserRole.SYSTEM_ACCOUNTANT) : Set.of();
        return all.stream().filter(inv -> {
            if (isSales && myId.equals(inv.getAssignedSalesId())) return true;
            String country = inv.getCountry();
            if (country == null) return false;
            String upper = country.toUpperCase();
            return salesCountries.contains(upper) || accountantCountries.contains(upper);
        }).toList();
    }

    private Set<String> countriesOf(Long userId, UserRole role) {
        return territoryRepository.findByUserIdAndRole(userId, role.name()).stream()
                .map(StaffTerritory::getCountry).collect(Collectors.toSet());
    }
}
