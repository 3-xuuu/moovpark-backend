package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ai dùng được ví điểm (docs/WALLET_POINTS_PLAN.md §6 Q1): cờ gói {@code allow_points} VÀ root là
 * COMPLEX hoặc CENTER gói Hyper License (mở cho chuỗi trung tâm 2026-10-05).
 *
 * <p>WHY cần cả hai: cờ gói một mình mở luôn cho mọi loại cây dùng chung gói — luật loại cây nằm ở
 * {@link #supportsPoints}. Mọi chỗ hỏi "cây này có ví điểm không" đi qua lớp này, không hỏi thẳng
 * {@link PlanFeature#POINTS}.</p>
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
     * Root có ví điểm của caller: COMPLEX, hoặc CENTER gói Hyper License (chuỗi trung tâm nhiều chi nhánh,
     * quyết định 2026-10-05 — plan §6 Q1).
     *
     * @throws ForbiddenException caller không thuộc cây tenant nào, hoặc root không có ví điểm
     */
    @Transactional(readOnly = true)
    public Partner requirePointsRoot(CallerContext ctx) {
        if (!ctx.persona().isTenant()) {
            throw new ForbiddenException("The points wallet is managed by the complex's own accounts.");
        }
        Partner root = partnerRepository.findById(ctx.rootId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + ctx.rootId()));
        if (!supportsPoints(root)) {
            throw new ForbiddenException("The points wallet is only available for complexes and Hyper License centers.");
        }
        return root;
    }

    /**
     * Loại cây có ví điểm. WHY CENTER phải là Hyper License: chỉ chuỗi Hyper mới có nhiều chi nhánh bán sách,
     * đồng phục, sự kiện, căng tin; trung tâm gói nhỏ chỉ thu học phí.
     */
    public static boolean supportsPoints(Partner root) {
        return root.getType() == PartnerType.COMPLEX
                || (root.getType() == PartnerType.CENTER
                    && PlanType.fromDisplayName(root.getPlanName()) == PlanType.HYPER_LICENSE);
    }

    /**
     * Chi nhánh NHƯỢNG QUYỀN của chuỗi trung tâm không bán bằng điểm và không nhận nạp (plan §6 Q1b):
     * tiền khách nạp nằm ở trụ sở mà tiêu ở công ty khác — gần ví điện tử nhiều bên (NĐ 52/2024), chờ luật sư
     * (§2.4). Khu cho thuê của tổ hợp vẫn bán như cũ (mô hình khu ẩm thực, cùng một địa điểm).
     */
    public static boolean isExcludedSeller(Partner root, Partner seller) {
        return root.getType() == PartnerType.CENTER
                && seller.getParentId() != null
                && seller.getOperatedBy() == OperatedBy.THIRD_PARTY;
    }

    public void requireAllowedSeller(Partner root, Partner seller) {
        if (isExcludedSeller(root, seller)) {
            throw new BusinessException("POINT_FRANCHISE_NOT_SUPPORTED",
                    "Franchise branches do not sell or top up points yet.");
        }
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

    /**
     * Quầy của chi nhánh TRỰC THUỘC chuỗi trung tâm: lễ tân / kế toán ở đó nạp tại quầy và tìm khách để nạp.
     * WHY chỉ chuỗi trung tâm: không có quầy chung như tổ hợp, lễ tân ngồi ở chi nhánh và thu tiền nạp hộ
     * trụ sở (cùng công ty, chốt ca đối chiếu). Nhượng quyền: không (plan §6 Q1b). Tổ hợp giữ luật cũ — khu
     * không nạp, chỉ két quầy tổ hợp nhận tiền.
     */
    @Transactional(readOnly = true)
    public boolean isCenterBranchDesk(CallerContext ctx, Partner root) {
        if (root.getType() != PartnerType.CENTER
                || ctx.persona() != CallerContext.Persona.BRANCH_STAFF
                || (ctx.role() != StaffRole.RECEPTION && ctx.role() != StaffRole.ACCOUNTANT)) {
            return false;
        }
        return partnerRepository.findById(ctx.partnerId())
                .filter(branch -> root.getId().equals(branch.getParentId()))
                .filter(branch -> !isExcludedSeller(root, branch))
                .isPresent();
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
                && supportsPoints(root)
                && quotaValidator.isFeatureAllowed(PlanFeature.POINTS, root.getId());
    }
}
