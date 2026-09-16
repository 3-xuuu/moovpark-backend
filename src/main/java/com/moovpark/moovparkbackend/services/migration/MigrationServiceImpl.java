package com.moovpark.moovparkbackend.services.migration;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.MigrationJob;
import com.moovpark.moovparkbackend.models.MigrationMapping;
import com.moovpark.moovparkbackend.models.MigrationRow;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ExternalReferenceRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.MigrationJobRepository;
import com.moovpark.moovparkbackend.repositories.MigrationMappingRepository;
import com.moovpark.moovparkbackend.repositories.MigrationRowRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassScanLogRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.AccountActivationService;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.TeacherManagementService;
import com.moovpark.moovparkbackend.services.migration.MigrationEngine.ParsedRow;
import com.moovpark.moovparkbackend.services.migration.MigrationEngine.State;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.Mapping;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.SheetMapping;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.SheetProfile;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.Summary;
import com.moovpark.moovparkbackend.utils.ExcelImportSupport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Workbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Xem {@link MigrationService}. Transaction:
 * <ul>
 *   <li>createJob / updateMapping / preview: 1 transaction (preview KHÔNG ghi domain, chỉ migration_rows).</li>
 *   <li>run: @Async, mỗi chunk {@value #CHUNK} dòng nguồn = 1 transaction (TransactionTemplate). Không ôm
 *       cả file trong 1 tx: 20k dòng giữ lock hàng chục phút, và rollback theo job đã có đường riêng.</li>
 *   <li>rollback: 1 transaction, đi ngược thứ tự tạo, bỏ qua bản ghi đã phát sinh dữ liệu (điểm danh,
 *       thẻ đã quét, hoá đơn đã trả).</li>
 * </ul>
 * File nguồn lưu đĩa app ({@code app.migration.storage-dir}), xoá sau {@code app.migration.retention-days}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MigrationServiceImpl implements MigrationService {

    static final int CHUNK = 200;
    static final int MAX_ROWS = 50_000;
    static final int MAX_FILE_MB = 20;

    private final MigrationJobRepository jobRepository;
    private final MigrationRowRepository rowRepository;
    private final MigrationMappingRepository mappingRepository;
    private final ExternalReferenceRepository externalReferenceRepository;
    private final MigrationEngine engine;
    private final AiServiceClient aiServiceClient;
    private final AccountActivationService activationService;
    private final TeacherManagementService teacherManagementService;
    private final PartnerRepository partnerRepository;
    private final TenantLanguageService tenantLanguageService;
    private final ParentRepository parentRepository;
    private final StudentRepository studentRepository;
    private final StudentClassRepository studentClassRepository;
    private final ClassRepository classRepository;
    private final AttendanceRepository attendanceRepository;
    private final RegistrationRequestRepository registrationRequestRepository;
    private final TuitionChargeRepository tuitionChargeRepository;
    private final MoovPassKeyRepository moovPassKeyRepository;
    private final MoovPassScanLogRepository scanLogRepository;
    private final LeadRepository leadRepository;
    private final UserRepository userRepository;
    private final PlatformTransactionManager transactionManager;
    private final ObjectMapper objectMapper;

    @Value("${app.migration.storage-dir:${java.io.tmpdir}/moovpark-migration}")
    private String storageDir;

    @Value("${app.migration.retention-days:30}")
    private int retentionDays;

    @Value("${app.migration.ai-mapping:true}")
    private boolean aiMapping;

    @Value("${app.migration.stale-after-minutes:30}")
    private int staleAfterMinutes;

    // ═══════════════════════════ Catalog ═══════════════════════════

    @Override
    public List<FieldInfo> fields() {
        List<FieldInfo> out = new ArrayList<>();
        for (MigrationField f : MigrationField.values()) out.add(new FieldInfo(f.key, f.entity.name(), f.labelVi, f.labelEn));
        return out;
    }

    // ═══════════════════════════ Create / read ═══════════════════════════

    @Override
    @Transactional
    public JobDetail createJob(MultipartFile file, String sourceSystem, Integer branchId, CallerContext ctx, Integer actorUserId) {
        requireRootAdmin(ctx);
        if (file == null || file.isEmpty()) throw new BusinessException("Please choose a file.");
        String name = file.getOriginalFilename() == null ? "upload.xlsx" : file.getOriginalFilename();
        String lower = name.toLowerCase();
        if (!(lower.endsWith(".xlsx") || lower.endsWith(".xls") || lower.endsWith(".csv"))) {
            throw new BusinessException("Only .xlsx, .xls or .csv files are accepted.");
        }
        ExcelImportSupport.assertFileSize(file, MAX_FILE_MB, "File is too large (max " + MAX_FILE_MB + " MB).");
        if (branchId != null && !partnerRepository.existsByIdAndParentId(branchId, ctx.rootId())) {
            throw new BusinessException("Branch does not belong to this center.");
        }
        if (jobRepository.existsByRootPartnerIdAndStatus(ctx.rootId(), MigrationJob.Status.RUNNING)) {
            throw new BusinessException("Another migration is still running. Wait for it to finish.");
        }

        byte[] bytes;
        try { bytes = file.getBytes(); } catch (IOException e) { throw new BusinessException("Cannot read the uploaded file."); }

        List<SheetProfile> profiles;
        try (Workbook wb = MigrationWorkbook.open(bytes, name)) {
            profiles = MigrationWorkbook.profile(wb);
        } catch (IOException | RuntimeException e) {
            throw new BusinessException("Could not read the file. Make sure it is a real Excel/CSV file.");
        }
        if (profiles.isEmpty()) throw new BusinessException("No data rows were found in the file.");
        int total = profiles.stream().mapToInt(SheetProfile::rowCount).sum();
        if (total > MAX_ROWS) throw new BusinessException("File has " + total + " rows — max " + MAX_ROWS + " per migration. Split it.");

        String fp = MigrationWorkbook.fingerprint(profiles);
        String effectiveSource = sourceSystem == null || sourceSystem.isBlank()
                ? "excel:" + fp.substring(0, Math.min(24, fp.length()))
                : sourceSystem.trim();

        MigrationJob job = jobRepository.save(MigrationJob.builder()
                .rootPartnerId(ctx.rootId()).branchId(branchId).actorUserId(actorUserId)
                .sourceSystem(effectiveSource)
                .status(MigrationJob.Status.DRAFT).fileName(name).fileSha256(sha256(bytes))
                .progressTotal(total).build());

        // Lưu file để preview/run đọc lại (stateless HTTP; file 20MB không nhét vào DB).
        try {
            Path dir = Paths.get(storageDir);
            Files.createDirectories(dir);
            Path target = dir.resolve("job-" + job.getId() + "-" + safeName(name));
            Files.write(target, bytes);
            job.setStoragePath(target.toString());
        } catch (IOException e) {
            throw new BusinessException("Could not store the uploaded file on the server.");
        }

        // Mapping: nhớ theo fingerprint → AI → heuristic.
        Mapping mapping = mappingRepository.findByRootPartnerIdAndHeaderFingerprint(ctx.rootId(), fp)
                .map(m -> {
                    m.setLastUsedAt(LocalDateTime.now());
                    Mapping remembered = readJson(m.getMappingJson(), Mapping.class);
                    if (remembered != null) remembered.origin = "REMEMBERED";
                    return remembered;
                })
                .orElse(null);
        if (mapping == null) {
            mapping = MigrationHeaderMatcher.heuristic(profiles);
            if (aiMapping) mapping = mergeAiMapping(mapping, profiles, ctx.rootId());
        }
        // Sample cells may contain child/parent PII. Keep them in memory for this
        // response only; persist headers and row counts, never raw sample values.
        job.setSheetsJson(writeJson(withoutSamples(profiles)));
        job.setMappingJson(writeJson(mapping));
        job.setStatus(MigrationJob.Status.MAPPED);
        return toDetail(jobRepository.save(job), profiles);
    }

    /** AI đề xuất → đè lên heuristic ở cột AI tự tin hơn (≥0.7). Lỗi AI → giữ heuristic, ghi warning. */
    private Mapping mergeAiMapping(Mapping base, List<SheetProfile> profiles, Integer partnerId) {
        try {
            List<Map<String, Object>> sheets = new ArrayList<>();
            for (SheetProfile p : profiles) sheets.add(Map.of("name", p.name(), "headers", p.headers()));
            List<Map<String, String>> catalog = new ArrayList<>();
            for (MigrationField f : MigrationField.values()) catalog.add(Map.of("key", f.key, "label", f.labelEn));
            // Warnings của AI hiện thẳng cho admin → viết bằng ngôn ngữ giao diện của trung tâm.
            String lang = tenantLanguageService.uiLangFor(partnerId);
            JsonNode res = aiServiceClient.mapColumns(Map.of("partnerId", partnerId, "lang", lang == null ? "en" : lang, "sheets", sheets, "fields", catalog));
            if (res == null || !res.has("sheets")) return base;
            for (JsonNode sheet : res.get("sheets")) {
                String name = sheet.path("name").asText();
                SheetMapping sm = base.sheets.get(name);
                if (sm == null) continue;
                for (JsonNode col : sheet.path("columns")) {
                    int idx = col.path("index").asInt(-1);
                    String target = col.path("target").asText(null);
                    double conf = col.path("confidence").asDouble(0);
                    if (idx < 0 || target == null || MigrationField.fromKey(target) == null) continue;
                    String k = String.valueOf(idx);
                    if (!sm.columns.containsKey(k) || conf >= 0.7) {
                        sm.columns.put(k, target);
                        sm.confidence.put(k, conf);
                    }
                }
                for (JsonNode w : sheet.path("warnings")) base.warnings.add(name + ": " + w.asText());
                sm.entity = MigrationHeaderMatcher.guessEntity(sm);
            }
            base.origin = "AI";
        } catch (RuntimeException e) {
            log.warn("AI column mapping unavailable, keeping heuristic: {}", e.getMessage());
            base.warnings.add("AI mapping unavailable — heuristic suggestions only.");
        }
        return base;
    }

    @Override
    @Transactional(readOnly = true)
    public JobDetail getJob(Long jobId, CallerContext ctx) {
        requireRootAdmin(ctx);
        return toDetail(load(jobId, ctx));
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobItem> listJobs(CallerContext ctx, int limit) {
        requireRootAdmin(ctx);
        return jobRepository.findByRootPartnerIdOrderByCreatedAtDesc(ctx.rootId(), PageRequest.of(0, Math.max(1, Math.min(limit, 100))))
                .stream().map(j -> new JobItem(j.getId(), j.getStatus(), j.getFileName(), j.getSourceSystem(), j.getBranchId(),
                        readJson(j.getSummaryJson(), Summary.class), j.getCreatedAt(), j.getFinishedAt())).toList();
    }

    // ═══════════════════════════ Mapping / preview ═══════════════════════════

    @Override
    @Transactional
    public JobDetail updateMapping(Long jobId, Mapping mapping, boolean remember, CallerContext ctx) {
        requireRootAdmin(ctx);
        MigrationJob job = load(jobId, ctx);
        if (job.getStatus() == MigrationJob.Status.RUNNING || job.getStatus() == MigrationJob.Status.DONE) {
            throw new BusinessException("Mapping cannot change after the migration has run.");
        }
        if (mapping == null || mapping.sheets == null) throw new BusinessException("Mapping is required.");
        for (SheetMapping sm : mapping.sheets.values()) {
            for (String v : sm.columns.values()) if (MigrationField.fromKey(v) == null) throw new BusinessException("Unknown target field: " + v);
            for (String k : sm.constants.keySet()) if (MigrationField.fromKey(k) == null) throw new BusinessException("Unknown target field: " + k);
        }
        mapping.origin = "MANUAL";
        job.setMappingJson(writeJson(mapping));
        job.setStatus(MigrationJob.Status.MAPPED);
        job.setSummaryJson(null);
        rowRepository.deleteByJobIdAndPhase(job.getId(), MigrationRow.Phase.PREVIEW);
        if (remember) {
            List<SheetProfile> profiles = readJson(job.getSheetsJson(), new TypeReference<List<SheetProfile>>() {});
            String fp = MigrationWorkbook.fingerprint(profiles);
            MigrationMapping m = mappingRepository.findByRootPartnerIdAndHeaderFingerprint(ctx.rootId(), fp)
                    .orElseGet(() -> MigrationMapping.builder().rootPartnerId(ctx.rootId()).headerFingerprint(fp).build());
            m.setMappingJson(job.getMappingJson());
            m.setSourceSystem(job.getSourceSystem());
            m.setLastUsedAt(LocalDateTime.now());
            mappingRepository.save(m);
        }
        return toDetail(jobRepository.save(job));
    }

    @Override
    @Transactional
    public JobDetail preview(Long jobId, CallerContext ctx) {
        requireRootAdmin(ctx);
        MigrationJob job = load(jobId, ctx);
        if (job.getStatus() == MigrationJob.Status.RUNNING) throw new BusinessException("Migration is running.");
        if (job.getStatus() == MigrationJob.Status.DONE) throw new BusinessException("Migration already ran.");

        List<SheetProfile> profiles = readJson(job.getSheetsJson(), new TypeReference<List<SheetProfile>>() {});
        Mapping mapping = readJson(job.getMappingJson(), Mapping.class);
        List<ParsedRow> rows;
        try (Workbook wb = openStored(job)) {
            rows = engine.parse(profiles, mapping, wb);
        } catch (IOException e) {
            throw new BusinessException("Stored file is no longer available — upload it again.");
        }
        rowRepository.deleteByJobIdAndPhase(job.getId(), MigrationRow.Phase.PREVIEW);
        State state = engine.newState(job, false);
        engine.preloadUsernames(state, rows);
        Summary summary = new Summary();
        summary.totalRows = rows.size();
        List<MigrationRow> buffer = new ArrayList<>();
        Totals totals = new Totals();
        for (ParsedRow r : rows) {
            List<MigrationRow> res = engine.process(state, r, summary);
            buffer.addAll(res);
            totals.accumulate(summary, r, res);
            if (buffer.size() >= 500) { rowRepository.saveAll(buffer); buffer.clear(); }
        }
        if (!buffer.isEmpty()) rowRepository.saveAll(buffer);
        totals.applyTo(summary);
        job.setSummaryJson(writeJson(summary));
        job.setProgressTotal(rows.size());
        job.setProgressDone(0);
        job.setStatus(MigrationJob.Status.PREVIEWED);
        return toDetail(jobRepository.save(job));
    }

    // ═══════════════════════════ Run (async, chunked) ═══════════════════════════

    @Override
    @Transactional
    public JobDetail run(Long jobId, boolean strict, CallerContext ctx) {
        requireRootAdmin(ctx);
        MigrationJob job = load(jobId, ctx);
        if (job.getStatus() != MigrationJob.Status.PREVIEWED) throw new BusinessException("Run a preview first.");
        if (jobRepository.existsByRootPartnerIdAndStatus(ctx.rootId(), MigrationJob.Status.RUNNING)) {
            throw new BusinessException("Another migration is still running.");
        }
        Summary preview = readJson(job.getSummaryJson(), Summary.class);
        if (strict && preview != null && preview.errors > 0) {
            throw new BusinessException("Preview still has " + preview.errors + " error rows. Fix the file/mapping or run without strict mode.");
        }
        job.setStrict(strict);
        job.setStatus(MigrationJob.Status.RUNNING);
        job.setStartedAt(LocalDateTime.now());
        job.setHeartbeatAt(LocalDateTime.now());
        job.setProgressDone(0);
        job.setErrorMessage(null);
        jobRepository.saveAndFlush(job);
        // Never start the worker before RUNNING is durably committed. Starting it
        // inside the transaction can race with rollback/commit on another thread.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    self().runAsync(job.getId());
                } catch (RuntimeException ex) {
                    jobRepository.findById(job.getId()).ifPresent(j -> {
                        j.setStatus(MigrationJob.Status.FAILED);
                        j.setFinishedAt(LocalDateTime.now());
                        j.setErrorMessage("Migration worker could not be scheduled: " + ex.getMessage());
                        jobRepository.save(j);
                    });
                    log.error("Could not schedule migration job {}", job.getId(), ex);
                }
            }
        });
        return toDetail(job);
    }

    /** Self-proxy để @Async có hiệu lực khi gọi từ trong cùng bean. */
    private MigrationServiceImpl self() {
        return selfRef == null ? this : selfRef;
    }
    private MigrationServiceImpl selfRef;
    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    void setSelfRef(MigrationServiceImpl selfRef) { this.selfRef = selfRef; }

    @Async("migrationExecutor")
    public void runAsync(Long jobId) {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        MigrationJob job = tx.execute(s -> jobRepository.findById(jobId).orElse(null));
        if (job == null || job.getStatus() != MigrationJob.Status.RUNNING) return;
        try {
            List<SheetProfile> profiles = readJson(job.getSheetsJson(), new TypeReference<List<SheetProfile>>() {});
            Mapping mapping = readJson(job.getMappingJson(), Mapping.class);
            List<ParsedRow> rows;
            try (Workbook wb = openStored(job)) {
                rows = engine.parse(profiles, mapping, wb);
            }
            State state = tx.execute(s -> { State st = engine.newState(job, true); engine.preloadUsernames(st, rows); return st; });
            tx.execute(s -> rowRepository.deleteByJobIdAndPhase(jobId, MigrationRow.Phase.COMMIT));
            Summary summary = new Summary();
            summary.totalRows = rows.size();
            // Cùng cách tính với preview: summary_json COMMIT đè lên bản preview, nên phải mang theo
            // totalDue/totalCredits/totalPaid — không thì reconcile đọc "dự kiến 0" và báo lệch oan.
            Totals totals = new Totals();
            int done = 0;
            for (int i = 0; i < rows.size(); i += CHUNK) {
                Boolean stillRunning = tx.execute(s -> jobRepository.findById(jobId)
                        .map(j -> {
                            if (j.getStatus() != MigrationJob.Status.RUNNING) return false;
                            j.setHeartbeatAt(LocalDateTime.now());
                            jobRepository.save(j);
                            return true;
                        })
                        .orElse(false));
                if (!Boolean.TRUE.equals(stillRunning)) {
                    log.warn("Stopping migration worker for job {} because it is no longer RUNNING", jobId);
                    return;
                }
                List<ParsedRow> chunk = rows.subList(i, Math.min(rows.size(), i + CHUNK));
                for (ParsedRow r : chunk) {
                    // 1 dòng nguồn = 1 transaction: lỗi dòng không kéo cả chunk, và lenient vẫn ghi dòng tốt.
                    List<MigrationRow> res;
                    try {
                        res = tx.execute(s -> engine.process(state, r, summary));
                    } catch (RuntimeException ex) {
                        if (job.isStrict()) throw ex;
                        res = List.of(MigrationRow.builder().jobId(jobId).phase(MigrationRow.Phase.COMMIT)
                                .sheet(r.sheet()).rowNo(r.rowNo()).entityType(r.entity().name())
                                .status(MigrationRow.Status.ERROR).message(ex.getMessage()).build());
                        summary.inc(r.entity(), "ERROR");
                    }
                    final List<MigrationRow> toSave = res;
                    tx.execute(s -> rowRepository.saveAll(toSave));
                    totals.accumulate(summary, r, res);
                }
                done += chunk.size();
                final int progress = done;
                tx.execute(s -> { jobRepository.findById(jobId).ifPresent(j -> {
                    j.setProgressDone(progress);
                    j.setHeartbeatAt(LocalDateTime.now());
                    jobRepository.save(j);
                }); return null; });
            }
            totals.applyTo(summary);
            final String summaryJson = writeJson(summary);
            tx.execute(s -> {
                jobRepository.findById(jobId).ifPresent(j -> {
                    if (j.getStatus() != MigrationJob.Status.RUNNING) return;
                    j.setSummaryJson(summaryJson);
                    j.setStatus(MigrationJob.Status.DONE);
                    j.setHeartbeatAt(LocalDateTime.now());
                    j.setFinishedAt(LocalDateTime.now());
                    jobRepository.save(j);
                });
                return null;
            });
        } catch (Exception ex) {
            log.error("Migration job {} failed: {}", jobId, ex.getMessage(), ex);
            final String msg = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
            Boolean failedByWorker = tx.execute(s -> jobRepository.findById(jobId).map(j -> {
                    if (j.getStatus() != MigrationJob.Status.RUNNING) return false;
                    j.setStatus(MigrationJob.Status.FAILED);
                    j.setHeartbeatAt(LocalDateTime.now());
                    j.setErrorMessage(msg);
                    j.setFinishedAt(LocalDateTime.now());
                    jobRepository.save(j);
                    return true;
                }).orElse(false));
            // Strict: dừng ở lỗi đầu tiên → hoàn tác phần đã ghi để không để lại nửa dữ liệu.
            if (job.isStrict() && Boolean.TRUE.equals(failedByWorker)) {
                try { tx.execute(s -> doRollback(jobRepository.findById(jobId).orElseThrow())); }
                catch (RuntimeException e) { log.error("Auto-rollback of job {} failed: {}", jobId, e.getMessage()); }
            }
        }
    }

    // ═══════════════════════════ Rows / annotated ═══════════════════════════

    @Override
    @Transactional(readOnly = true)
    public Page<MigrationRow> rows(Long jobId, MigrationRow.Phase phase, MigrationRow.Status status, int page, int size, CallerContext ctx) {
        requireRootAdmin(ctx);
        MigrationJob job = load(jobId, ctx);
        PageRequest pr = PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 500)));
        MigrationRow.Phase ph = phase == null ? (job.getStatus() == MigrationJob.Status.DONE || job.getStatus() == MigrationJob.Status.FAILED
                ? MigrationRow.Phase.COMMIT : MigrationRow.Phase.PREVIEW) : phase;
        return status == null ? rowRepository.findByJobIdAndPhaseOrderByIdAsc(job.getId(), ph, pr)
                : rowRepository.findByJobIdAndPhaseAndStatusOrderByIdAsc(job.getId(), ph, status, pr);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] annotatedFile(Long jobId, CallerContext ctx) {
        requireRootAdmin(ctx);
        MigrationJob job = load(jobId, ctx);
        MigrationRow.Phase ph = job.getStatus() == MigrationJob.Status.DONE || job.getStatus() == MigrationJob.Status.FAILED
                ? MigrationRow.Phase.COMMIT : MigrationRow.Phase.PREVIEW;
        Map<String, Map<Integer, ExcelImportSupport.Annotation>> bySheet = new HashMap<>();
        for (MigrationRow r : rowRepository.findByJobIdAndPhaseOrderByIdAsc(job.getId(), ph)) {
            Map<Integer, ExcelImportSupport.Annotation> m = bySheet.computeIfAbsent(r.getSheet() == null ? "" : r.getSheet(), k -> new LinkedHashMap<>());
            ExcelImportSupport.Annotation prev = m.get(r.getRowNo());
            // Nhiều dòng kết quả / 1 dòng nguồn → giữ trạng thái xấu nhất + nối lý do.
            String status = worst(prev == null ? null : prev.status(), r.getStatus().name());
            String msg = (prev == null ? "" : prev.message() + " | ") + r.getEntityType() + ": " + r.getMessage();
            m.put(r.getRowNo(), new ExcelImportSupport.Annotation(status, msg));
        }
        try (Workbook wb = openStored(job)) {
            ExcelImportSupport.annotate(wb, bySheet, "Result", "Reason");
            return ExcelImportSupport.toBytes(wb, "Could not build the annotated file.");
        } catch (IOException e) {
            throw new BusinessException("Stored file is no longer available.");
        }
    }

    /**
     * Cộng dồn lỗi/trùng + tổng tiền/buổi cho summary — dùng chung preview và run để 2 bản
     * summary_json cùng hình dạng. Nợ/buổi CHỈ tính dòng CREATE (đối soát so với DB được);
     * "đã đóng" chỉ để hiển thị nên cộng mọi dòng nguồn có số.
     */
    private static final class Totals {
        BigDecimal due = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;
        int credits = 0;

        void accumulate(Summary summary, ParsedRow r, List<MigrationRow> res) {
            for (MigrationRow m : res) {
                if (m.getStatus() == MigrationRow.Status.ERROR) summary.errors++;
                if (m.getStatus() == MigrationRow.Status.DUPLICATE) summary.duplicates++;
                if (m.getStatus() != MigrationRow.Status.CREATE) continue;
                if ("BALANCE".equals(m.getEntityType())) due = due.add(MigrationNormalizer.parseMoney(r.get(MigrationField.BALANCE_DUE)).filter(v -> v.signum() > 0).orElse(BigDecimal.ZERO));
                if ("CREDITS".equals(m.getEntityType())) credits += Math.max(0, MigrationNormalizer.parseInt(r.get(MigrationField.CREDITS_REMAINING)).orElse(0));
            }
            paid = paid.add(MigrationNormalizer.parseMoney(r.get(MigrationField.BALANCE_PAID)).filter(v -> v.signum() > 0).orElse(BigDecimal.ZERO));
        }

        void applyTo(Summary summary) {
            summary.totalDue = due.toPlainString();
            summary.totalPaid = paid.toPlainString();
            summary.totalCredits = credits;
        }
    }

    private static String worst(String a, String b) {
        List<String> order = List.of("CREATE", "LINK", "SKIPPED", "DUPLICATE", "ERROR");
        if (a == null) return b;
        return order.indexOf(b) > order.indexOf(a) ? b : a;
    }

    // ═══════════════════════════ Reconcile ═══════════════════════════

    @Override
    @Transactional(readOnly = true)
    public ReconcileReport reconcile(Long jobId, CallerContext ctx) {
        requireRootAdmin(ctx);
        MigrationJob job = load(jobId, ctx);
        Summary preview = readJson(job.getSummaryJson(), Summary.class);
        List<MigrationRow> committed = rowRepository.findByJobIdAndPhaseAndStatusAndTargetIdIsNotNullOrderByIdDesc(
                job.getId(), MigrationRow.Phase.COMMIT, MigrationRow.Status.CREATE);
        Map<String, int[]> counts = new LinkedHashMap<>(); // entity → [created, existing]
        BigDecimal dueInDb = BigDecimal.ZERO; int creditsInDb = 0; int pending = 0;
        for (MigrationEntity e : MigrationEntity.values()) if (e != MigrationEntity.LOCATION) counts.put(e.name(), new int[2]);
        for (MigrationRow r : committed) {
            int[] c = counts.computeIfAbsent(r.getEntityType(), k -> new int[2]);
            c[0]++;
            boolean exists = switch (r.getTargetType()) {
                case "PARENT" -> {
                    Optional<Parent> p = parentRepository.findById(r.getTargetId());
                    if (p.isPresent() && p.get().getUserId() != null) {
                        User u = userRepository.findById(p.get().getUserId()).orElse(null);
                        if (u != null && !Boolean.TRUE.equals(u.getIsActive())) pending++;
                    }
                    yield p.isPresent();
                }
                case "STUDENT" -> studentRepository.existsById(r.getTargetId());
                case "CLASS" -> classRepository.existsById(r.getTargetId());
                case "TEACHER" -> r.getTargetId() != null;
                case "LEAD" -> leadRepository.existsById(r.getTargetId());
                case "BALANCE" -> {
                    Optional<TuitionCharge> tc = tuitionChargeRepository.findById(r.getTargetId());
                    if (tc.isPresent()) dueInDb = dueInDb.add(tc.get().getTotalAmount());
                    yield tc.isPresent();
                }
                case "CREDITS" -> {
                    Optional<MoovPassKey> k = moovPassKeyRepository.findById(r.getTargetId());
                    if (k.isPresent()) creditsInDb += k.get().getTotalSessions();
                    yield k.isPresent();
                }
                case "ENROLLMENT" -> true;
                default -> true;
            };
            if (exists) c[1]++;
        }
        // "Dự kiến" = số CREATE ở pha PREVIEW (còn lưu sau khi run) — so với pha COMMIT mới có nghĩa;
        // summary_json lúc này đã là bản COMMIT nên không dùng byEntity của nó làm kỳ vọng.
        Map<String, Integer> plannedByEntity = new HashMap<>();
        for (Object[] row : rowRepository.countByEntityAndStatus(job.getId(), MigrationRow.Phase.PREVIEW)) {
            if (MigrationRow.Status.CREATE.equals(row[1])) plannedByEntity.merge(String.valueOf(row[0]), ((Number) row[2]).intValue(), Integer::sum);
        }
        List<ReconcileLine> lines = new ArrayList<>();
        for (Map.Entry<String, int[]> e : counts.entrySet()) {
            int planned = plannedByEntity.getOrDefault(e.getKey(), 0);
            lines.add(new ReconcileLine(e.getKey(), planned, e.getValue()[0], e.getValue()[1], e.getValue()[0] - e.getValue()[1]));
        }
        String duePlanned = preview == null || preview.totalDue == null ? "0" : preview.totalDue;
        boolean balanced = lines.stream().allMatch(l -> l.missing() == 0)
                && new BigDecimal(duePlanned).compareTo(dueInDb) == 0
                && (preview == null || preview.totalCredits == creditsInDb);
        return new ReconcileReport(lines, duePlanned, dueInDb.toPlainString(),
                preview == null ? 0 : preview.totalCredits, creditsInDb, pending, balanced);
    }

    // ═══════════════════════════ Rollback ═══════════════════════════

    @Override
    @Transactional
    public RollbackReport rollback(Long jobId, CallerContext ctx) {
        requireRootAdmin(ctx);
        MigrationJob job = load(jobId, ctx);
        if (job.getStatus() != MigrationJob.Status.DONE && job.getStatus() != MigrationJob.Status.FAILED) {
            throw new BusinessException("Only a finished or failed migration can be rolled back.");
        }
        if (job.getFinishedAt() != null && job.getFinishedAt().plusDays(7).isBefore(LocalDateTime.now())) {
            throw new BusinessException("Rollback window (7 days) has passed.");
        }
        return doRollback(job);
    }

    /** Đi ngược thứ tự tạo: credits → balance → enrollment → student → parent → class → teacher → lead. */
    private RollbackReport doRollback(MigrationJob job) {
        Map<String, Integer> deleted = new LinkedHashMap<>();
        Map<String, Integer> skipped = new LinkedHashMap<>();
        List<String> notes = new ArrayList<>();
        List<MigrationRow> created = rowRepository.findByJobIdAndPhaseAndStatusAndTargetIdIsNotNullOrderByIdDesc(
                job.getId(), MigrationRow.Phase.COMMIT, MigrationRow.Status.CREATE);
        List<String> order = List.of("CREDITS", "BALANCE", "ENROLLMENT", "STUDENT", "PARENT", "CLASS", "TEACHER", "LEAD");
        for (String type : order) {
            for (MigrationRow r : created) {
                if (!type.equals(r.getTargetType())) continue;
                boolean ok;
                try {
                    ok = rollbackOne(r, notes);
                } catch (RuntimeException ex) {
                    ok = false;
                    notes.add(type + " #" + r.getTargetId() + ": " + ex.getMessage());
                }
                if (ok) {
                    deleted.merge(type, 1, Integer::sum);
                    // Keep idempotency references for records that rollback had to
                    // preserve because they already have attendance/payment/activity.
                    externalReferenceRepository.deleteByJobAndTarget(
                            job.getId(), r.getTargetType(), r.getTargetId());
                } else {
                    skipped.merge(type, 1, Integer::sum);
                }
            }
        }
        job.setStatus(MigrationJob.Status.ROLLED_BACK);
        job.setRolledBackAt(LocalDateTime.now());
        jobRepository.save(job);
        return new RollbackReport(deleted, skipped, notes);
    }

    private boolean rollbackOne(MigrationRow r, List<String> notes) {
        Integer id = r.getTargetId();
        switch (r.getTargetType()) {
            case "CREDITS" -> {
                if (scanLogRepository.existsByMoovPassKeyId(id)) { notes.add("MoovPass #" + id + " already scanned — kept."); return false; }
                moovPassKeyRepository.deleteById(id);
                return true;
            }
            case "BALANCE" -> {
                Optional<TuitionCharge> tc = tuitionChargeRepository.findById(id);
                if (tc.isEmpty()) return true;
                if (tc.get().getStatus() == TuitionChargeStatus.PAID || tc.get().getInvoiceId() != null) {
                    notes.add("Charge #" + id + " already paid — kept."); return false;
                }
                Integer regId = tc.get().getRegistrationRequestId();
                tuitionChargeRepository.deleteById(id);
                if (regId != null && !moovPassKeyRepository.existsByRegistrationRequestId(regId)) registrationRequestRepository.deleteById(regId);
                return true;
            }
            case "ENROLLMENT" -> {
                // target = classId; studentId nằm ở dòng STUDENT cùng sheet/rowNo → tìm theo cặp.
                Optional<MigrationRow> studentRow = rowRepository.findByJobIdAndPhaseOrderByIdAsc(r.getJobId(), MigrationRow.Phase.COMMIT).stream()
                        .filter(x -> "STUDENT".equals(x.getTargetType()) && java.util.Objects.equals(x.getSheet(), r.getSheet()) && x.getRowNo() == r.getRowNo() && x.getTargetId() != null)
                        .findFirst();
                if (studentRow.isEmpty()) return false;
                int studentId = studentRow.get().getTargetId();
                if (!attendanceRepository.findByStudentId(studentId).isEmpty()) { notes.add("Student #" + studentId + " has attendance — enrollment kept."); return false; }
                studentClassRepository.findByStudentIdAndClassId(studentId, id).ifPresent(studentClassRepository::delete);
                return true;
            }
            case "STUDENT" -> {
                if (!attendanceRepository.findByStudentId(id).isEmpty()) { notes.add("Student #" + id + " has attendance — kept."); return false; }
                if (!studentClassRepository.findByStudentId(id).isEmpty()) { notes.add("Student #" + id + " still enrolled — kept."); return false; }
                if (!registrationRequestRepository.findByStudentId(id).isEmpty()) { notes.add("Student #" + id + " has registrations — kept."); return false; }
                studentRepository.deleteById(id);
                return true;
            }
            case "PARENT" -> {
                Optional<Parent> p = parentRepository.findById(id);
                if (p.isEmpty()) return true;
                boolean hasStudents = studentRepository.findDedupeTuplesByRootTenantId(p.get().getPartnerId()).stream()
                        .anyMatch(t -> t[2] != null && Integer.valueOf(id).equals(t[2]));
                if (hasStudents) { notes.add("Parent #" + id + " still has students — kept."); return false; }
                Integer userId = p.get().getUserId();
                parentRepository.deleteById(id);
                if (userId != null) userRepository.deleteById(userId);
                return true;
            }
            case "CLASS" -> {
                if (!studentClassRepository.findByClassId(id).isEmpty()) { notes.add("Class #" + id + " still has students — kept."); return false; }
                classRepository.deleteById(id);
                return true;
            }
            case "TEACHER" -> {
                // Có User + có thể đã được gán lớp → chỉ tắt, không xoá.
                teacherManagementService.toggleStatus(id, false, jobRootId(r));
                notes.add("Teacher #" + id + " deactivated (not deleted).");
                return true;
            }
            case "LEAD" -> { leadRepository.deleteById(id); return true; }
            default -> { return false; }
        }
    }

    private Integer jobRootId(MigrationRow r) {
        return jobRepository.findById(r.getJobId()).map(MigrationJob::getRootPartnerId).orElse(null);
    }

    // ═══════════════════════════ Invite parents ═══════════════════════════

    @Override
    @Transactional
    public InviteReport inviteParents(Long jobId, CallerContext ctx, Integer actorUserId) {
        requireRootAdmin(ctx);
        MigrationJob job = load(jobId, ctx);
        int emailed = 0, codeOnly = 0, active = 0;
        for (MigrationRow r : rowRepository.findByJobIdAndPhaseAndStatusAndTargetIdIsNotNullOrderByIdDesc(
                job.getId(), MigrationRow.Phase.COMMIT, MigrationRow.Status.CREATE)) {
            if (!"PARENT".equals(r.getTargetType())) continue;
            Parent p = parentRepository.findById(r.getTargetId()).orElse(null);
            if (p == null || p.getUserId() == null) continue;
            User u = userRepository.findById(p.getUserId()).orElse(null);
            if (u == null) continue;
            if (Boolean.TRUE.equals(u.getIsActive())) { active++; continue; }
            if (u.getEmail() != null && !u.getEmail().isBlank()) { activationService.issue(u, actorUserId); emailed++; }
            else codeOnly++;
        }
        return new InviteReport(emailed, codeOnly, active);
    }

    // ═══════════════════════════ Housekeeping ═══════════════════════════

    /** Release jobs abandoned by a crashed/restarted worker so the tenant is not blocked forever. */
    @Scheduled(fixedDelayString = "${app.migration.stale-scan-ms:60000}", initialDelayString = "${app.migration.stale-scan-ms:60000}")
    @Transactional
    public void failStaleRunningJobs() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(Math.max(5, staleAfterMinutes));
        for (MigrationJob job : jobRepository.findStaleRunning(MigrationJob.Status.RUNNING, cutoff)) {
            job.setStatus(MigrationJob.Status.FAILED);
            job.setFinishedAt(LocalDateTime.now());
            job.setErrorMessage("Migration worker stopped before completion. Review committed rows and roll back or retry.");
            jobRepository.save(job);
            log.error("Marked stale migration job {} as FAILED (last heartbeat: {})", job.getId(), job.getHeartbeatAt());
        }
    }

    /** Xoá file nguồn sau retention (cam kết với khách: file không nằm mãi trên server). */
    @Scheduled(cron = "${app.migration.cleanup-cron:0 30 4 * * *}")
    @Transactional
    public void cleanupStoredFiles() {
        for (MigrationJob job : jobRepository.findByStoragePathIsNotNullAndCreatedAtBefore(LocalDateTime.now().minusDays(retentionDays))) {
            try { Files.deleteIfExists(Paths.get(job.getStoragePath())); } catch (IOException ignored) { /* best effort */ }
            job.setStoragePath(null);
            jobRepository.save(job);
        }
    }

    // ═══════════════════════════ Helpers ═══════════════════════════

    private MigrationJob load(Long jobId, CallerContext ctx) {
        return jobRepository.findByIdAndRootPartnerId(jobId, ctx.rootId())
                .orElseThrow(() -> new ResourceNotFoundException("Migration job not found: " + jobId));
    }

    /** §6 plan: chỉ OWNER root hoặc ADMIN root (staff role ADMIN) được chuyển dữ liệu. */
    private static void requireRootAdmin(CallerContext ctx) {
        if (!ctx.isRootNode()) throw new BusinessException("Data migration is only available at the center (root) level.");
        boolean admin = ctx.isOwner() || (ctx.role() != null && "ADMIN".equals(ctx.role().name()));
        if (!admin) throw new BusinessException("Only the center owner or an admin can run a data migration.");
    }

    private Workbook openStored(MigrationJob job) throws IOException {
        if (job.getStoragePath() == null) throw new IOException("no stored file");
        byte[] bytes = Files.readAllBytes(Paths.get(job.getStoragePath()));
        return MigrationWorkbook.open(bytes, job.getFileName());
    }

    private List<SheetProfile> withoutSamples(List<SheetProfile> profiles) {
        if (profiles == null) return null;
        return profiles.stream()
                .map(p -> new SheetProfile(p.index(), p.name(), p.headerRow(), p.headers(), List.of(), p.rowCount()))
                .toList();
    }

    /** Reload samples only while the user is reviewing mapping; they are never stored in the database. */
    private List<SheetProfile> profilesForDetail(MigrationJob job) {
        List<SheetProfile> stored = readJson(job.getSheetsJson(), new TypeReference<List<SheetProfile>>() {});
        if (job.getStatus() != MigrationJob.Status.MAPPED || job.getStoragePath() == null) return stored;
        try (Workbook wb = openStored(job)) {
            return MigrationWorkbook.profile(wb);
        } catch (IOException | RuntimeException e) {
            log.warn("Could not reload mapping samples for migration job {}: {}", job.getId(), e.getMessage());
            return stored;
        }
    }

    private JobDetail toDetail(MigrationJob j) {
        return toDetail(j, profilesForDetail(j));
    }

    private JobDetail toDetail(MigrationJob j, List<SheetProfile> sheets) {
        return new JobDetail(j.getId(), j.getStatus(), j.isStrict(), j.getSourceSystem(), j.getBranchId(), j.getFileName(),
                sheets,
                readJson(j.getMappingJson(), Mapping.class), readJson(j.getSummaryJson(), Summary.class),
                j.getProgressDone(), j.getProgressTotal(), j.getErrorMessage(),
                j.getCreatedAt(), j.getStartedAt(), j.getFinishedAt(), j.getRolledBackAt());
    }

    private <T> T readJson(String json, Class<T> type) {
        if (json == null || json.isBlank()) return null;
        try { return objectMapper.readValue(json, type); } catch (Exception e) { return null; }
    }

    private <T> T readJson(String json, TypeReference<T> type) {
        if (json == null || json.isBlank()) return null;
        try { return objectMapper.readValue(json, type); } catch (Exception e) { return null; }
    }

    private String writeJson(Object o) {
        try { return objectMapper.writeValueAsString(o); } catch (Exception e) { throw new BusinessException("Could not serialize migration data."); }
    }

    private static String sha256(byte[] bytes) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder sb = new StringBuilder(64);
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { return null; }
    }

    private static String safeName(String name) {
        String n = name.replaceAll("[^A-Za-z0-9._-]", "_");
        return n.length() > 80 ? n.substring(n.length() - 80) : n;
    }
}
