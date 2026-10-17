package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.assessment.LayoutDocument;
import com.moovpark.moovparkbackend.dto.request.PeriodReportRequests.*;
import com.moovpark.moovparkbackend.dto.response.PeriodReportResponses.*;

import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportDetail;

import java.util.List;
import java.util.Optional;

/**
 * Vòng đời phiếu kỳ — học bạ (docs/HOC_BA_DIEN_TU_PLAN.md H1, §3.2–3.3).
 *
 * <p>Service giữ các luật bất biến (chỉ DRAFT / RETURNED sửa được; kỳ khoá chặn mọi thay đổi; phụ huynh chỉ đọc bản đã
 * phát hành; mỗi chuyển trạng thái ghi một revision). Controller chỉ chuyển caller thành {@link ReportActor}.</p>
 */
public interface PeriodReportService {

    /**
     * Ai đang thao tác và trong phạm vi nào.
     *
     * @param branchId  chi nhánh của caller; null nếu caller ở trung tâm mẹ hoặc là giáo viên.
     * @param teacherId giáo viên đang đăng nhập; null nếu không phải giáo viên.
     * @param owner     chủ trung tâm / chủ chi nhánh — duyệt được mọi bước.
     * @param academic  nhân sự học vụ — duyệt được bước 1.
     */
    record ReportActor(Integer userId, Integer rootTenantId, Integer branchId, Integer teacherId,
                       boolean owner, boolean academic) {
        public boolean isTeacher() {
            return teacherId != null;
        }
    }

    PeriodReportDetail create(CreatePeriodReportRequest request, ReportActor actor);

    PeriodReportDetail update(Integer id, UpdatePeriodReportRequest request, ReportActor actor);

    default PeriodReportDetail submit(Integer id, ReportActor actor) {
        return submit(id, actor, null);
    }

    default PeriodReportDetail approve(Integer id, ReportActor actor) {
        return approve(id, actor, null);
    }

    /** {@code ink}: nét ký tay của người nộp, in vào ô ký trên PDF; null = chỉ ký điện tử bằng tài khoản. */
    PeriodReportDetail submit(Integer id, ReportActor actor, com.moovpark.moovparkbackend.assessment.SignatureInk ink);

    PeriodReportDetail approve(Integer id, ReportActor actor, com.moovpark.moovparkbackend.assessment.SignatureInk ink);

    PeriodReportDetail returnReport(Integer id, String reason, ReportActor actor);

    /** Mở đính chính phiếu đã duyệt: về RETURNED, bản đã phát hành vẫn hiển thị cho tới khi bản mới được duyệt. */
    PeriodReportDetail reopen(Integer id, String reason, ReportActor actor);

    /** Xoá mềm; chỉ phiếu chưa từng được duyệt. */
    void delete(Integer id, ReportActor actor);

    PeriodReportDetail get(Integer id, ReportActor actor);

    List<PeriodReportSummary> listByPeriod(Integer periodId, Integer classId, ReportActor actor);

    /** Phiếu kỳ của giáo viên đang đăng nhập. */
    List<PeriodReportSummary> listByTeacher(ReportActor actor);

    /** Lớp + kỳ đang chấm mà giáo viên là chủ nhiệm hoặc được giao một môn (Q9). */
    List<GradingScopeInfo> gradingScopes(ReportActor actor);

    List<RevisionResponse> revisions(Integer id, ReportActor actor);

    /** Tiến độ học bạ theo lớp trong kỳ: số học viên chưa có phiếu, nháp, chờ duyệt, bị trả, đã duyệt, đã công bố, đã xem. */
    List<ProgressClass> progress(Integer periodId, ReportActor actor);

    /** Lưới chấm cả lớp trong kỳ: khung đã chốt của lớp, mọi học viên kèm điểm đã nhập và kết quả tính. */
    ReportGrid grid(Integer periodId, Integer classId, ReportActor actor);

    /** Tạo nháp cho mọi học viên của lớp trong kỳ chưa có phiếu. */
    DraftsResult createDrafts(Integer periodId, Integer classId, ReportActor actor);

    /** Công bố hàng loạt (kỳ MANUAL_BULK): mọi phiếu đã duyệt chưa công bố. */
    ReleaseResult releasePeriod(Integer periodId, ReportActor actor);

    /**
     * Phiếu đã phát hành của kỳ trước (luật 7) — nguồn "tiến bộ so với kỳ trước" cho nháp AI và radar khi đang soạn.
     * Null nếu chưa có. Chỉ đọc bản chụp đã phát hành.
     */
    PreviousReport previousPublished(Integer studentId, Integer classId, Integer periodId, ReportActor actor);

    record PreviousReport(String comment, List<com.moovpark.moovparkbackend.dto.request.ReportRequests.SectionScore> scores) {}

    // ─── Phụ huynh (chỉ bản đã phát hành) ───

    List<ReleasedPeriodReport> releasedForStudents(List<Integer> studentIds, Integer rootTenantId, Integer parentId);

    /** Một phiếu đã phát hành; 404 nếu chưa phát hành (không lộ phiếu đang chờ duyệt). */
    ReleasedPeriodReport releasedById(Integer id, Integer parentId);

    /**
     * Phụ huynh bấm "Đã xem" bản đang phát hành (idempotent). Caller PHẢI đã kiểm phiếu là của con mình. Bản mới sau đính chính
     * cần xác nhận lại. 404 nếu phiếu chưa phát hành.
     */
    ReleasedPeriodReport acknowledge(Integer id, Integer parentId);

    // ─── PDF: dùng lại renderer của phiếu cũ nên trả về dạng ReportDetail ───

    /** Nội dung ĐANG SỬA (nhân sự / giáo viên xem trước khi duyệt). */
    ReportDetail pdfView(Integer id, ReportActor actor, String lang);

    /** Bản đã phát hành (phụ huynh). 404 nếu chưa phát hành. */
    ReportDetail pdfViewReleased(Integer id, String lang);

    /**
     * Tiêu chí của phiếu kỳ theo khung đánh giá, dạng phẳng cho nháp AI (docs/HOC_BA_DIEN_TU_PLAN.md H4): mỗi mục chấm là một dòng
     * (nhóm cấp trên làm {@code section}), điểm số → kiểu SCALE kèm {@code max}, chỉ có mức → TEXT; kèm các xếp loại. Rỗng khi học viên
     * chưa có phiếu theo khung trong kỳ này.
     */
    List<AiCriterion> aiCriteria(Integer studentId, Integer classId, Integer periodId, ReportActor actor);

    record AiCriterion(String section, String label, String type, String value, Integer max) {}

    /** Dữ liệu cho renderer layout: nội dung ĐANG SỬA (nhân sự / giáo viên xem trước khi duyệt). */
    ReportLayoutData layoutView(Integer id, ReportActor actor, String lang);

    /** Frozen published revision for staff exports; it may be approved but not released yet. */
    ReportLayoutData layoutViewPublished(Integer id, ReportActor actor, String lang);

    /** Dữ liệu cho renderer layout: bản đã phát hành (phụ huynh). 404 nếu chưa phát hành. */
    ReportLayoutData layoutViewReleased(Integer id, String lang);

    /** Layout đã chụp tại lần duyệt của revision đang phát hành. Rỗng khi học bạ dùng renderer cũ. */
    Optional<LayoutDocument> publishedLayout(Integer id);

    /** Tra cứu QR công khai; không trả nội dung điểm/nhận xét. */
    ReportVerification verify(String verificationCode);

    /** Mã học viên của phiếu — controller dùng để kiểm phụ huynh có phải cha mẹ của học viên đó không. */
    Integer studentIdOf(Integer id);

    Integer classIdOf(Integer id);
}
