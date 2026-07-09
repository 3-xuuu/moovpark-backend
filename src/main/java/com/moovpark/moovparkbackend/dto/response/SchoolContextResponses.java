package com.moovpark.moovparkbackend.dto.response;

import lombok.Builder;

public class SchoolContextResponses {

    /**
     * Ai đang đăng nhập, ở cấp nào — FE dùng để chọn shell (chủ trung tâm / chủ
     * chi nhánh / staff). KHÔNG suy từ chuỗi role: role "PARTNER" không phân biệt
     * được chi nhánh với trung tâm, còn chủ sở hữu thì không có StaffRole nào cả.
     */
    @Builder
    public record SchoolContext(
            /**
             * users.id của người đang đăng nhập. Chat lưu {@code messages.sender_id}
             * theo id NÀY, không phải staffId — client bắt buộc dùng nó làm senderId.
             */
            Integer userId,
            Integer partnerId,
            String partnerName,
            Integer rootId,
            String rootName,
            /** partnerId == rootId → caller ở trung tâm; false → ở chi nhánh. */
            boolean isRootNode,
            /** Tài khoản Partner (không có Staff row). */
            boolean isOwner,
            /** Null với chủ sở hữu. */
            Integer staffId,
            /** Null với chủ sở hữu; RECEPTION|ACADEMIC|SALES|ACCOUNTANT|GATE_SCANNER. */
            String role
    ) {}

    /** Một chi nhánh con — dropdown lọc của chủ trung tâm. */
    @Builder
    public record BranchSummary(
            Integer id,
            String name
    ) {}
}
