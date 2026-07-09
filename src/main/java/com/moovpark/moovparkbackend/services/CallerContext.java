package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.enums.StaffRole;

/**
 * Ai đang gọi, ở cấp nào của cây tenant.
 *
 * <p>Cây thật: CENTER/COMPLEX (root) → PARTNER (chi nhánh). Staff có thể gắn vào
 * root HOẶC một chi nhánh cụ thể. Bốn persona sinh ra từ hai trục:</p>
 *
 * <pre>
 *                    isRootNode = true        isRootNode = false
 *   isOwner = true   Chủ trung tâm            Chủ chi nhánh
 *   isOwner = false  Staff cấp trung tâm      Staff cấp chi nhánh
 * </pre>
 *
 * <p>{@code partnerId} là node của caller và cũng là gốc phạm vi truy vấn: mọi
 * repository query dùng {@code partnerId = :id OR partnerId IN (con của :id)}.
 * Root truyền rootId → phủ cả cây; chi nhánh truyền branchId → không có con nên
 * chỉ phủ chính nó. Một query, đúng cho cả bốn persona.</p>
 */
public record CallerContext(
        /** Node caller thuộc về — gốc phạm vi truy vấn. */
        Integer partnerId,
        /** Root của cây tenant (== partnerId khi caller ở root). */
        Integer rootId,
        boolean isRootNode,
        /** Staff row id; null với chủ sở hữu (không có Staff row). */
        Integer staffId,
        /** StaffRole; null với chủ sở hữu. */
        StaffRole role,
        /** True khi caller là tài khoản Partner (chủ trung tâm hoặc chủ chi nhánh). */
        boolean isOwner,
        String partnerName,
        String rootName
) {
    /** Chủ trung tâm — thấy toàn cây, so sánh được các chi nhánh. */
    public boolean isRootOwner() {
        return isOwner && isRootNode;
    }

    /** Chủ chi nhánh — chỉ thấy chi nhánh mình. */
    public boolean isBranchOwner() {
        return isOwner && !isRootNode;
    }

    public boolean isSales() {
        return role == StaffRole.SALES;
    }
}
