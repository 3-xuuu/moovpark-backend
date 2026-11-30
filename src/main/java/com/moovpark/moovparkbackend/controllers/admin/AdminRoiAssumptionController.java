package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.PortalRoiAssumptionSet;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PortalRoiAssumptionRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Duyệt bộ giả định ROI của portal nhà đầu tư (UAT 10.5.3).
 *
 * <p>WHY cần: máy tính ROI chỉ coi kết quả là "đã được Finance duyệt" khi {@code approved_at} có giá trị, nhưng trước đây
 * không có đường nào đặt giá trị đó, nên nhà đầu tư luôn thấy "Assumption set vN is still awaiting Finance approval"
 * dù kế toán đã duyệt hồ sơ. Kế toán hệ thống (và admin) duyệt ở đây; không sửa nội dung giả định, chỉ xác nhận.</p>
 */
@RestController
@RequestMapping("/api/admin/roi-assumptions")
@RequiredArgsConstructor
@Tag(name = "Admin · ROI assumptions", description = "Duyệt bộ giả định ROI của portal")
public class AdminRoiAssumptionController {

    private static final String FINANCE = "hasAnyRole('SYSTEM_ADMIN','SYSTEM_ACCOUNTANT')";

    private final PortalRoiAssumptionRepository repository;

    /** Không trả {@code configJson}: màn duyệt chỉ cần nhận diện bộ giả định, nội dung đầy đủ nằm ở cấu hình. */
    public record AssumptionView(Long id, String productLine, String modelKey, String country, String currency,
                                 Integer version, boolean active, String approvedBy, LocalDateTime approvedAt,
                                 LocalDateTime createdAt) {
        static AssumptionView of(PortalRoiAssumptionSet a) {
            return new AssumptionView(a.getId(), a.getProductLine(), a.getModelKey(), a.getCountry(), a.getCurrency(),
                    a.getVersion(), a.isActive(), a.getApprovedBy(), a.getApprovedAt(), a.getCreatedAt());
        }
    }

    @Operation(summary = "[FINANCE] Các bộ giả định ROI đang dùng, kèm trạng thái duyệt")
    @PreAuthorize(FINANCE)
    @GetMapping
    @Transactional(readOnly = true)
    public List<AssumptionView> list() {
        return repository.findAll().stream()
                .filter(PortalRoiAssumptionSet::isActive)
                .sorted(Comparator.comparing(PortalRoiAssumptionSet::getProductLine)
                        .thenComparing(PortalRoiAssumptionSet::getModelKey)
                        .thenComparing(PortalRoiAssumptionSet::getCountry)
                        .thenComparing(Comparator.comparing(PortalRoiAssumptionSet::getVersion).reversed()))
                .map(AssumptionView::of)
                .toList();
    }

    @Operation(summary = "[FINANCE] Duyệt bộ giả định: từ đó portal bỏ cảnh báo 'chờ Finance duyệt'")
    @PreAuthorize(FINANCE)
    @PostMapping("/{id}/approve")
    @Transactional
    public ResponseEntity<AssumptionView> approve(@PathVariable Long id, @AuthenticationPrincipal User user) {
        PortalRoiAssumptionSet set = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bộ giả định " + id));
        // Duyệt lại không đổi người/ngày duyệt đầu tiên: giữ dấu vết đúng ai xác nhận lần đầu.
        if (set.getApprovedAt() == null) {
            String who = user.getEmail() != null && !user.getEmail().isBlank() ? user.getEmail() : user.getUsername();
            set.setApprovedBy(who.length() > 150 ? who.substring(0, 150) : who);
            set.setApprovedAt(LocalDateTime.now());
            repository.save(set);
        }
        return ResponseEntity.ok(AssumptionView.of(set));
    }
}
