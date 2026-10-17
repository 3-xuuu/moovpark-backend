package com.moovpark.moovparkbackend.dto.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine;
import com.moovpark.moovparkbackend.assessment.ReportSignature;
import com.moovpark.moovparkbackend.assessment.FrameworkRadar;
import com.moovpark.moovparkbackend.services.ReportInsightsService;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.SectionScore;
import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;
import com.moovpark.moovparkbackend.models.enums.ReportStatus;
import com.moovpark.moovparkbackend.models.enums.RevisionAction;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class PeriodReportResponses {

    private PeriodReportResponses() {}

    /** Một dòng danh sách cho nhân sự / giáo viên: trạng thái vòng đời, chưa kèm nội dung. */
    public record PeriodReportSummary(
            Integer id,
            Integer periodId,
            Map<String, String> periodName,
            Integer classId,
            String className,
            Integer studentId,
            String studentName,
            Integer teacherId,
            String teacherName,
            ReportStatus status,
            int approvalStep,
            /** Số bước duyệt của kỳ — để FE hiện "đã duyệt bước 1/2". */
            int approvalSteps,
            LocalDateTime submittedAt,
            String returnedReason,
            /** Đã từng được duyệt: có bản phát hành, phụ huynh có thể đang xem bản cũ khi đang đính chính. */
            boolean published,
            LocalDateTime releasedAt,
            boolean notReleased,
            LocalDateTime updatedAt,
            /** Có phụ huynh đã bấm "Đã xem" bản đang phát hành. */
            boolean acknowledged
    ) {}

    /** Phiếu đang sửa (bản nháp mới nhất) kèm nội dung — dành cho người soạn và người duyệt. */
    public record PeriodReportDetail(
            PeriodReportSummary summary,
            Integer reportTemplateId,
            String level,
            String comment,
            List<ReportDetailInfo> results,
            boolean aiDraftUsed,
            BigDecimal aiDraftEditRatio,
            List<String> aiStrengths,
            List<String> aiImprovements,
            List<String> aiNextSteps,
            List<SectionScore> sectionScores,
            /** Radar của phiếu đã phát hành gần nhất kỳ trước (cùng học viên + chương trình). Rỗng = chưa có. */
            List<SectionScore> sectionScoresPrevious,
            /** Khung đánh giá của phiếu (null = phiếu theo mẫu cũ), điểm đã nhập và kết quả BE tính. */
            Integer frameworkId,
            List<AssessmentEngine.Entry> entries,
            AssessmentEngine.Output calc,
            /** Giá trị trường tuỳ biến (mã → giá trị); định nghĩa lấy ở /api/custom-field-defs. */
            Map<String, Object> customFields,
            /** Nhận xét theo môn (mã mục cấp 1 → chữ) do giáo viên môn viết. */
            Map<String, String> subjectComments,
            /** Giáo viên môn được gán cho lớp trong kỳ; môn không có dòng ở đây do giáo viên chủ nhiệm chấm. */
            List<GraderInfo> graders,
            /** Tiến độ từng môn (mục cấp 1): đã đủ điểm bắt buộc chưa, ai cập nhật lần cuối. */
            List<PartStatus> parts,
            /** Mã môn người gọi được sửa; null = sửa được tất cả (nhân sự, hoặc lớp không chia môn). */
            List<String> editableItemCodes,
            /** Chuỗi chữ ký của bản đang sửa (nộp → duyệt từng bước), gồm ảnh ký tay. Chỉ nhân sự / giáo viên xem được. */
            List<ReportSignature> signatures
    ) {}

    /** Lớp + kỳ đang chấm mà giáo viên tham gia: MAIN (chủ nhiệm) hoặc SUBJECT (giáo viên môn, kèm các môn được giao). */
    public record GradingScopeInfo(Integer periodId, Map<String, String> periodName, Integer classId, String className,
                                   String role, List<String> itemCodes) {}

    /** Môn (mục cấp 1 của khung) và giáo viên được gán chấm môn đó. */
    public record GraderInfo(String itemCode, Integer teacherId, String teacherName) {}

    /** Tiến độ một môn trong một phiếu. {@code complete}: mọi mục chấm tay bắt buộc của môn đã có kết quả. */
    public record PartStatus(String itemCode, boolean complete, Integer updatedByTeacherId, String updatedAt) {}

    /**
     * Phiếu phụ huynh thấy: nội dung là BẢN CHỤP đã phát hành, không phải bản đang sửa — đính chính không làm phụ
     * huynh mất phiếu đang xem (luật 1). Không có trạng thái vòng đời, lý do trả lại hay thông tin duyệt nội bộ.
     */
    public record ReleasedPeriodReport(
            Integer id,
            Integer periodId,
            Map<String, String> periodName,
            Integer classId,
            String className,
            Integer studentId,
            String studentName,
            String teacherName,
            Integer reportTemplateId,
            String level,
            String comment,
            List<ReportDetailInfo> results,
            List<String> aiStrengths,
            List<String> aiImprovements,
            List<String> aiNextSteps,
            Integer revisionNo,
            LocalDateTime releasedAt,
            /** Chữ ký tài khoản đã xác thực của đúng revision đang phát hành. */
            List<VerifiedSignature> signatures,
            /** Dấu vân tay SHA-256 và mã QR tra cứu của revision đang phát hành. */
            String contentHash,
            String verificationCode,
            List<SectionScore> sectionScores,
            List<SectionScore> sectionScoresPrevious,
            /** Khung (nhãn, thang, cây mục) và kết quả tính của BẢN CHỤP đã phát hành; null với phiếu theo mẫu cũ. */
            Integer frameworkId,
            JsonNode framework,
            AssessmentEngine.Output calc,
            /** Lúc phụ huynh đang xem bấm "Đã xem" bản này; null = chưa. Bản mới sau đính chính cần xác nhận lại. */
            LocalDateTime acknowledgedAt,
            /** Trường tuỳ biến của BẢN CHỤP đã phát hành, kèm nhãn theo ngôn ngữ để phụ huynh đọc không cần gọi định nghĩa. */
            List<CustomFieldValue> customFields,
            /** Radar theo khung: giá trị 0–1 (1 = tốt nhất) của kỳ này, kỳ trước và trung bình lớp; rỗng với phiếu theo mẫu cũ. */
            List<FrameworkRadar.Axis> radar,
            /** Điểm thô trung bình lớp theo mã mục; null khi quyền riêng tư không cho hoặc lớp chưa đủ {@code minClassSize} (luật 11). */
            Map<String, BigDecimal> classAverage,
            /** Sĩ số các phiếu đã phát hành làm nên trung bình / hạng; null khi cả hai bị ẩn. */
            Integer classSize,
            /** Hạng theo điểm chung (1 = cao nhất, đồng điểm đồng hạng); null khi bị ẩn. */
            Integer rank,
            /** Điểm chung 0–1 qua các kỳ (cùng dòng khung), kết thúc ở kỳ này. */
            List<ReportInsightsService.ProgressPoint> progress,
            /** OFF (ẩn nút "Đã xem") | OPTIONAL | REQUIRED (trung tâm nhắc nếu chưa xem), theo policy của lớp. */
            String acknowledgementMode,
            /** Cột "kỳ trước" của radar là gì: PERIOD (phiếu kỳ trước) | PLACEMENT (kiểm tra đầu vào, khi chưa có kỳ trước); null = không có. */
            String previousKind,
            /** Nhận xét theo môn của BẢN CHỤP đã phát hành (mã mục cấp 1 → chữ). */
            Map<String, String> subjectComments,
            /** Giáo viên từng môn (để in dưới tên môn). */
            List<GraderInfo> graders
    ) {}

    public record CustomFieldValue(String code, Map<String, String> label, String type, Object value) {}

    /** Tiến độ học bạ của một lớp trong kỳ — màn quản lý theo dõi lớp nào còn thiếu phiếu / chưa duyệt. */
    public record ProgressClass(
            Integer classId,
            String className,
            Integer frameworkId,
            int students,
            int noReport,
            int draft,
            int submitted,
            int returned,
            int approved,
            int released,
            int notReleased,
            int acknowledged
    ) {}

    public record RevisionResponse(
            Integer revisionNo,
            RevisionAction action,
            Integer approvalStep,
            String reason,
            Integer actorUserId,
            LocalDateTime createdAt,
            String comment,
            List<ReportDetailInfo> results,
            AssessmentEngine.Output calc,
            List<ReportSignature> signatures,
            String contentHash,
            String verificationCode
    ) {}

    /** Kết quả tra cứu công khai từ QR. Không trả điểm hay nhận xét của học viên. */
    public record ReportVerification(
            boolean valid,
            String centerName,
            String studentName,
            Map<String, String> periodName,
            String className,
            Integer revisionNo,
            LocalDateTime issuedAt,
            List<VerifiedSignature> signatures,
            String contentHash
    ) {
        public static ReportVerification invalid() {
            return new ReportVerification(false, null, null, null, null, null, null, List.of(), null);
        }
    }

    /** Public view omits internal user IDs and signature images. */
    public record VerifiedSignature(
            String name,
            String role,
            String action,
            int approvalStep,
            LocalDateTime signedAt
    ) {}

    /** Một dòng của lưới chấm cả lớp: một học viên, phiếu của em (nếu đã có) cùng điểm đã nhập và kết quả BE tính. */
    public record GridRow(
            Integer studentId,
            String studentName,
            /** ACTIVE / FROZEN / WITHDRAWN — học viên đã rút giữa kỳ vẫn có dòng nếu đã có phiếu (Q12). */
            String enrollmentStatus,
            Integer reportId,
            ReportStatus status,
            String comment,
            List<AssessmentEngine.Entry> entries,
            AssessmentEngine.Output calc,
            String returnedReason,
            /** Sửa được: kỳ đang chấm và phiếu chưa có hoặc đang DRAFT / RETURNED. */
            boolean editable,
            Map<String, String> subjectComments,
            List<PartStatus> parts
    ) {}

    /** Lưới chấm cả lớp trong một kỳ: khung đã chốt của lớp và mọi học viên. */
    public record ReportGrid(
            Integer periodId,
            Integer classId,
            String className,
            String periodStatus,
            Integer frameworkId,
            String frameworkName,
            JsonNode framework,
            List<GridRow> rows,
            /** Vai trò của người gọi: MAIN (giáo viên chủ nhiệm / nhân sự) | SUBJECT (giáo viên môn). */
            String role,
            /** Mã môn người gọi được sửa; null = tất cả. */
            List<String> editableItemCodes,
            List<GraderInfo> graders
    ) {}

    /** Kết quả xử lý một dòng khi lưu / nộp cả lớp: lỗi ở dòng này không chặn các dòng khác. */
    public record GridRowResult(
            Integer studentId,
            Integer reportId,
            ReportStatus status,
            AssessmentEngine.Output calc,
            String errorCode,
            String error
    ) {}

    public record GridResult(List<GridRowResult> rows, int ok, int failed) {}

    /** Kết quả tạo nháp hàng loạt cho một lớp trong kỳ. */
    public record DraftsResult(int created, int alreadyExisting) {}

    /** Kết quả công bố hàng loạt (MANUAL_BULK). */
    public record ReleaseResult(int released) {}
}
