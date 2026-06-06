package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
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
    private final StaffRepository staffRepository;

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

        // 1. Partner (Center/Complex/Zone).
        var partnerOpt = partnerRepository.findByUserId(user.getId());
        if (partnerOpt.isPresent()) {
            return scopeOfPartner(partnerOpt.get(), fallbackPartnerId);
        }

        // 2. Staff (Reception/Academic/Sales) — thuộc 1 partner (root HOẶC zone, sau
        //    branch delegation P1). WHY xử lý staff: nếu không, ACADEMIC ở 1 chi nhánh
        //    (staff.partnerId = zone) sẽ rơi xuống nhánh fallback → rootTenantId = zoneId
        //    (SAI, mẫu neo ở complex) → KHÔNG thấy mẫu nào. Resolve qua staff.partnerId:
        //      - staff thuộc ZONE  → root = parent (complex), branch = zone
        //        → thấy mẫu TRUNG TÂM (root tạo) + mẫu riêng của chi nhánh. (đúng yêu cầu)
        //      - staff thuộc ROOT  → vận hành toàn complex, xem hết (allBranches).
        var staffOpt = staffRepository.findByUserId(user.getId());
        if (staffOpt.isPresent()) {
            Partner sp = partnerRepository.findById(staffOpt.get().getPartnerId()).orElse(null);
            if (sp != null && sp.getParentId() != null && !sp.isCenter() && !sp.isComplex()) {
                return new Scope(sp.getParentId(), sp.getId(), false); // staff ở zone
            }
            Integer rootId = sp != null ? sp.getId() : fallbackPartnerId;
            return new Scope(rootId, null, true);                      // staff ở root
        }

        // 3. Teacher / unknown → fallback (JWT rootTenantId), xem all-branches.
        return new Scope(fallbackPartnerId, null, true);
    }

    private Scope scopeOfPartner(Partner p, Integer fallback) {
        if (p.getParentId() != null && !p.isCenter() && !p.isComplex()) {
            return new Scope(p.getParentId(), p.getId(), false);   // zone -> branch scope
        }
        return new Scope(p.getId(), null, false);                  // root -> chain scope (mẫu trung tâm)
    }
}
