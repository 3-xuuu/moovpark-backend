package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.dto.response.portal.TimelineMilestoneResponse;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentTimelineMilestone;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentTimelineMilestoneRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Gantt timeline (mục 8, kế hoạch portal) — CHỈ nhánh MoovPark Center Licensing (park vật lý
 * mới có mốc khảo sát mặt bằng/thi công; nhánh Franchise không có).
 */
@RestController
@RequestMapping("/api/portal/timeline")
@RequiredArgsConstructor
public class PortalTimelineController {

    private final InvestmentRepository investmentRepository;
    private final InvestmentTimelineMilestoneRepository milestoneRepository;

    private static final String[] MILESTONE_KEYS = {
            "site_survey", "design_3d", "construction", "tech_installation", "grand_opening"
    };
    /** Khoảng cách giữa các mốc mặc định khi auto-seed lần đầu — quản trị viên chỉnh tay sau. */
    private static final int MONTHS_PER_MILESTONE = 3;

    private Investment getCurrentInvestor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth.getName();
        return investmentRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Investor not found"));
    }

    @GetMapping
    public ResponseEntity<?> getTimeline() {
        Investment investor = getCurrentInvestor();
        if (!"MOOVPARK_LICENSING".equals(investor.getProductLine())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        List<InvestmentTimelineMilestone> milestones =
                milestoneRepository.findByInvestmentIdOrderBySortOrder(investor.getId());

        if (milestones.isEmpty()) {
            milestones = seedDefaultMilestones(investor.getId());
        }

        List<TimelineMilestoneResponse> response = milestones.stream()
                .map(m -> new TimelineMilestoneResponse(
                        m.getMilestoneKey(), m.getSortOrder(), m.getPlannedStart(), m.getPlannedEnd(), m.getStatus()))
                .toList();

        return ResponseEntity.ok(response);
    }

    private List<InvestmentTimelineMilestone> seedDefaultMilestones(Integer investmentId) {
        LocalDate cursor = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        List<InvestmentTimelineMilestone> created = new ArrayList<>(MILESTONE_KEYS.length);

        for (int i = 0; i < MILESTONE_KEYS.length; i++) {
            LocalDate start = cursor;
            LocalDate end = cursor.plusMonths(MONTHS_PER_MILESTONE);
            created.add(InvestmentTimelineMilestone.builder()
                    .investmentId(investmentId)
                    .milestoneKey(MILESTONE_KEYS[i])
                    .sortOrder(i + 1)
                    .plannedStart(start)
                    .plannedEnd(end)
                    .status(i == 0 ? "IN_PROGRESS" : "PENDING")
                    .createdAt(now)
                    .updatedAt(now)
                    .build());
            cursor = end;
        }

        return milestoneRepository.saveAll(created);
    }
}
