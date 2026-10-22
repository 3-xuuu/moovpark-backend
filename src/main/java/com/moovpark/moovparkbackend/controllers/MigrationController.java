package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.MigrationJob;
import com.moovpark.moovparkbackend.models.MigrationRow;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.Mapping;
import com.moovpark.moovparkbackend.services.migration.MigrationService;
import com.moovpark.moovparkbackend.services.migration.MigrationService.EditableRow;
import com.moovpark.moovparkbackend.services.migration.MigrationService.ErrorSummary;
import com.moovpark.moovparkbackend.services.migration.MigrationService.FieldInfo;
import com.moovpark.moovparkbackend.services.migration.MigrationService.InviteReport;
import com.moovpark.moovparkbackend.services.migration.MigrationService.JobDetail;
import com.moovpark.moovparkbackend.services.migration.MigrationService.JobItem;
import com.moovpark.moovparkbackend.services.migration.MigrationService.ReconcileReport;
import com.moovpark.moovparkbackend.services.migration.MigrationService.RollbackReport;
import com.moovpark.moovparkbackend.services.migration.MigrationService.RowFixResult;
import com.moovpark.moovparkbackend.services.migration.MigrationService.RowView;
import com.moovpark.moovparkbackend.utils.ExcelImportSupport;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Migration Center — chuyển dữ liệu từ phần mềm/Excel cũ (docs/MIGRATION_CENTER_PLAN.md đợt B).
 * Đường /api/partner/migration/** nằm trong CORE_SCHOOL_ROUTES; quyền OWNER/ADMIN root chốt ở service.
 */
@RestController
@RequestMapping("/api/partner/migration")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
@Tag(name = "Partner - Migration Center")
public class MigrationController {

    private final MigrationService migrationService;
    private final CallerContextService callerContextService;

    public record MappingRequest(Mapping mapping, boolean remember) {}
    public record RunRequest(Boolean strict) {}

    @Operation(summary = "Target field catalog for the column-mapping UI")
    @GetMapping("/fields")
    public ResponseEntity<List<FieldInfo>> fields() {
        return ResponseEntity.ok(migrationService.fields());
    }

    @Operation(summary = "Excel template generated from the field catalog: a Guide sheet + one empty sheet per data type")
    @GetMapping("/template")
    public ResponseEntity<byte[]> template(@RequestParam(required = false) String lang) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"moovpark-migration-template.xlsx\"")
                .contentType(MediaType.parseMediaType(ExcelImportSupport.XLSX_CONTENT_TYPE))
                .body(migrationService.template(lang));
    }

    @Operation(summary = "Recent migration jobs of this center")
    @GetMapping("/jobs")
    public ResponseEntity<List<JobItem>> list(@RequestParam(defaultValue = "30") int limit,
                                              @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(migrationService.listJobs(ctx(user), limit));
    }

    @Operation(summary = "Paged job history, optionally filtered by status")
    @GetMapping("/jobs/history")
    public ResponseEntity<Page<JobItem>> history(@RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size,
                                                 @RequestParam(required = false) MigrationJob.Status status,
                                                 @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(migrationService.jobHistory(ctx(user), status, page, size));
    }

    @Operation(summary = "Delete a migration that has not imported anything yet (draft / mapped / previewed)")
    @DeleteMapping("/jobs/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal User user) {
        migrationService.deleteJob(id, ctx(user));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Upload any xlsx/xls/csv → sheets detected + suggested mapping (remembered → AI → heuristic)")
    @PostMapping(value = "/jobs", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<JobDetail> create(@RequestPart("file") MultipartFile file,
                                            @RequestParam(required = false) String sourceSystem,
                                            @RequestParam(required = false) Integer branchId,
                                            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(migrationService.createJob(file, sourceSystem, branchId, ctx(user), user.getId()));
    }

    @GetMapping("/jobs/{id}")
    public ResponseEntity<JobDetail> get(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(migrationService.getJob(id, ctx(user)));
    }

    @Operation(summary = "Save the user-reviewed mapping (optionally remember it for files with the same headers)")
    @PutMapping("/jobs/{id}/mapping")
    public ResponseEntity<JobDetail> mapping(@PathVariable Long id, @RequestBody MappingRequest req,
                                             @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(migrationService.updateMapping(id, req.mapping(), req.remember(), ctx(user)));
    }

    @Operation(summary = "Dry-run the whole file → per-row report + summary (writes nothing)")
    @PostMapping("/jobs/{id}/preview")
    public ResponseEntity<JobDetail> preview(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(migrationService.preview(id, ctx(user)));
    }

    @Operation(summary = "Start writing in the background (strict = refuse when preview has errors)")
    @PostMapping("/jobs/{id}/run")
    public ResponseEntity<JobDetail> run(@PathVariable Long id, @RequestBody(required = false) RunRequest req,
                                         @AuthenticationPrincipal User user) {
        boolean strict = req == null || req.strict() == null || req.strict();
        return ResponseEntity.ok(migrationService.run(id, strict, ctx(user)));
    }

    @Operation(summary = "Per-row results (phase defaults to COMMIT once run, else PREVIEW)")
    @GetMapping("/jobs/{id}/rows")
    public ResponseEntity<Page<RowView>> rows(@PathVariable Long id,
                                              @RequestParam(required = false) MigrationRow.Phase phase,
                                              @RequestParam(required = false) MigrationRow.Status status,
                                              @RequestParam(required = false) String code,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "100") int size,
                                              @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(migrationService.rows(id, phase, status, code, page, size, ctx(user)));
    }

    public record RowFixRequest(String sheet, int rowNo, java.util.Map<String, String> values) {}

    @Operation(summary = "Current values (file + user edits) of one source row's fields, to build the fix-in-place form")
    @GetMapping("/jobs/{id}/source-row")
    public ResponseEntity<EditableRow> sourceRow(@PathVariable Long id, @RequestParam(required = false) String sheet,
                                                 @RequestParam int rowNo, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(migrationService.sourceRow(id, sheet, rowNo, ctx(user)));
    }

    @Operation(summary = "Fix one source row in place: save the edit, re-check that row only, return the new results + summary")
    @PatchMapping("/jobs/{id}/rows/fix")
    public ResponseEntity<RowFixResult> fixRow(@PathVariable Long id, @RequestBody RowFixRequest req,
                                               @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(migrationService.fixRow(id, req.sheet(), req.rowNo(), req.values(), ctx(user)));
    }

    @Operation(summary = "ERROR rows grouped by cause (code × entity) with a few sample rows each")
    @GetMapping("/jobs/{id}/errors/summary")
    public ResponseEntity<ErrorSummary> errorSummary(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(migrationService.errorSummary(id, ctx(user)));
    }

    @Operation(summary = "Original file annotated with Result/Reason columns per sheet")
    @GetMapping("/jobs/{id}/annotated")
    public ResponseEntity<byte[]> annotated(@PathVariable Long id, @RequestParam(required = false) String lang,
                                            @AuthenticationPrincipal User user) {
        byte[] body = migrationService.annotatedFile(id, lang, ctx(user));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"moovpark-migration-" + id + "-annotated.xlsx\"")
                .contentType(MediaType.parseMediaType(ExcelImportSupport.XLSX_CONTENT_TYPE))
                .body(body);
    }

    @Operation(summary = "Reconcile planned vs written vs still-existing (counts, total due, credits)")
    @GetMapping("/jobs/{id}/reconcile")
    public ResponseEntity<ReconcileReport> reconcile(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(migrationService.reconcile(id, ctx(user)));
    }

    @Operation(summary = "Undo everything this job created (7-day window; records with activity are kept)")
    @PostMapping("/jobs/{id}/rollback")
    public ResponseEntity<RollbackReport> rollback(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(migrationService.rollback(id, ctx(user)));
    }

    @Operation(summary = "Re-send activation links to parents created by this job (code-only parents are counted)")
    @PostMapping("/jobs/{id}/invite-parents")
    public ResponseEntity<InviteReport> invite(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(migrationService.inviteParents(id, ctx(user), user.getId()));
    }

    private CallerContext ctx(User user) {
        return callerContextService.resolve(user);
    }
}
