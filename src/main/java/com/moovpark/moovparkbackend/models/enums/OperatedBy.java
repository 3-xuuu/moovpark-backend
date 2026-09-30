package com.moovpark.moovparkbackend.models.enums;

/**
 * Ai vận hành một node con (chi nhánh của CENTER / khu của COMPLEX) — trục thứ hai của node,
 * bên cạnh loại cây (docs/ROLE_FUNCTION_MAP.md §11.2, P4.2).
 *
 * <p>WHY một trục riêng thay vì suy từ loại cây: "chi nhánh" hay "khu" chỉ nói node nằm ở đâu;
 * còn tiền, người và khách thuộc về ai là do NGƯỜI VẬN HÀNH quyết định (§11.3 luật 3). Một
 * tổ hợp có thể vừa có khu tự vận hành vừa có khu cho thuê; một chuỗi trung tâm có thể vừa có
 * chi nhánh trực thuộc vừa có chi nhánh nhượng quyền.</p>
 *
 * <p>Chỉ có nghĩa ở node con ({@code parentId != null}); root luôn là {@link #ROOT}
 * (ràng buộc CHECK ở V13).</p>
 */
public enum OperatedBy {

    /** Đơn vị của chính root: chi nhánh trực thuộc, hoặc khu tự vận hành của tổ hợp. */
    ROOT,

    /**
     * Công ty khác vận hành: chi nhánh nhượng quyền (CENTER) hoặc khu cho thuê (COMPLEX).
     * Nhân sự, giáo viên, lương là của họ — xem {@link DelegatedCapability#thirdPartyLocked()}.
     */
    THIRD_PARTY
}
