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
                     int progressDone, int progressTotal, String errorMessage,
                     LocalDateTime createdAt, LocalDateTime startedAt, LocalDateTime finishedAt, LocalDateTime rolledBackAt) {}

    record JobItem(Long id, MigrationJob.Status status, String fileName, String sourceSystem, Integer branchId, Summary summary,
                   LocalDateTime createdAt, LocalDateTime finishedAt) {}

    record FieldInfo(String key, String entity, String labelVi, String labelEn) {}

    /** Kết quả đối soát: từng thực thể — kỳ vọng (COMMIT CREATE) vs còn tồn tại trong DB. */
    record ReconcileLine(String entity, int planned, int created, int existing, int missing) {}
    record ReconcileReport(List<ReconcileLine> lines, String totalDuePlanned, String totalDueInDb,
                           int creditsPlanned, int creditsInDb, int parentsPendingActivation, boolean balanced) {}

    record RollbackReport(Map<String, Integer> deleted, Map<String, Integer> skipped, List<String> notes) {}

    record InviteReport(int emailed, int codeOnly, int alreadyActive) {}

    List<FieldInfo> fields();

    JobDetail createJob(MultipartFile file, String sourceSystem, Integer branchId, CallerContext ctx, Integer actorUserId);

    JobDetail getJob(Long jobId, CallerContext ctx);

    List<JobItem> listJobs(CallerContext ctx, int limit);

    /** Lưu mapping user sửa; remember=true → nhớ theo fingerprint cho file lần sau. */
    JobDetail updateMapping(Long jobId, Mapping mapping, boolean remember, CallerContext ctx);

    /** Chạy khô toàn bộ file → migration_rows (PREVIEW) + summary. */
    JobDetail preview(Long jobId, CallerContext ctx);

    /** Bắt đầu ghi (nền). strict → từ chối nếu preview còn lỗi. */
    JobDetail run(Long jobId, boolean strict, CallerContext ctx);

    Page<MigrationRow> rows(Long jobId, MigrationRow.Phase phase, MigrationRow.Status status, int page, int size, CallerContext ctx);

    /** File gốc + cột Kết quả/Lý do theo pha preview. */
    byte[] annotatedFile(Long jobId, CallerContext ctx);

    ReconcileReport reconcile(Long jobId, CallerContext ctx);

    RollbackReport rollback(Long jobId, CallerContext ctx);

    /** Phát lại link kích hoạt cho PH tạo bởi job (có email); PH không email → đếm để in mã. */
    InviteReport inviteParents(Long jobId, CallerContext ctx, Integer actorUserId);
}
