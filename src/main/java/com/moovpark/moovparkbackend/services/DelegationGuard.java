package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * DelegationGuard — chốt chặn nghiệp vụ cho branch delegation (Phase 2).
 *
 * <p>WHY tách component riêng (giống PartnerScopeResolver/PlanQuotaValidator):
 * nhiều service (staff giờ, moovpass/cert/report sau) đều cần CÙNG quy luật
 * "chi nhánh con chỉ được tự quản nếu ROOT đã uỷ quyền". Tập trung 1 chỗ tránh
 * divergence + 1 dòng gọi ở mỗi service.</p>
 *
 * <p>WHY enforce ở service layer (không phải SecurityConfig): route
 * {@code /api/partners/{id}/staff} rơi vào {@code anyRequest().authenticated()}
 * nên PARTNER role gọi được — authorization tinh (có quyền capability không) là
 * nghiệp vụ, KHÔNG tin client. FE ẩn menu chỉ là UX.</p>
 */
@Component
@RequiredArgsConstructor
public class DelegationGuard {

    private final PartnerRepository partnerRepository;

    /**
     * Đảm bảo {@code callerPartnerId} được phép dùng {@code capability}.
     *
     * <ul>
     *   <li>ROOT (Center/Complex, parentId == null) → luôn cho phép (no-op).</li>
     *   <li>Chi nhánh con → chỉ cho phép nếu capability nằm trong
     *       {@code delegatedCapabilities} mà root đã bật.</li>
     * </ul>
     *
     * @throws BusinessException (403 qua advice) nếu chi nhánh chưa được uỷ quyền.
     */
    public void assertDelegated(Integer callerPartnerId, DelegatedCapability capability) {
        Partner caller = partnerRepository.findById(callerPartnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + callerPartnerId));

        // Root: full quyền, delegation không áp dụng.
        if (caller.getParentId() == null || caller.isCenter() || caller.isComplex()) {
            return;
        }

        List<DelegatedCapability> caps = caller.getDelegatedCapabilities();
        if (caps == null || !caps.contains(capability)) {
            throw new BusinessException(
                    "Chi nhánh chưa được trung tâm uỷ quyền tính năng \"%s\". Vui lòng liên hệ trung tâm để bật."
                            .formatted(capability.label()));
        }
    }
}
