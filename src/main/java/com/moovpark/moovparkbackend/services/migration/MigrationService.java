package com.moovpark.moovparkbackend.services.migration;

import com.moovpark.moovparkbackend.models.MigrationJob;
import com.moovpark.moovparkbackend.models.MigrationRow;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.Mapping;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.SheetProfile;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.Summary;
import org.springframework.data.domain.Page;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Migration Center — vòng đời 1 job (docs/MIGRATION_CENTER_PLAN.md đợt B).
 * Mọi thao tác ép rootPartnerId từ CallerContext; job của tenant khác → 404.
 */
public interface MigrationService {

    record JobDetail(Long id, MigrationJob.Status status, boolean strict, String sourceSystem, Integer branchId,
                     String fileName, List<SheetProfile> sheets, Mapping mapping, Summary summary,
                     int progressDone, int progressTotal, Map<String, EntityProgress> progressByEntity, String errorMessage,
                     LocalDateTime createdAt, LocalDateTime startedAt, LocalDateTime finishedAt, LocalDateTime rolledBackAt,
                     /** Thời điểm file này (cùng nội dung) đã được import xong ở lần trước; null nếu chưa từng. */
                     LocalDateTime alreadyImportedAt) {}

    record JobItem(Long id, MigrationJob.Status status, String fileName, String sourceSystem, Integer branchId, Summary summary,
                   LocalDateTime createdAt, LocalDateTime finishedAt) {}

    /** Tiến độ ghi của một loại dữ liệu (đếm theo dòng nguồn). */
    record EntityProgress(int done, int total) {}

    /**
     * @param requiredFor    loại dữ liệu (sheet.entity) mà trường này thuộc nhóm thông tin BẮT BUỘC — thiếu thì dòng báo lỗi.
     * @param recommendedFor loại dữ liệu mà trường này "nên có": chỉ bị đòi khi phải tạo bản ghi mới.
     */
    record FieldInfo(String key, String entity, String labelVi, String labelEn, List<String> requiredFor, List<String> recommendedFor) {}

    /**
     * 1 dòng kết quả cho FE. {@code code} + {@code params} là nội dung thật (FE dịch); {@code message} là bản tiếng Anh dự phòng
     * (dòng ghi trước khi có mã chỉ có {@code message}, code = null).
     */
    record RowView(Long id, Long jobId, MigrationRow.Phase phase, String sheet, int rowNo, String entityType,
                   MigrationRow.Status status, String name, String message, String code, Map<String, String> params,
                   String targetType, Integer targetId) {}

    /** Vài dòng mẫu của một nhóm lỗi. */
    record ErrorSample(String sheet, int rowNo, String name) {}

    /** Một nguyên nhân lỗi: bao nhiêu dòng, thuộc thực thể nào, vài dòng mẫu. {@code code} null = dòng cũ chưa phân loại. */
    record ErrorGroup(String code, String entityType, int count, String message, Map<String, String> params, List<ErrorSample> samples) {}

    record ErrorSummary(int total, List<ErrorGroup> groups) {}

    /**
     * 1 trường trong form "sửa dòng". {@code focus} = liên quan tới lỗi của dòng (hiện trước, tô nổi);
     * {@code edited} = giá trị đang là bản người dùng đã sửa chứ không phải giá trị trong file.
     */
    record EditableField(String key, String entity, String labelVi, String labelEn, String value, boolean focus, boolean edited) {}

    record EditableRow(String sheet, int rowNo, String entityType, List<EditableField> fields) {}

    /** Kết quả kiểm lại 1 dòng sau khi sửa: các dòng kết quả mới + summary cập nhật của cả job. */
    record RowFixResult(List<RowView> rows, Summary summary) {}

    /** Kết quả đối soát: từng thực thể — kỳ vọng (COMMIT CREATE) vs còn tồn tại trong DB. */
    record ReconcileLine(String entity, int planned, int created, int existing, int missing) {}
    record ReconcileReport(List<ReconcileLine> lines, String totalDuePlanned, String totalDueInDb,
                           int creditsPlanned, int creditsInDb, int parentsPendingActivation, boolean balanced) {}

    record RollbackReport(Map<String, Integer> deleted, Map<String, Integer> skipped, List<String> notes) {}

    record InviteReport(int emailed, int codeOnly, int alreadyActive) {}

    List<FieldInfo> fields();

    /**
     * File mẫu Excel sinh từ catalog trường (sheet Hướng dẫn + sheet rỗng cho từng loại). Không phụ thuộc tenant.
     * @param lang "vi" → tiếng Việt, còn lại tiếng Anh.
     */
    byte[] template(String lang);

    JobDetail createJob(MultipartFile file, String sourceSystem, Integer branchId, CallerContext ctx, Integer actorUserId);

    JobDetail getJob(Long jobId, CallerContext ctx);

    List<JobItem> listJobs(CallerContext ctx, int limit);

    /** Lịch sử phân trang, lọc theo trạng thái (null = tất cả), mới nhất trước. */
    Page<JobItem> jobHistory(CallerContext ctx, MigrationJob.Status status, int page, int size);

    /**
     * Xoá một lần chuyển CHƯA ghi gì vào hệ thống (DRAFT / MAPPED / PREVIEWED): kết quả xem trước, chỉnh sửa và file đã tải lên.
     * Lần đã chạy (RUNNING / DONE / FAILED / ROLLED_BACK) giữ lại để đối soát và hoàn tác.
     */
    void deleteJob(Long jobId, CallerContext ctx);

    /** Lưu mapping user sửa; remember=true → nhớ theo fingerprint cho file lần sau. */
    JobDetail updateMapping(Long jobId, Mapping mapping, boolean remember, CallerContext ctx);

    /** Chạy khô toàn bộ file → migration_rows (PREVIEW) + summary. */
    JobDetail preview(Long jobId, CallerContext ctx);

    /** Bắt đầu ghi (nền). strict → từ chối nếu preview còn lỗi. */
    JobDetail run(Long jobId, boolean strict, CallerContext ctx);

    /**
     * @param code lọc theo nguyên nhân (tên {@code MigrationMessage}); {@code "UNCLASSIFIED"} = dòng cũ chưa có mã; null = tất cả.
     */
    Page<RowView> rows(Long jobId, MigrationRow.Phase phase, MigrationRow.Status status, String code, int page, int size, CallerContext ctx);

    /** Giá trị hiện tại (file + chỉnh sửa) của các trường trong 1 dòng nguồn, để dựng form sửa. Chỉ khi job đang chờ nhập. */
    EditableRow sourceRow(Long jobId, String sheet, int rowNo, CallerContext ctx);

    /**
     * Lưu chỉnh sửa cho 1 dòng nguồn rồi kiểm lại ĐÚNG dòng đó (không chạy lại cả file). Giá trị rỗng = xoá trường.
     * Chỉ khi job đang chờ nhập (PREVIEWED). Chỉnh sửa có hiệu lực cả khi ghi thật.
     */
    RowFixResult fixRow(Long jobId, String sheet, int rowNo, Map<String, String> values, CallerContext ctx);

    /** Gom dòng ERROR của pha mặc định (preview, hoặc commit khi đã chạy) theo nguyên nhân. */
    ErrorSummary errorSummary(Long jobId, CallerContext ctx);

    /** File gốc + cột Kết quả/Lý do theo pha preview. {@code lang} = "vi" → tiếng Việt, còn lại tiếng Anh. */
    byte[] annotatedFile(Long jobId, String lang, CallerContext ctx);

    ReconcileReport reconcile(Long jobId, CallerContext ctx);

    RollbackReport rollback(Long jobId, CallerContext ctx);

    /** Phát lại link kích hoạt cho PH tạo bởi job (có email); PH không email → đếm để in mã. */
    InviteReport inviteParents(Long jobId, CallerContext ctx, Integer actorUserId);
}
