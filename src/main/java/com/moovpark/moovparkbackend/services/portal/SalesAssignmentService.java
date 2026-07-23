package com.moovpark.moovparkbackend.services.portal;

import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import lombok.RequiredArgsConstructor;

import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;

/**
 * Auto-gán sales phụ trách theo quốc gia lúc investor đăng ký — xem
 * PORTAL_SALES_TERRITORY_PLAN.md mục A3. Admin vẫn đè tay được sau
 * (PATCH /admin/investments/{id}/assigned-sales).
 */
@Service
@RequiredArgsConstructor
public class SalesAssignmentService {

    private static final String ROLE_SALES = "SYSTEM_SALES";
    private static final List<String> OPEN_STATUSES = List.of("SUBMITTED", "VERIFIED");

    private final StaffTerritoryRepository territoryRepository;
    private final InvestmentRepository investmentRepository;

    /**
     * @return sales phụ trách nước đó (ít deal đang mở nhất), hoặc {@code null} nếu
     *         không có sales nào phủ nước này / country null — mail rơi về pool admin
     *         qua {@link PortalRecipientResolver}, không phải lỗi.
     */
    public Long assignFor(String country) {
        if (country == null || country.isBlank()) return null;

        List<Long> candidates = territoryRepository.findByCountryAndRole(country.toUpperCase(), ROLE_SALES)
                .stream()
                .map(t -> t.getUserId())
                .toList();
        if (candidates.isEmpty()) return null;

        // WHY chỉ đếm SUBMITTED/VERIFIED (deal đang thực sự làm), không đếm DRAFT bỏ
        // hoang hay REJECTED: đếm cả 2 loại đó khiến sales từng ăn nhiều lead rác bị
        // coi là "đang bận" vĩnh viễn, lead mới dồn hết sang người kia — lệch dần
        // không ai nhận ra. Xem PORTAL_FLOW_HARDENING_PLAN.md mục P6.
        return candidates.stream()
                .min(Comparator
                        .comparingLong((Long userId) -> investmentRepository.countByAssignedSalesIdAndStatusIn(userId, OPEN_STATUSES))
                        .thenComparing(Comparator.naturalOrder()))
                .orElse(null);
    }
}
