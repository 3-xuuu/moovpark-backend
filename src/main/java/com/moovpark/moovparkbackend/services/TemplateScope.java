package com.moovpark.moovparkbackend.services;

import java.util.List;

/**
 * Phạm vi mẫu chứng chỉ / báo cáo của caller — thay {@code TemplateScopeResolver.Scope}.
 * Sinh bởi {@link CallerContextService#templateScope(CallerContext)}.
 *
 * @param rootTenantId nhóm mẫu (root tenant).
 * @param branchId     null (root / xem mẫu trung tâm) hoặc zoneId (caller ở chi nhánh).
 * @param allBranches  true khi caller xem TOÀN BỘ pool (trung tâm + mọi chi nhánh) — staff ở root.
 * @param branchIds    KHÔNG null CHỈ với teacher → "mẫu trung tâm (branch NULL) + mẫu các zone
 *                     trong branchIds". Rỗng = teacher chưa gán zone → chỉ mẫu trung tâm.
 */
public record TemplateScope(Integer rootTenantId, Integer branchId, boolean allBranches, List<Integer> branchIds) {

    public TemplateScope {
        branchIds = branchIds == null ? null : List.copyOf(branchIds);
    }

    public boolean isBranch() {
        return branchId != null;
    }
}
