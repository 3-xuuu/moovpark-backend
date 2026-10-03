package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ai dùng được ví điểm (docs/WALLET_POINTS_PLAN.md §6 Q1): cờ gói {@code allow_points} VÀ root là
 * COMPLEX.
 *
 * <p>WHY cần cả hai: COMPLEX và CENTER Hyper cùng gói HYPER_LICENSING, nên cờ gói một mình mở luôn
 * cho trụ sở CENTER — nơi không có quầy hàng nào. Mọi chỗ hỏi "tổ hợp này có ví điểm không" đi qua
 * lớp này, không hỏi thẳng {@link PlanFeature#POINTS}.</p>
 *
 * <p>Đọc cấu hình chỉ cần root là COMPLEX; ghi mới cần thêm cờ gói — cùng cách bảng lương gate
 * thao tác ghi, để tổ hợp bị tắt cờ vẫn xem lại được cấu hình cũ.</p>
 */
@Component
@RequiredArgsConstructor
public class PointsAccessGuard {

    private final PartnerRepository partnerRepository;
    private final PlanQuotaValidator quotaValidator;

    /**
     * Root COMPLEX của caller.
     *
     * @throws ForbiddenException caller không thuộc cây tenant nào, hoặc root không phải COMPLEX
     */
    @Transactional(readOnly = true)
    public Partner requireComplexRoot(CallerContext ctx) {
        if (!ctx.persona().isTenant()) {
            throw new ForbiddenException("The points wallet is managed by the complex's own accounts.");
        }
        Partner root = partnerRepository.findById(ctx.rootId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + ctx.rootId()));
        if (root.getType() != PartnerType.COMPLEX) {
            throw new ForbiddenException("The points wallet is only available for complexes.");
        }
        return root;
    }

    /** Thao tác ghi: thêm điều kiện gói. Ném {@code BusinessException} (400) như mọi cờ gói khác. */
    public void assertPlanAllows(Integer rootId) {
        quotaValidator.assertFeatureAllowed(PlanFeature.POINTS, rootId);
    }

    /** Chỉ chủ tổ hợp: cài đặt chương trình điểm, gói nạp (plan §5.2). */
    public void requireRootOwner(CallerContext ctx) {
        if (!ctx.isRootOwner()) {
            throw new ForbiddenException("Only the complex owner can change the points program.");
        }
    }

    /** Cho {@code /subscription/plan-usage}: FE hiện menu ví điểm theo đúng một cờ này. */
    @Transactional(readOnly = true)
    public boolean isAvailable(Integer partnerId) {
        Partner node = partnerRepository.findById(partnerId).orElse(null);
        if (node == null) return false;
        Partner root = node.getParentId() == null
                ? node
                : partnerRepository.findById(node.getParentId()).orElse(null);
        return root != null
                && root.getType() == PartnerType.COMPLEX
                && quotaValidator.isFeatureAllowed(PlanFeature.POINTS, root.getId());
    }
}
