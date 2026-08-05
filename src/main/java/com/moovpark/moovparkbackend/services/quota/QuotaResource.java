package com.moovpark.moovparkbackend.services.quota;

import com.moovpark.moovparkbackend.models.PlanLimit;

import java.util.function.Function;

/**
 * Cac loai tai nguyen bi gioi han boi plan_limits.
 *
 * WHY enum + Function extractor thay vi 6 method rieng trong validator?
 * -> DRY: 1 method assertCanAdd(resource, ...) dung chung. Them resource moi =
 *    them 1 enum constant + 1 cot plan_limits, khong sua logic validator.
 *    (Strategy Pattern qua method reference.)
 */
public enum QuotaResource {
    STUDENT("học viên", PlanLimit::getMaxStudents),
    TEACHER("giáo viên", PlanLimit::getMaxTeachers),
    STAFF("nhân sự", PlanLimit::getMaxStaff),
    CLASS("lớp học", PlanLimit::getMaxClasses),
    PROGRAM("chương trình", PlanLimit::getMaxPrograms),
    BANK_ACCOUNT("tài khoản ngân hàng", PlanLimit::getMaxBankAccounts),
    JOB_POST("tin tuyển dụng đang đăng", PlanLimit::getMaxJobPosts),
    JOB_POST_URGENT("tin tuyển dụng \"gấp\" đang đăng", PlanLimit::getMaxUrgentJobPosts),
    /** current = MB dung lượng đính kèm chat đang dùng (SUM, không phải COUNT). */
    ATTACHMENT_STORAGE_MB("dung lượng đính kèm chat (MB)", PlanLimit::getMaxStorageMb);

    private final String label;
    private final Function<PlanLimit, Integer> limitExtractor;

    QuotaResource(String label, Function<PlanLimit, Integer> limitExtractor) {
        this.label = label;
        this.limitExtractor = limitExtractor;
    }

    /** Nhan tieng Viet de build message loi cho user. */
    public String label() {
        return label;
    }

    /** Limit cua resource nay tu PlanLimit; null -> -1 (defensive, coi nhu unlimited). */
    public int limitOf(PlanLimit planLimit) {
        Integer v = limitExtractor.apply(planLimit);
        return v == null ? -1 : v;
    }
}
