package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.AcademicCalendarRequests.*;
import com.moovpark.moovparkbackend.dto.response.AcademicCalendarResponses.*;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.enums.PeriodStatus;

import java.util.List;
import java.util.function.Predicate;

/**
 * Lịch học vụ của trung tâm: năm học, loại kỳ, kỳ và lớp thuộc kỳ (docs/HOC_BA_DIEN_TU_PLAN.md H1).
 *
 * <p>Mọi method nhận {@code rootTenantId} (trung tâm mẹ) — chi nhánh dùng chung lịch của trung tâm. Quyền ghi (chỉ
 * trung tâm mẹ) kiểm ở controller; service chỉ bảo đảm dữ liệu nằm trong đúng root.</p>
 */
public interface AcademicCalendarService {

    // ─── Năm học ───
    List<YearResponse> listYears(Integer rootTenantId);

    YearResponse createYear(Integer rootTenantId, YearRequest request);

    YearResponse updateYear(Integer rootTenantId, Integer yearId, YearRequest request);

    void deleteYear(Integer rootTenantId, Integer yearId);

    // ─── Loại kỳ ───
    List<PeriodTypeResponse> listPeriodTypes(Integer rootTenantId);

    PeriodTypeResponse createPeriodType(Integer rootTenantId, PeriodTypeRequest request);

    PeriodTypeResponse updatePeriodType(Integer rootTenantId, Integer typeId, PeriodTypeRequest request);

    void deletePeriodType(Integer rootTenantId, Integer typeId);

    // ─── Kỳ ───
    /**
     * @param classId chỉ kỳ có lớp này (giáo viên chọn kỳ để chấm cho lớp); null = mọi kỳ.
     * @param status  chỉ kỳ ở trạng thái này (vd GRADING = đang chấm); null = mọi trạng thái.
     */
    List<PeriodResponse> listPeriods(Integer rootTenantId, Integer yearId, Integer classId, PeriodStatus status);

    PeriodResponse getPeriod(Integer rootTenantId, Integer periodId);

    PeriodResponse createPeriod(Integer rootTenantId, PeriodRequest request);

    PeriodResponse updatePeriod(Integer rootTenantId, Integer periodId, PeriodRequest request);

    void deletePeriod(Integer rootTenantId, Integer periodId);

    /**
     * Đổi trạng thái kỳ: OPEN → GRADING → LOCKED. Mở lại kỳ đã khoá chỉ chủ trung tâm ({@code owner}), bắt buộc lý do.
     */
    PeriodResponse changeStatus(Integer rootTenantId, Integer periodId, PeriodStatusRequest request,
                                Integer actorUserId, boolean owner);

    // ─── Lớp thuộc kỳ ───
    /** @param branchVisible lọc lớp theo chi nhánh của caller (nhận id chi nhánh của lớp); null = mọi chi nhánh. */
    /**
     * Chọn tay khung đánh giá cho một lớp trong kỳ (thay cho khung tự chốt theo khoá); null = bỏ khung, chấm theo mẫu cũ.
     * Chỉ khi kỳ chưa khoá và lớp chưa có phiếu nào trong kỳ.
     */
    void setClassFramework(Integer rootTenantId, Integer periodId, Integer classId, Integer frameworkId);

    /** Khung đánh giá đã chốt cho lớp trong kỳ; rỗng nếu lớp chưa có khung (phiếu theo mẫu cũ). 404 nếu kỳ không thuộc trung tâm. */
    java.util.Optional<Integer> classFrameworkId(Integer rootTenantId, Integer periodId, Integer classId);

    List<PeriodClassResponse> listPeriodClasses(Integer rootTenantId, Integer periodId,
                                                Predicate<Integer> branchVisible);

    List<PeriodClassResponse> addClasses(Integer rootTenantId, Integer periodId, PeriodClassesRequest request);

    void removeClass(Integer rootTenantId, Integer periodId, Integer classId);

    /**
     * Lớp theo khoá có khoá + ngày khai giảng / bế giảng mà chưa có kỳ nào → tự sinh một kỳ riêng theo ngày lớp
     * (plan Q2); đã có kỳ tự sinh còn OPEN → đồng bộ tên và ngày. Gọi mỗi khi lớp được lưu; idempotent.
     */
    void syncClassPeriod(ClassEntity clazz);
}
