package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.dto.response.portal.SuccessManagerResponse;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.SuccessManager;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.SuccessManagerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Trang 10 kế hoạch portal — "Đối tác thành công". Không để ô trống khi chưa gán CSM
 * riêng: fallback về đội hỗ trợ chung, có nhãn isFallback để FE phân biệt.
 */
@RestController
@RequestMapping("/api/portal/success-manager")
@RequiredArgsConstructor
public class PortalSuccessManagerController {

    private final InvestmentRepository investmentRepository;
    private final SuccessManagerRepository successManagerRepository;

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

        if (investor.getSuccessManagerId() == null) {
            return ResponseEntity.ok(FALLBACK);
        }

        SuccessManager manager = successManagerRepository.findById(investor.getSuccessManagerId()).orElse(null);
        if (manager == null) {
            return ResponseEntity.ok(FALLBACK);
        }

        return ResponseEntity.ok(new SuccessManagerResponse(
                manager.getName(), manager.getEmail(), manager.getPhone(), manager.getAvatarUrl(),
                manager.getSlaResponseHours(), false
        ));
    }
}
