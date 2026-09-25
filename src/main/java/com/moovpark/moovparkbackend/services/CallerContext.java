package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.enums.StaffRole;

import java.util.ArrayList;
import java.util.List;

/**
 * Ai đang gọi, và người đó được nhìn thấy phần nào của dữ liệu.
 *
 * <p>Một nguồn sự thật duy nhất cho câu hỏi "phạm vi của caller" — thay cho các
 * resolver tự viết trong từng controller/service (ROLE-AUDIT mục 3.2, kế hoạch P1-3).
 * Chỉ {@link CallerContextService#resolve} được tạo ra nó từ {@code User}.</p>
 *
 * <p>Bảy persona, chia làm ba nhóm:</p>
 * <pre>
 *   Tenant (có partnerId/rootId):
 *                      isRootNode = true        isRootNode = false
 *     isOwner = true   ROOT_OWNER  chủ trung tâm  BRANCH_OWNER  chủ chi nhánh
 *     isOwner = false  ROOT_STAFF  staff trung tâm BRANCH_STAFF  staff chi nhánh
 *
 *   TEACHER  : rootId = Teacher.rootTenantId; visibleBranchIds = zone được phân công (ACTIVE).
 *   PARENT   : KHÔNG có tenant. Chỉ có parentId + studentIds. Mọi kiểm tra quyền của phụ
 *              huynh đi qua đứa con liên quan ({@link CallerContextService#requireStudent}),
 *              không bao giờ qua rootId/partnerId.
 *   SYSTEM_ADMIN : nhận diện bằng role tường minh, KHÔNG phải "không tìm thấy hồ sơ nào".
 * </pre>
 *
 * <p><b>Fail-closed ở accessor:</b> {@link #partnerId()} và {@link #rootId()} ném
 * {@link ForbiddenException} với PARENT và SYSTEM_ADMIN. Nhờ vậy mọi chỗ đang dùng
 * {@code ctx.partnerId()} làm khoá truy vấn tenant tự động chặn hai persona này thay vì
 * NPE hoặc truy vấn với {@code null}. Muốn xử lý riêng thì kiểm {@link #isParent()} /
 * {@link #isSystemAdmin()} trước.</p>
 *
 * <p>Cây tenant thật chỉ 2 tầng: CENTER/COMPLEX (root, parentId = null) → PARTNER (zone).
 * {@code partnerId} là node của caller và cũng là gốc truy vấn: root truyền rootId → phủ
 * cả cây; chi nhánh truyền branchId → chỉ chính nó.</p>
 */
public record CallerContext(
        Persona persona,
        /** Node caller thuộc về — gốc phạm vi truy vấn. TEACHER: = rootId. PARENT/SYSTEM_ADMIN: null. */
        Integer partnerId,
        /** Root của cây tenant (== partnerId khi caller ở root). PARENT/SYSTEM_ADMIN: null. */
        Integer rootId,
        boolean isRootNode,
        /** Staff row id; null với chủ sở hữu, teacher, parent. */
        Integer staffId,
        /** StaffRole; null với chủ sở hữu, teacher, parent. */
        StaffRole role,
        /** True khi caller là tài khoản Partner (chủ trung tâm hoặc chủ chi nhánh). */
        boolean isOwner,
        String partnerName,
        String rootName,
        /**
         * Chi nhánh caller được nhìn thấy, KHÔNG gồm node của chính caller.
         * ROOT_*: mọi zone con. BRANCH_*: rỗng. TEACHER: zone được phân công ACTIVE.
         * PARENT / SYSTEM_ADMIN: rỗng.
         */
        List<Integer> visibleBranchIds,
        /** TEACHER: Teacher.id. Khác: null. */
        Integer teacherId,
        /** PARENT: Parent.id. Khác: null. */
        Integer parentId,
        /** PARENT: id các con. Khác: rỗng. */
        List<Integer> studentIds
) {

    public enum Persona {
        SYSTEM_ADMIN, ROOT_OWNER, BRANCH_OWNER, ROOT_STAFF, BRANCH_STAFF, TEACHER, PARENT;

        public boolean isTenant() {
            return this == ROOT_OWNER || this == BRANCH_OWNER || this == ROOT_STAFF || this == BRANCH_STAFF;
        }
    }

    public CallerContext {
        visibleBranchIds = visibleBranchIds == null ? List.of() : List.copyOf(visibleBranchIds);
        studentIds = studentIds == null ? List.of() : List.copyOf(studentIds);
    }

    /**
     * Constructor cũ (4 persona tenant) — giữ cho code/test hiện có; persona suy từ hai trục.
     * {@code visibleBranchIds} rỗng: caller chỉ thấy node của mình. Dùng
     * {@link CallerContextService#resolve} để có danh sách chi nhánh thật.
     */
    public CallerContext(Integer partnerId, Integer rootId, boolean isRootNode,
                         Integer staffId, StaffRole role, boolean isOwner,
                         String partnerName, String rootName) {
        this(isOwner ? (isRootNode ? Persona.ROOT_OWNER : Persona.BRANCH_OWNER)
                     : (isRootNode ? Persona.ROOT_STAFF : Persona.BRANCH_STAFF),
                partnerId, rootId, isRootNode, staffId, role, isOwner, partnerName, rootName,
                List.of(), null, null, List.of());
    }

    // ── accessor fail-closed ─────────────────────────────────────────────

    /** @throws ForbiddenException với PARENT / SYSTEM_ADMIN — họ không có node tenant. */
    @Override
    public Integer partnerId() {
        return requireTenantValue(partnerId, "node");
    }

    /** @throws ForbiddenException với PARENT / SYSTEM_ADMIN — họ không có root tenant. */
    @Override
    public Integer rootId() {
        return requireTenantValue(rootId, "root tenant");
    }

    private Integer requireTenantValue(Integer value, String what) {
        if (value == null) {
            throw new ForbiddenException("Account " + persona + " does not belong to any " + what + " to access this data.");
        }
        return value;
    }

    /** True khi caller có phạm vi tenant (4 persona tenant + TEACHER). */
    public boolean hasTenant() {
        return rootId != null;
    }

    // ── nhận diện persona ────────────────────────────────────────────────

    public boolean isSystemAdmin() {
        return persona == Persona.SYSTEM_ADMIN;
    }

    public boolean isTeacher() {
        return persona == Persona.TEACHER;
    }

    public boolean isParent() {
        return persona == Persona.PARENT;
    }

    public boolean isStaff() {
        return persona == Persona.ROOT_STAFF || persona == Persona.BRANCH_STAFF;
    }

    /** Chủ trung tâm — thấy toàn cây, so sánh được các chi nhánh. */
    public boolean isRootOwner() {
        return persona == Persona.ROOT_OWNER;
    }

    /** Chủ chi nhánh — chỉ thấy chi nhánh mình. */
    public boolean isBranchOwner() {
        return persona == Persona.BRANCH_OWNER;
    }

    public boolean isSales() {
        return role == StaffRole.SALES;
    }

    /** Zone của caller khi caller ở chi nhánh; null khi ở root / teacher / parent / admin. */
    public Integer branchId() {
        return (persona == Persona.BRANCH_OWNER || persona == Persona.BRANCH_STAFF) ? partnerId : null;
    }

    /**
     * Mọi partnerId caller được truy vấn: node của mình + {@link #visibleBranchIds}.
     * Thay {@code PartnerScopeResolver} và {@code AcademicScopeResolver.resolveVisiblePartnerIds}.
     *
     * @throws ForbiddenException với PARENT / SYSTEM_ADMIN.
     */
    public List<Integer> visiblePartnerIds() {
        List<Integer> ids = new ArrayList<>(visibleBranchIds.size() + 1);
        ids.add(partnerId());
        ids.addAll(visibleBranchIds);
        return List.copyOf(ids);
    }
}
