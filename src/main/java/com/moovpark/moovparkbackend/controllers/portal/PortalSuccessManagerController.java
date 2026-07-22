package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.dto.response.portal.SuccessManagerResponse;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.SuccessManager;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.SuccessManagerRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Trang 10 kế hoạch portal — "Đối tác thành công". Không để ô trống khi chưa gán ai
 * riêng: fallback về đội hỗ trợ chung, có nhãn isFallback để FE phân biệt.
 *
 * GỘP CSM VÀO SALES (mục B kế hoạch PORTAL_SALES_TERRITORY_PLAN.md): SuccessManager
 * chỉ là danh thiếp, không có tài khoản đăng nhập → trùng vai với sales phụ trách.
 * Thứ tự resolve: assignedSalesId (đường chính từ nay) → successManagerId (chỉ để
 * hồ sơ cũ không mất danh thiếp) → FALLBACK đội hỗ trợ chung.
 */
@RestController
@RequestMapping("/api/portal/success-manager")
@RequiredArgsConstructor
public class PortalSuccessManagerController {

    private final InvestmentRepository investmentRepository;
    private final SuccessManagerRepository successManagerRepository;
    private final UserRepository userRepository;

    @Value("${app.portal.sales-sla-hours:24}")
    private int salesSlaHours;

    private static final SuccessManagerResponse FALLBACK = new SuccessManagerResponse(
            "Moov Partner Success Team",
            "contact@moovpark.com",
            "+84-91-5014-120",
            null,
            24,
            true
    );

    @GetMapping
    public ResponseEntity<SuccessManagerResponse> get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Investment investor = investmentRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("Investor not found"));

        if (investor.getAssignedSalesId() != null) {
            User sales = userRepository.findById(Math.toIntExact(investor.getAssignedSalesId())).orElse(null);
            if (sales != null) {
                return ResponseEntity.ok(new SuccessManagerResponse(
                        sales.getFullName() != null ? sales.getFullName() : sales.getEmail(),
                        sales.getEmail(), sales.getPhoneNumber(), null,
                        salesSlaHours, false
                ));
            }
        }

        if (investor.getSuccessManagerId() != null) {
            SuccessManager manager = successManagerRepository.findById(investor.getSuccessManagerId()).orElse(null);
            if (manager != null) {
                return ResponseEntity.ok(new SuccessManagerResponse(
                        manager.getName(), manager.getEmail(), manager.getPhone(), manager.getAvatarUrl(),
                        manager.getSlaResponseHours(), false
                ));
            }
        }

        return ResponseEntity.ok(FALLBACK);
    }
}
