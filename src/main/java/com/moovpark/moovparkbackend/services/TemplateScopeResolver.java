package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * TemplateScopeResolver — resolve "scope mẫu" (chứng chỉ / báo cáo) từ caller JWT.
 *
 * <p>Branch delegation (Phase 4): trước đây controller PROMOTE zone → parent
 * (mọi mẫu neo ở root, V20260604). Giờ tách 2 scope:
 * <ul>
 *   <li>ROOT (Center/Complex, parentId == null) → {@code rootTenantId = self, branchId = null}
 *       → quản mẫu cấp trung tâm (dùng chung).</li>
 *   <li>ZONE/sub-partner (parentId != null) → {@code rootTenantId = parent, branchId = self}
 *       → quản mẫu RIÊNG của chi nhánh; vẫn thấy mẫu root làm fallback.</li>
 * </ul>
 *
 * <p>WHY tách component: cả CertificateTemplate lẫn ReportTemplate controller cần
 * cùng quy luật resolve — DRY, sửa 1 chỗ.</p>
 */
@Component
@RequiredArgsConstructor
public class TemplateScopeResolver {

    private final PartnerRepository partnerRepository;

    /**
     * @param rootTenantId nhóm mẫu (root tenant).
     * @param branchId     null (root caller / xem mẫu trung tâm) hoặc zoneId (zone caller).
     * @param allBranches  true khi caller KHÔNG phải partner (teacher) → cross-zone:
     *                     thấy MỌI mẫu trong pool (trung tâm + tất cả chi nhánh).
     *                     WHY: teacher dạy nhiều zone, cần thấy cả mẫu riêng của zone
     *                     khi điền báo cáo cho HS zone đó.
     */
    public record Scope(Integer rootTenantId, Integer branchId, boolean allBranches) {
        public boolean isBranch() {
            return branchId != null;
        }
    }

    public Scope resolve(User user, Integer fallbackPartnerId) {
        if (user == null) {
            return new Scope(fallbackPartnerId, null, true);
        }
        return partnerRepository.findByUserId(user.getId())
                .map(p -> (p.getParentId() != null && !p.isCenter() && !p.isComplex())
                        ? new Scope(p.getParentId(), p.getId(), false)   // zone -> branch scope
                        : new Scope(p.getId(), null, false))             // root -> chain scope (mẫu trung tâm)
                // Không có Partner row (teacher) -> rootTenantId = JWT fallback, xem all-branches.
                .orElse(new Scope(fallbackPartnerId, null, true));
    }
}
