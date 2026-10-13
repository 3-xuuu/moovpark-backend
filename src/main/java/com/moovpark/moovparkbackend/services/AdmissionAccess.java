package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Ai được ghi kết quả kiểm tra đầu vào / điểm danh và nhận xét học thử (docs/VONG_DOI_HOC_VIEN_PLAN.md L3).
 *
 * <p>Giáo viên chỉ việc của mình (người chấm test, giáo viên của buổi học thử). Chủ và học vụ / lễ tân trong phạm vi của họ
 * (chủ chi nhánh và nhân viên chi nhánh chỉ node mình). Nhân viên khác (kinh doanh) chỉ lead giao cho mình — do
 * {@link LeadService#writableLead} kiểm.</p>
 */
@Component
@RequiredArgsConstructor
public class AdmissionAccess {

    private final CallerContextService callerContextService;
    private final LeadService leadService;

    /** Xem danh sách học thử của một buổi: giáo viên của buổi, hoặc nhân sự trong phạm vi của lớp. */
    public void assertCanView(User user, Integer rootTenantId, Integer partnerId, Integer scheduleTeacherId) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!rootTenantId.equals(ctx.rootId())) {
            throw new ForbiddenException("This record does not belong to your school.");
        }
        if (ctx.isTeacher()) {
            if (scheduleTeacherId == null || !scheduleTeacherId.equals(ctx.teacherId())) {
                throw new ForbiddenException("This session is not assigned to you.");
            }
            return;
        }
        if (!ctx.isRootNode() && !partnerId.equals(ctx.partnerId())) {
            throw new ForbiddenException("This record does not belong to your branch.");
        }
    }

    /**
     * @param ownerTeacherId giáo viên được giao việc này (người chấm test / giáo viên của buổi); null nếu không có
     */
    public CallerContext assertCanRecord(User user, Integer rootTenantId, Integer partnerId, Integer leadId, Integer ownerTeacherId) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!rootTenantId.equals(ctx.rootId())) {
            throw new ForbiddenException("This record does not belong to your school.");
        }
        if (ctx.isTeacher()) {
            if (ownerTeacherId == null || !ownerTeacherId.equals(ctx.teacherId())) {
                throw new ForbiddenException("This record is not assigned to you.");
            }
            return ctx;
        }
        boolean inNode = ctx.isRootNode() || partnerId.equals(ctx.partnerId());
        if (!inNode) throw new ForbiddenException("This record does not belong to your branch.");
        if (ctx.isOwner() || ctx.role() == StaffRole.ACADEMIC || ctx.role() == StaffRole.RECEPTION) return ctx;
        leadService.writableLead(user, leadId);
        return ctx;
    }
}
