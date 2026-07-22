package com.moovpark.moovparkbackend.services.portal;

import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.SalesTerritoryRepository;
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

    private final SalesTerritoryRepository territoryRepository;
    private final InvestmentRepository investmentRepository;

    /**
     * @return sales phụ trách nước đó (ít deal đang mở nhất), hoặc {@code null} nếu
     *         không có sales nào phủ nước này / country null — mail rơi về pool admin
     *         qua {@link PortalRecipientResolver}, không phải lỗi.
     */
    public Long assignFor(String country) {
        if (country == null || country.isBlank()) return null;

        List<Long> candidates = territoryRepository.findByCountry(country.toUpperCase())
                .stream()
                .map(t -> t.getUserId())
                .toList();
        if (candidates.isEmpty()) return null;

        return candidates.stream()
                .min(Comparator
                        .comparingLong((Long userId) -> investmentRepository.countByAssignedSalesIdAndPartnerIdIsNull(userId))
                        .thenComparing(Comparator.naturalOrder()))
                .orElse(null);
    }
}
