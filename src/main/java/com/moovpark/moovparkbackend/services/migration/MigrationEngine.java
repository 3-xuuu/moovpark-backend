package com.moovpark.moovparkbackend.services.migration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.CreateTeacherRequest;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ExternalReference;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.MigrationJob;
import com.moovpark.moovparkbackend.models.MigrationRow;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.LeadSource;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ExternalReferenceRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.MoovPassKeyService;
import com.moovpark.moovparkbackend.services.ParentProvisioningService;
import com.moovpark.moovparkbackend.services.TeacherManagementService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.Mapping;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.SheetMapping;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.SheetProfile;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.Summary;
import com.moovpark.moovparkbackend.services.migration.MigrationNormalizer.DateOrder;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import com.moovpark.moovparkbackend.utils.PhoneCanonicalizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Workbook;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Bộ máy Migration Center: file đã map → thực thể MoovOS (docs/MIGRATION_CENTER_PLAN.md B2–B4).
 *
 * <p>Hai bước tách bạch để service kiểm soát transaction:
 * <ol>
 *   <li>{@link #parse}: đọc toàn bộ workbook theo mapping → danh sách {@link ParsedRow}
 *       (đã chuẩn hoá, đã sắp theo thứ tự phụ thuộc GV → lớp → HS → lead). Không chạm DB.</li>
 *   <li>{@link #process}: xử lý 1 dòng với {@link State} (cache tenant + những gì vừa tạo trong
 *       job). commit=false → chỉ phân loại; commit=true → ghi DB. Service gom N dòng / 1 transaction.</li>
 * </ol>
 *
 * <p>Khoá idempotency (chạy lại cùng file = 0 tạo mới): mã cũ qua external_reference_map,
 * rồi khoá tự nhiên (SĐT E.164 / email / tên+DOB+PH / tên lớp / email GV / SĐT lead).
 *
 * <p>Quy tắc SOURCE_FORMATS §7: Family nhiều contact → contact 1 = Parent, còn lại vào
 * description_json.secondaryContacts; balance âm = ghi chú; cột không map được KHÔNG mất
 * (description_json.imported); membership/autopay không chuyển.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MigrationEngine {

    private final ParentRepository parentRepository;
    private final StudentRepository studentRepository;
    private final StudentClassRepository studentClassRepository;
    private final ClassRepository classRepository;
    private final TeacherRepository teacherRepository;
    private final StaffRepository staffRepository;
    private final LeadRepository leadRepository;
    private final UserRepository userRepository;
    private final PartnerRepository partnerRepository;
    private final RegistrationRequestRepository registrationRequestRepository;
    private final TuitionChargeRepository tuitionChargeRepository;
    private final ExternalReferenceRepository externalReferenceRepository;
    private final ParentProvisioningService parentProvisioningService;
    private final TeacherManagementService teacherManagementService;
    private final MoovPassKeyService moovPassKeyService;
    private final ObjectMapper objectMapper;
    private final PlanQuotaValidator quotaValidator;

    // ═══════════════════════════ Parse ═══════════════════════════

    /** 1 dòng nguồn đã chuẩn hoá. extras = cột không map (giữ nguyên header → giá trị). */
    public record ParsedRow(String sheet, int rowNo, MigrationEntity entity,
                            Map<MigrationField, String> values, Map<String, String> extras,
                            DateOrder dateOrder) {
        String get(MigrationField f) { return values.getOrDefault(f, ""); }
        boolean has(MigrationField f) { return !get(f).isBlank(); }
    }

    public List<ParsedRow> parse(List<SheetProfile> profiles, Mapping mapping, Workbook wb) {
        return parse(profiles, mapping, wb, Map.of());
    }

    /** Khoá của một dòng nguồn trong bảng chỉnh sửa: sheet + số dòng. */
    public static String editKey(String sheet, int rowNo) {
        return (sheet == null ? "" : sheet) + "\u0000" + rowNo;
    }

    /** Phủ chỉnh sửa lên giá trị đã đọc: giá trị rỗng = xoá trường, còn lại ghi đè. */
    static void applyEdit(Map<MigrationField, String> values, Map<MigrationField, String> edit) {
        for (Map.Entry<MigrationField, String> e : edit.entrySet()) {
            if (e.getValue() == null || e.getValue().isBlank()) values.remove(e.getKey());
            else values.put(e.getKey(), e.getValue().trim());
        }
    }

    /**
     * @param edits chỉnh sửa người dùng gõ tay, khoá theo {@link #editKey}. Phủ SAU khi đọc file và TRƯỚC khi xét "dòng
     *              có gì để nhập không", nên thêm giá trị vào dòng thiếu dữ liệu cũng có hiệu lực.
     */
    public List<ParsedRow> parse(List<SheetProfile> profiles, Mapping mapping, Workbook wb,
                                 Map<String, Map<MigrationField, String>> edits) {
        List<ParsedRow> out = new ArrayList<>();
        for (SheetProfile p : profiles) {
            SheetMapping sm = mapping.sheets.get(p.name());
            if (sm == null || sm.skip) continue;
            Map<Integer, MigrationField> cols = new HashMap<>();
            for (Map.Entry<String, String> e : sm.columns.entrySet()) {
                MigrationField f = MigrationField.fromKey(e.getValue());
                if (f != null) cols.put(Integer.parseInt(e.getKey()), f);
            }
            Map<MigrationField, String> constants = new EnumMap<>(MigrationField.class);
            for (Map.Entry<String, String> e : sm.constants.entrySet()) {
                MigrationField f = MigrationField.fromKey(e.getKey());
                if (f != null && e.getValue() != null && !e.getValue().isBlank()) constants.put(f, e.getValue().trim());
            }
            MigrationEntity forced = parseEntity(sm.entity);

            // Dò thứ tự ngày theo CỘT (không theo country — PSE One VN dùng MM/DD).
            DateOrder order = parseOrder(sm.dateOrder);
            if (order == DateOrder.AUTO) {
                List<String> dateValues = new ArrayList<>();
                MigrationWorkbook.forEachRow(wb, p, r -> {
                    for (Map.Entry<Integer, MigrationField> c : cols.entrySet()) {
                        if (isDateField(c.getValue()) && c.getKey() < r.cells().size()) dateValues.add(r.cells().get(c.getKey()));
                    }
                });
                DateOrder detected = MigrationNormalizer.detectDateOrder(dateValues);
                order = detected == DateOrder.AUTO ? DateOrder.DMY : detected;
            }
            final DateOrder effOrder = order;

            MigrationWorkbook.forEachRow(wb, p, r -> {
                Map<MigrationField, String> values = new EnumMap<>(constants);
                Map<String, String> extras = new LinkedHashMap<>();
                for (int i = 0; i < r.cells().size(); i++) {
                    String v = r.cells().get(i);
                    if (v == null || v.isBlank()) continue;
                    MigrationField f = cols.get(i);
                    if (f == null) {
                        String header = i < p.headers().size() ? p.headers().get(i) : ("col" + i);
                        if (!header.isBlank()) extras.put(header, v);
                    } else if (f == MigrationField.PARENT_SECONDARY && values.containsKey(f)) {
                        values.put(f, values.get(f) + " / " + v); // nhiều cột liên hệ phụ → gộp
                    } else {
                        values.put(f, v.trim());
                    }
                }
                Map<MigrationField, String> edit = edits.get(editKey(p.name(), r.rowNo()));
                if (edit != null) applyEdit(values, edit);
                // Dòng chỉ có cột KHÔNG map (vd STT) = dòng trống với mục đích import → bỏ qua, không báo lỗi.
                boolean anyMapped = values.entrySet().stream().anyMatch(e -> !constants.containsKey(e.getKey()) || !constants.get(e.getKey()).equals(e.getValue()));
                if (!anyMapped) return;
                MigrationEntity entity = forced != null ? forced : resolveEntity(values);
                if (entity == null) return; // dòng không có gì để tạo (vd chỉ có cột phụ)
                out.add(new ParsedRow(r.sheet(), r.rowNo(), entity, values, extras, effOrder));
            });
        }
        // Thứ tự phụ thuộc: GV → lớp → HS (kèm PH/xếp lớp/nợ/buổi) → lead. Ổn định trong cùng thực thể.
        out.sort((a, b) -> a.entity().ordinal() != b.entity().ordinal()
                ? Integer.compare(a.entity().ordinal(), b.entity().ordinal())
                : (a.sheet().equals(b.sheet()) ? Integer.compare(a.rowNo(), b.rowNo()) : a.sheet().compareTo(b.sheet())));
        return out;
    }

    static MigrationEntity parseEntity(String s) {
        if (s == null || s.isBlank() || "AUTO".equalsIgnoreCase(s)) return null;
        try { return MigrationEntity.valueOf(s.toUpperCase()); } catch (IllegalArgumentException e) { return null; }
    }

    private static DateOrder parseOrder(String s) {
        if (s == null) return DateOrder.AUTO;
        try { return DateOrder.valueOf(s.toUpperCase()); } catch (IllegalArgumentException e) { return DateOrder.AUTO; }
    }

    private static boolean isDateField(MigrationField f) {
        return f == MigrationField.STUDENT_DOB || f == MigrationField.ENROLLMENT_START
                || f == MigrationField.BALANCE_DUE_DATE || f == MigrationField.CREDITS_EXPIRY;
    }

    /** Thực thể chính của 1 dòng khi sheet để AUTO. */
    static MigrationEntity resolveEntity(Map<MigrationField, String> v) {
        boolean student = has(v, MigrationField.STUDENT_FULL_NAME) || has(v, MigrationField.STUDENT_FIRST_NAME)
                || has(v, MigrationField.STUDENT_LAST_NAME);
        if (student) return MigrationEntity.STUDENT;
        if (has(v, MigrationField.LEAD_STAGE) || has(v, MigrationField.LEAD_NOTE) || has(v, MigrationField.LEAD_SOURCE)) {
            return MigrationEntity.LEAD;
        }
        if (has(v, MigrationField.TEACHER_EMAIL) || has(v, MigrationField.TEACHER_FULL_NAME)) return MigrationEntity.TEACHER;
        if (has(v, MigrationField.CLASS_NAME)) return MigrationEntity.CLASS;
        if (has(v, MigrationField.PARENT_FULL_NAME) || has(v, MigrationField.PARENT_PHONE)) return MigrationEntity.LEAD;
        return null;
    }

    private static boolean has(Map<MigrationField, String> v, MigrationField f) {
        String s = v.get(f);
        return s != null && !s.isBlank();
    }

    // ═══════════════════════════ State ═══════════════════════════

    /** Cache 1 lượt chạy (preview hoặc commit): dữ liệu tenant + những gì job vừa tạo. */
    public final class State {
        final MigrationJob job;
        final int rootId;
        final Integer homeBranch;
        final String country;
        final String currency;
        final String sourceSystem;
        final boolean commit;

        final Map<String, Integer> parentByPhone = new HashMap<>();   // E.164 → parentId
        final Map<String, Integer> parentByEmail = new HashMap<>();
        final Map<String, Integer> parentByExt = new HashMap<>();     // mã cũ → parentId
        final Map<Integer, String> parentNameById = new HashMap<>();  // để message LINK nêu rõ gắn vào ai
        final Set<String> studentKeys = new HashSet<>();              // name|dob|parentId
        final Map<String, Integer> studentByExt = new HashMap<>();
        final Map<String, Integer> studentByKey = new HashMap<>();    // name|dob|parentId → id (để enroll/balance LINK)
        final Map<String, List<ClassEntity>> classByName = new HashMap<>();
        final Map<String, Integer> classByExt = new HashMap<>();
        final Map<String, Integer> teacherByEmail = new HashMap<>();
        final Map<String, Integer> staffByEmail = new HashMap<>();
        final Set<String> leadPhones = new HashSet<>();
        final Set<String> takenUsernames = new HashSet<>();
        final Map<Integer, String> zoneByName = new HashMap<>();      // norm(tên zone) → id (dùng ngược: name→id)
        final Map<String, Integer> zoneIdByName = new HashMap<>();
        /** Ref tạm cho PH/HS tạo trong preview (không có id thật) — "new:<n>". */
        int seq = 0;
        final Map<String, String> previewParentRef = new HashMap<>();  // khoá tự nhiên → ref
        final Map<String, String> previewClassRef = new HashMap<>();
        /** Lớp đã báo LINK trong job (1 dòng / 1 lớp, không lặp theo từng HS). */
        final Set<Integer> reportedClassLinks = new HashSet<>();
        /** Chỗ học viên còn lại theo gói (giảm dần khi job "tạo" HS mới); MAX_VALUE = không giới hạn. */
        int studentSlots = Integer.MAX_VALUE;
        int studentSlotsAtStart = Integer.MAX_VALUE;
        String planName = "";
        int studentLimit = -1;

        State(MigrationJob job, boolean commit) {
            this.job = job;
            this.rootId = job.getRootPartnerId();
            this.homeBranch = job.getBranchId();
            this.commit = commit;
            this.sourceSystem = job.getSourceSystem() == null || job.getSourceSystem().isBlank()
                    ? "excel" : job.getSourceSystem().trim().toLowerCase();
            Partner root = partnerRepository.findById(rootId).orElse(null);
            this.country = root == null ? null : root.getCountry();
            this.currency = CurrencyResolver.fromCountry(country);
        }

        int partnerForNew() { return homeBranch != null ? homeBranch : rootId; }
    }

    public State newState(MigrationJob job, boolean commit) {
        State s = new State(job, commit);
        PlanQuotaValidator.ResolvedQuota studentQuota = quotaValidator.resolve(QuotaResource.STUDENT, s.rootId);
        s.studentSlots = studentQuota.remaining();
        s.studentSlotsAtStart = s.studentSlots;
        s.planName = studentQuota.planDisplayName();
        s.studentLimit = studentQuota.limit();
        for (Parent p : parentRepository.findByPartnerId(s.rootId)) {
            PhoneCanonicalizer.toE164(p.getPhone(), s.country).ifPresent(e -> s.parentByPhone.putIfAbsent(e, p.getId()));
            if (p.getEmail() != null && !p.getEmail().isBlank()) s.parentByEmail.putIfAbsent(p.getEmail().trim().toLowerCase(), p.getId());
            if (p.getFullName() != null) s.parentNameById.put(p.getId(), p.getFullName());
        }
        for (Object[] t : studentRepository.findDedupeTuplesByRootTenantId(s.rootId)) {
            if (t[2] == null) continue;
            String key = studentKey((String) t[0], t[1] == null ? null : t[1].toString(), String.valueOf(t[2]));
            s.studentKeys.add(key);
        }
        for (ClassEntity c : classRepository.findByPartnerId(s.rootId)) {
            if (!c.isAcceptingEnrollments() || c.getClassName() == null) continue;
            s.classByName.computeIfAbsent(MigrationNormalizer.norm(c.getClassName()), k -> new ArrayList<>()).add(c);
        }
        for (Teacher t : teacherRepository.findByRootTenantId(s.rootId)) {
            if (t.getEmail() != null) s.teacherByEmail.put(t.getEmail().trim().toLowerCase(), t.getId());
        }
        for (Staff st : staffRepository.findActiveWithUserByPartnerId(s.rootId)) {
            if (st.getEmail() != null) s.staffByEmail.put(st.getEmail().trim().toLowerCase(), st.getId());
        }
        for (Lead l : leadRepository.findAllByRootScope(s.rootId)) {
            PhoneCanonicalizer.toE164(l.getParentPhone(), s.country).ifPresent(s.leadPhones::add);
        }
        for (Partner z : partnerRepository.findByParentId(s.rootId)) {
            s.zoneIdByName.put(MigrationNormalizer.norm(z.getName()), z.getId());
        }
        for (MigrationEntity et : List.of(MigrationEntity.PARENT, MigrationEntity.STUDENT, MigrationEntity.CLASS)) {
            for (ExternalReference r : externalReferenceRepository.findByRootPartnerIdAndSourceSystemAndEntityType(
                    s.rootId, s.sourceSystem, et.name())) {
                Map<String, Integer> target = switch (et) {
                    case PARENT -> s.parentByExt;
                    case STUDENT -> s.studentByExt;
                    default -> s.classByExt;
                };
                target.put(r.getExternalId().trim().toLowerCase(), r.getTargetId());
            }
        }
        return s;
    }

    /** Preload username đã bị chiếm cho mọi email/SĐT trong file — 1 query thay vì N. */
    public void preloadUsernames(State s, List<ParsedRow> rows) {
        Set<String> identities = new HashSet<>();
        for (ParsedRow r : rows) {
            String em = r.get(MigrationField.PARENT_EMAIL).trim().toLowerCase();
            if (!em.isEmpty()) identities.add(em);
            PhoneCanonicalizer.toE164(r.get(MigrationField.PARENT_PHONE), s.country).ifPresent(identities::add);
            String te = r.get(MigrationField.TEACHER_EMAIL).trim().toLowerCase();
            if (!te.isEmpty()) identities.add(te);
        }
        if (identities.isEmpty()) return;
        for (User u : userRepository.findByUsernameInOrEmailIn(identities, identities)) {
            if (u.getUsername() != null) s.takenUsernames.add(u.getUsername().trim().toLowerCase());
            if (u.getEmail() != null) s.takenUsernames.add(u.getEmail().trim().toLowerCase());
        }
    }

    private static String studentKey(String name, String dob, String parentRef) {
        return MigrationNormalizer.norm(name) + "|" + (dob == null ? "" : dob) + "|" + parentRef;
    }

    // ═══════════════════════════ Process ═══════════════════════════

    /** Kết quả xử lý 1 dòng nguồn: 1..n dòng kết quả (HS + PH + xếp lớp + nợ + buổi). */
    public List<MigrationRow> process(State s, ParsedRow r, Summary summary) {
        List<MigrationRow> out = new ArrayList<>();
        try {
            switch (r.entity()) {
                case TEACHER -> processTeacher(s, r, out);
                case CLASS -> processClass(s, r, out);
                case STUDENT -> processStudent(s, r, out);
                case LEAD -> processLead(s, r, out);
                default -> out.add(row(s, r, r.entity(), MigrationRow.Status.SKIPPED, null, MigrationMessage.UNSUPPORTED_ENTITY.msg()));
            }
        } catch (RuntimeException ex) {
            log.warn("Migration row failed: job={} sheet={} row={} : {}", s.job.getId(), r.sheet(), r.rowNo(), ex.getMessage());
            out.add(unexpectedErrorRow(s.job.getId(), s.commit ? MigrationRow.Phase.COMMIT : MigrationRow.Phase.PREVIEW, r, ex));
            if (s.commit) throw ex; // để chunk transaction rollback; service quyết định strict/lenient
        }
        for (MigrationRow m : out) {
            summary.inc(MigrationEntity.valueOf(m.getEntityType()), m.getStatus().name());
            if (MigrationMessage.STUDENT_QUOTA_EXCEEDED.name().equals(m.getCode())) {
                summary.quotaBlocked++;
                summary.planName = s.planName;
                summary.studentLimit = s.studentLimit;
                summary.studentSlotsLeft = s.studentSlotsAtStart;
            }
        }
        return out;
    }

    private MigrationRow row(State s, ParsedRow r, MigrationEntity entity, MigrationRow.Status status, String name, MigrationMessage.Msg msg) {
        return MigrationRow.builder()
                .jobId(s.job.getId())
                .phase(s.commit ? MigrationRow.Phase.COMMIT : MigrationRow.Phase.PREVIEW)
                .sheet(r.sheet()).rowNo(r.rowNo())
                .entityType(entity.name()).status(status).name(name)
                .message(msg.code().english(msg.params())).code(msg.code().name()).paramsJson(paramsJson(msg.params()))
                .build();
    }

    /**
     * Dòng ERROR cho lỗi ngoài dự kiến (ngoại lệ lúc ghi). Dùng chung với service khi 1 dòng sập ở chế độ lenient.
     * {@code detail} là thông điệp gốc của hệ thống — không dịch được nên đi nguyên văn qua mã UNEXPECTED.
     */
    public MigrationRow unexpectedErrorRow(Long jobId, MigrationRow.Phase phase, ParsedRow r, Throwable ex) {
        MigrationMessage.Msg msg = MigrationMessage.UNEXPECTED.msg("detail",
                ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage());
        return MigrationRow.builder()
                .jobId(jobId).phase(phase).sheet(r.sheet()).rowNo(r.rowNo())
                .entityType(r.entity().name()).status(MigrationRow.Status.ERROR)
                .message(msg.code().english(msg.params())).code(msg.code().name()).paramsJson(paramsJson(msg.params()))
                .build();
    }

    private String paramsJson(Map<String, String> params) {
        if (params.isEmpty()) return null;
        try { return objectMapper.writeValueAsString(params); } catch (Exception e) { return null; }
    }

    private MigrationRow created(MigrationRow m, String targetType, Integer targetId) {
        m.setTargetType(targetType);
        m.setTargetId(targetId);
        return m;
    }

    private void recordExternal(State s, MigrationEntity entity, String externalId, String targetType, Integer targetId) {
        if (!s.commit || externalId == null || externalId.isBlank() || targetId == null) return;
        String ext = externalId.trim();
        if (externalReferenceRepository.findByRootPartnerIdAndSourceSystemAndEntityTypeAndExternalId(
                s.rootId, s.sourceSystem, entity.name(), ext).isPresent()) return;
        externalReferenceRepository.save(ExternalReference.builder()
                .rootPartnerId(s.rootId).sourceSystem(s.sourceSystem).entityType(entity.name())
                .externalId(ext).targetType(targetType).targetId(targetId).jobId(s.job.getId()).build());
    }

    // ───────────────────────── Teacher ─────────────────────────

    private void processTeacher(State s, ParsedRow r, List<MigrationRow> out) {
        String email = r.get(MigrationField.TEACHER_EMAIL).trim().toLowerCase();
        String name = MigrationNormalizer.cleanName(r.get(MigrationField.TEACHER_FULL_NAME));
        if (email.isEmpty()) { out.add(row(s, r, MigrationEntity.TEACHER, MigrationRow.Status.ERROR, name, MigrationMessage.TEACHER_EMAIL_REQUIRED.msg())); return; }
        if (name.isEmpty()) { out.add(row(s, r, MigrationEntity.TEACHER, MigrationRow.Status.ERROR, email, MigrationMessage.TEACHER_NAME_REQUIRED.msg())); return; }
        Integer existing = s.teacherByEmail.get(email);
        if (existing != null) { out.add(created(row(s, r, MigrationEntity.TEACHER, MigrationRow.Status.LINK, name, MigrationMessage.TEACHER_REUSED.msg()), "TEACHER", existing)); return; }
        if (s.takenUsernames.contains(email)) { out.add(row(s, r, MigrationEntity.TEACHER, MigrationRow.Status.ERROR, name, MigrationMessage.EMAIL_TAKEN.msg())); return; }
        Integer id = null;
        if (s.commit) {
            teacherManagementService.createTeacher(new CreateTeacherRequest(name, email, null, null, null,
                    r.get(MigrationField.TEACHER_PHONE), null, null, null, null, null, null), null, null, null, s.rootId);
            id = teacherRepository.findByEmail(email).map(Teacher::getId).orElse(null);
            s.teacherByEmail.put(email, id);
        } else {
            s.teacherByEmail.put(email, -1);
        }
        s.takenUsernames.add(email);
        out.add(created(row(s, r, MigrationEntity.TEACHER, MigrationRow.Status.CREATE, name, MigrationMessage.TEACHER_NEW.msg()), "TEACHER", id));
    }

    // ───────────────────────── Class ─────────────────────────

    private void processClass(State s, ParsedRow r, List<MigrationRow> out) {
        String name = MigrationNormalizer.cleanName(r.get(MigrationField.CLASS_NAME));
        if (name.isEmpty()) { out.add(row(s, r, MigrationEntity.CLASS, MigrationRow.Status.ERROR, null, MigrationMessage.CLASS_NAME_REQUIRED.msg())); return; }
        resolveOrCreateClass(s, r, name, out, true);
    }

    /** @return classId (−1 ở preview khi vừa tạo), null nếu lỗi. */
    private Integer resolveOrCreateClass(State s, ParsedRow r, String name, List<MigrationRow> out, boolean reportLink) {
        String ext = r.get(MigrationField.CLASS_EXTERNAL_ID).trim().toLowerCase();
        if (!ext.isEmpty() && s.classByExt.containsKey(ext)) {
            Integer id = s.classByExt.get(ext);
            if (reportLink || s.reportedClassLinks.add(id)) out.add(created(row(s, r, MigrationEntity.CLASS, MigrationRow.Status.LINK, name, MigrationMessage.CLASS_MATCHED_BY_ID.msg()), "CLASS", id));
            return id;
        }
        int targetPartner = resolveLocation(s, r);
        List<ClassEntity> candidates = s.classByName.getOrDefault(MigrationNormalizer.norm(name), List.of());
        List<ClassEntity> inScope = candidates.stream().filter(c -> c.getPartnerId() == targetPartner).toList();
        if (inScope.isEmpty() && s.homeBranch == null) inScope = candidates; // root không chọn chi nhánh: khớp mọi zone nếu duy nhất
        if (inScope.size() == 1) {
            Integer id = inScope.get(0).getId();
            if (reportLink || s.reportedClassLinks.add(id)) out.add(created(row(s, r, MigrationEntity.CLASS, MigrationRow.Status.LINK, name, MigrationMessage.CLASS_REUSED.msg()), "CLASS", id));
            recordExternal(s, MigrationEntity.CLASS, ext, "CLASS", id);
            return id;
        }
        if (inScope.size() > 1) {
            out.add(row(s, r, MigrationEntity.CLASS, MigrationRow.Status.ERROR, name, MigrationMessage.CLASS_AMBIGUOUS.msg()));
            return null;
        }
        String previewRef = s.previewClassRef.get(MigrationNormalizer.norm(name) + "@" + targetPartner);
        if (previewRef != null) {
            if (reportLink) out.add(row(s, r, MigrationEntity.CLASS, MigrationRow.Status.DUPLICATE, name, MigrationMessage.CLASS_REPEATED.msg()));
            return -1;
        }
        Integer teacherId = null;
        String tEmail = r.get(MigrationField.CLASS_TEACHER_EMAIL).trim().toLowerCase();
        if (!tEmail.isEmpty()) {
            teacherId = s.teacherByEmail.get(tEmail);
            if (teacherId == null) { out.add(row(s, r, MigrationEntity.CLASS, MigrationRow.Status.ERROR, name, MigrationMessage.CLASS_TEACHER_NOT_FOUND.msg("email", tEmail))); return null; }
        }
        Integer id = -1;
        if (s.commit) {
            ClassEntity c = ClassEntity.builder()
                    .partnerId(targetPartner)
                    .className(name)
                    .capacity(MigrationNormalizer.parseInt(r.get(MigrationField.CLASS_CAPACITY)).orElse(null))
                    .numberOfSessions(MigrationNormalizer.parseInt(r.get(MigrationField.CLASS_SESSIONS)).orElse(null))
                    .teacherId(teacherId != null && teacherId > 0 ? teacherId : null)
                    .note(classNote(r))
                    .build();
            id = classRepository.save(c).getId();
            s.classByName.computeIfAbsent(MigrationNormalizer.norm(name), k -> new ArrayList<>()).add(c);
            recordExternal(s, MigrationEntity.CLASS, ext, "CLASS", id);
        } else {
            s.previewClassRef.put(MigrationNormalizer.norm(name) + "@" + targetPartner, "new:" + (++s.seq));
        }
        if (!ext.isEmpty()) s.classByExt.put(ext, id);
        out.add(created(row(s, r, MigrationEntity.CLASS, MigrationRow.Status.CREATE, name, MigrationMessage.CLASS_NEW.msg()), "CLASS", id));
        return id;
    }

    private static String classNote(ParsedRow r) {
        List<String> parts = new ArrayList<>();
        if (r.has(MigrationField.CLASS_LEVEL)) parts.add(r.get(MigrationField.CLASS_LEVEL));
        if (r.has(MigrationField.CLASS_SCHEDULE)) parts.add(r.get(MigrationField.CLASS_SCHEDULE));
        return parts.isEmpty() ? null : String.join(" · ", parts);
    }

    /** Cơ sở → zone theo tên; không khớp → chi nhánh job / root. */
    private int resolveLocation(State s, ParsedRow r) {
        String loc = r.get(MigrationField.LOCATION);
        if (!loc.isBlank()) {
            Integer z = s.zoneIdByName.get(MigrationNormalizer.norm(loc));
            if (z != null) return z;
        }
        return s.partnerForNew();
    }

    // ───────────────────────── Student (+ parent, enrollment, balance, credits) ─────────────────────────

    private void processStudent(State s, ParsedRow r, List<MigrationRow> out) {
        String studentName = MigrationNormalizer.joinName(r.get(MigrationField.STUDENT_FIRST_NAME),
                r.get(MigrationField.STUDENT_LAST_NAME), r.get(MigrationField.STUDENT_FULL_NAME));
        if (studentName.isBlank()) { out.add(row(s, r, MigrationEntity.STUDENT, MigrationRow.Status.ERROR, null, MigrationMessage.STUDENT_NAME_REQUIRED.msg())); return; }

        Optional<LocalDate> dob = Optional.empty();
        if (r.has(MigrationField.STUDENT_DOB)) {
            dob = MigrationNormalizer.parseDate(r.get(MigrationField.STUDENT_DOB), r.dateOrder());
            if (dob.isEmpty()) { out.add(row(s, r, MigrationEntity.STUDENT, MigrationRow.Status.ERROR, studentName, MigrationMessage.STUDENT_DOB_UNREADABLE.msg("value", r.get(MigrationField.STUDENT_DOB)))); return; }
        }

        // ── Parent ──
        ParentRef parent = resolveParent(s, r, studentName, out);
        if (parent == null) return;

        // ── Student: mã cũ → tên+DOB+PH ──
        String sExt = r.get(MigrationField.STUDENT_EXTERNAL_ID).trim().toLowerCase();
        String dobPart = dob.map(LocalDate::toString).orElse("");
        String key = studentKey(studentName, dobPart, parent.key());
        Integer studentId;
        if (!sExt.isEmpty() && s.studentByExt.containsKey(sExt)) {
            studentId = s.studentByExt.get(sExt);
            out.add(created(row(s, r, MigrationEntity.STUDENT, MigrationRow.Status.LINK, studentName, MigrationMessage.STUDENT_MATCHED_BY_ID.msg()), "STUDENT", studentId));
        } else if (s.studentKeys.contains(key)) {
            studentId = s.studentByKey.get(key);
            out.add(created(row(s, r, MigrationEntity.STUDENT, MigrationRow.Status.DUPLICATE, studentName,
                    MigrationMessage.STUDENT_DUPLICATE.msg()), "STUDENT", studentId));
            if (studentId == null) return; // trùng với HS đã có trước job → không biết id → dừng (không xếp lớp/nợ)
        } else {
            // Hạn mức học viên của gói: dòng vượt số chỗ còn lại bị chặn (cùng luật với import ở trang Học viên).
            if (s.studentSlots <= 0) {
                out.add(row(s, r, MigrationEntity.STUDENT, MigrationRow.Status.ERROR, studentName,
                        MigrationMessage.STUDENT_QUOTA_EXCEEDED.msg("plan", s.planName, "limit", String.valueOf(s.studentLimit))));
                return;
            }
            s.studentSlots--;
            studentId = -1;
            if (s.commit) {
                Student st = Student.builder()
                        .fullName(studentName)
                        .gender(MigrationNormalizer.parseGender(r.get(MigrationField.STUDENT_GENDER)))
                        .dateOfBirth(dob.orElse(null))
                        .status(MigrationNormalizer.parseStudentStatus(r.get(MigrationField.STUDENT_STATUS)))
                        .rootTenantId(s.rootId)
                        .branchId(resolveLocation(s, r) == s.rootId ? null : resolveLocation(s, r))
                        .parentId(parent.id())
                        .descriptionJson(descriptionJson(r, sExt))
                        .build();
                studentId = studentRepository.save(st).getId();
                recordExternal(s, MigrationEntity.STUDENT, sExt, "STUDENT", studentId);
            }
            s.studentKeys.add(key);
            s.studentByKey.put(key, studentId);
            if (!sExt.isEmpty()) s.studentByExt.put(sExt, studentId);
            out.add(created(row(s, r, MigrationEntity.STUDENT, MigrationRow.Status.CREATE, studentName, MigrationMessage.STUDENT_NEW.msg()), "STUDENT", studentId));
        }

        // ── Enrollment (cột lớp) ──
        Integer classId = null;
        if (r.has(MigrationField.CLASS_NAME)) {
            classId = resolveOrCreateClass(s, r, MigrationNormalizer.cleanName(r.get(MigrationField.CLASS_NAME)), out, false);
            if (classId == null) return;
            if (s.commit && studentId > 0 && classId > 0) {
                if (!studentClassRepository.existsByStudentIdAndClassId(studentId, classId)) {
                    LocalDate start = MigrationNormalizer.parseDate(r.get(MigrationField.ENROLLMENT_START), r.dateOrder()).orElse(null);
                    studentClassRepository.save(StudentClass.builder().studentId(studentId).classId(classId)
                            .registrationDate(start != null ? start.atStartOfDay() : LocalDateTime.now()).build());
                    out.add(created(row(s, r, MigrationEntity.ENROLLMENT, MigrationRow.Status.CREATE, studentName, MigrationMessage.ENROLLED.msg()), "ENROLLMENT", classId));
                } else {
                    out.add(row(s, r, MigrationEntity.ENROLLMENT, MigrationRow.Status.LINK, studentName, MigrationMessage.ENROLL_EXISTS.msg()));
                }
            } else {
                out.add(row(s, r, MigrationEntity.ENROLLMENT, MigrationRow.Status.CREATE, studentName, MigrationMessage.ENROLL_PENDING.msg()));
            }
        }

        // ── Balance (nợ đầu kỳ) + Credits (buổi còn) — cần lớp ──
        boolean wantsBalance = r.has(MigrationField.BALANCE_DUE);
        boolean wantsCredits = r.has(MigrationField.CREDITS_REMAINING);
        if (!wantsBalance && !wantsCredits) return;
        if (classId == null) {
            MigrationEntity e = wantsBalance ? MigrationEntity.BALANCE : MigrationEntity.CREDITS;
            out.add(row(s, r, e, MigrationRow.Status.SKIPPED, studentName, MigrationMessage.NEEDS_CLASS.msg()));
            return;
        }
        BigDecimal due = null;
        if (wantsBalance) {
            Optional<BigDecimal> parsed = MigrationNormalizer.parseMoney(r.get(MigrationField.BALANCE_DUE));
            if (parsed.isEmpty()) { out.add(row(s, r, MigrationEntity.BALANCE, MigrationRow.Status.ERROR, studentName, MigrationMessage.BALANCE_UNREADABLE.msg("value", r.get(MigrationField.BALANCE_DUE)))); return; }
            due = parsed.get();
        }
        Integer credits = null;
        if (wantsCredits) {
            Optional<Integer> parsed = MigrationNormalizer.parseInt(r.get(MigrationField.CREDITS_REMAINING));
            if (parsed.isEmpty() || parsed.get() < 0) { out.add(row(s, r, MigrationEntity.CREDITS, MigrationRow.Status.ERROR, studentName, MigrationMessage.CREDITS_UNREADABLE.msg("value", r.get(MigrationField.CREDITS_REMAINING)))); return; }
            credits = parsed.get();
        }
        if (!s.commit || studentId <= 0 || classId <= 0) {
            if (wantsBalance) out.add(row(s, r, MigrationEntity.BALANCE, due.signum() > 0 ? MigrationRow.Status.CREATE : MigrationRow.Status.SKIPPED, studentName,
                    due.signum() > 0 ? MigrationMessage.BALANCE_OPENING.msg("amount", due.toPlainString(), "currency", s.currency) : MigrationMessage.BALANCE_NOTE_ONLY.msg()));
            if (wantsCredits) out.add(row(s, r, MigrationEntity.CREDITS, credits > 0 ? MigrationRow.Status.CREATE : MigrationRow.Status.SKIPPED, studentName,
                    credits > 0 ? MigrationMessage.CREDITS_PLANNED.msg("n", String.valueOf(credits)) : MigrationMessage.CREDITS_NONE.msg()));
            return;
        }

        // Synthetic registration CONFIRMED (§1.6 plan) — giữ NOT NULL của tuition_charges, Collection Hub đọc như thường.
        RegistrationRequest reg = registrationRequestRepository.save(RegistrationRequest.builder()
                .studentId(studentId).classId(classId).parentId(parent.id()).partnerId(s.partnerForNew())
                .status(RegistrationStatus.CONFIRMED).requestedAt(LocalDateTime.now()).confirmedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now()).note("IMPORT migration job #" + s.job.getId()).build());

        if (wantsBalance) {
            if (due.signum() > 0) {
                BigDecimal paid = MigrationNormalizer.parseMoney(r.get(MigrationField.BALANCE_PAID)).orElse(BigDecimal.ZERO);
                TuitionCharge charge = tuitionChargeRepository.save(TuitionCharge.builder()
                        .partnerId(s.partnerForNew()).registrationRequestId(reg.getId()).studentId(studentId)
                        .parentId(parent.id()).classId(classId)
                        .classNameSnapshot(r.get(MigrationField.CLASS_NAME))
                        .planNameSnapshot("Opening balance (migrated)")
                        .baseAmount(due.add(paid.max(BigDecimal.ZERO))).discountAmount(paid.max(BigDecimal.ZERO))
                        .discountReason(paid.signum() > 0 ? "Paid before migration" : null)
                        .totalAmount(due).currencyCode(s.currency)
                        .dueDate(MigrationNormalizer.parseDate(r.get(MigrationField.BALANCE_DUE_DATE), r.dateOrder()).orElse(null))
                        .status(TuitionChargeStatus.DUE)
                        .note("Migrated opening balance, job #" + s.job.getId())
                        .createdBy(s.job.getActorUserId())
                        .build());
                out.add(created(row(s, r, MigrationEntity.BALANCE, MigrationRow.Status.CREATE, studentName, MigrationMessage.BALANCE_OPENING.msg("amount", due.toPlainString(), "currency", s.currency)), "BALANCE", charge.getId()));
            } else {
                out.add(row(s, r, MigrationEntity.BALANCE, MigrationRow.Status.SKIPPED, studentName, MigrationMessage.BALANCE_NOTE_ONLY.msg()));
            }
        }
        if (wantsCredits) {
            if (credits > 0) {
                List<Integer> ids = moovPassKeyService.issueBundledForRegistration(reg, credits);
                if (ids.isEmpty()) {
                    // Registration vừa tạo nên rỗng chỉ có thể là gói không có MoovPass.
                    out.add(row(s, r, MigrationEntity.CREDITS, MigrationRow.Status.SKIPPED, studentName, MigrationMessage.CREDITS_NO_PASS.msg("n", String.valueOf(credits))));
                } else {
                    out.add(created(row(s, r, MigrationEntity.CREDITS, MigrationRow.Status.CREATE, studentName, MigrationMessage.CREDITS_ISSUED.msg("n", String.valueOf(credits))),
                            "CREDITS", ids.get(0)));
                }
            } else {
                out.add(row(s, r, MigrationEntity.CREDITS, MigrationRow.Status.SKIPPED, studentName, MigrationMessage.CREDITS_NONE.msg()));
            }
        }
    }

    /** id thật (commit / PH có sẵn) hoặc −1 (preview vừa tạo); key = định danh ổn định để dedupe HS. */
    private record ParentRef(Integer id, String key) {}

    private ParentRef resolveParent(State s, ParsedRow r, String studentName, List<MigrationRow> out) {
        String email = r.get(MigrationField.PARENT_EMAIL).trim().toLowerCase();
        List<String> phones = MigrationNormalizer.splitPhones(r.get(MigrationField.PARENT_PHONE));
        String primaryPhone = phones.isEmpty() ? "" : MigrationNormalizer.restoreTrunkZero(phones.get(0), s.country);
        Optional<String> e164 = primaryPhone.isBlank() ? Optional.empty() : PhoneCanonicalizer.toE164(primaryPhone, s.country);
        String pExt = r.get(MigrationField.PARENT_EXTERNAL_ID).trim().toLowerCase();
        String parentName = MigrationNormalizer.cleanName(r.get(MigrationField.PARENT_FULL_NAME));

        if (!primaryPhone.isBlank() && e164.isEmpty()) {
            out.add(row(s, r, MigrationEntity.PARENT, MigrationRow.Status.ERROR, studentName, MigrationMessage.PARENT_PHONE_UNREADABLE.msg("value", primaryPhone)));
            return null;
        }
        if (!email.isEmpty() && !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            out.add(row(s, r, MigrationEntity.PARENT, MigrationRow.Status.ERROR, studentName, MigrationMessage.PARENT_EMAIL_INVALID.msg("value", email)));
            return null;
        }

        Integer existing = null; String matchedBy = null;
        if (!pExt.isEmpty()) { existing = s.parentByExt.get(pExt); matchedBy = "old ID"; }
        if (existing == null && e164.isPresent()) { existing = s.parentByPhone.get(e164.get()); matchedBy = "phone"; }
        if (existing == null && !email.isEmpty()) { existing = s.parentByEmail.get(email); matchedBy = "email"; }
        if (existing != null) {
            // Nêu rõ gắn vào AI + khớp theo gì: tên trong file khác tên trong hệ thống (cùng SĐT) là chuyện
            // thường gặp — user phải thấy ngay ở preview thay vì bất ngờ sau khi ghi.
            String existingName = s.parentNameById.get(existing);
            boolean nameDiffers = existingName != null && !parentName.isEmpty() && !existingName.trim().equalsIgnoreCase(parentName);
            String quotedExisting = existingName == null || existingName.isBlank() ? "" : "\"" + existingName.trim() + "\"";
            MigrationMessage.Msg msg = nameDiffers
                    ? MigrationMessage.PARENT_LINKED_NAME_DIFFERS.msg("existing", quotedExisting, "by", matchedBy, "fileName", parentName)
                    : MigrationMessage.PARENT_LINKED.msg("existing", quotedExisting, "by", matchedBy);
            out.add(created(row(s, r, MigrationEntity.PARENT, MigrationRow.Status.LINK, parentName.isEmpty() ? studentName : parentName, msg), "PARENT", existing));
            recordExternal(s, MigrationEntity.PARENT, pExt, "PARENT", existing);
            return new ParentRef(existing, "id:" + existing);
        }

        // Trong file (preview) đã "tạo" PH này ở dòng trước?
        String natural = e164.map(p -> "p:" + p).orElse(!email.isEmpty() ? "e:" + email : (!pExt.isEmpty() ? "x:" + pExt : null));
        if (natural == null) {
            out.add(row(s, r, MigrationEntity.PARENT, MigrationRow.Status.ERROR, studentName, MigrationMessage.PARENT_CONTACT_REQUIRED.msg()));
            return null;
        }
        String ref = s.previewParentRef.get(natural);
        if (ref == null && e164.isPresent() && !email.isEmpty()) ref = s.previewParentRef.get("e:" + email);
        if (ref != null) {
            out.add(row(s, r, MigrationEntity.PARENT, MigrationRow.Status.LINK, parentName, MigrationMessage.PARENT_SAME_AS_EARLIER.msg()));
            return new ParentRef(-1, ref);
        }

        if (parentName.isEmpty()) {
            out.add(row(s, r, MigrationEntity.PARENT, MigrationRow.Status.ERROR, studentName, MigrationMessage.PARENT_NAME_REQUIRED.msg()));
            return null;
        }
        String username = !email.isEmpty() ? email : e164.orElse(null);
        if (username == null) {
            out.add(row(s, r, MigrationEntity.PARENT, MigrationRow.Status.ERROR, studentName, MigrationMessage.PARENT_CONTACT_REQUIRED.msg()));
            return null;
        }
        if (s.takenUsernames.contains(username)) {
            out.add(row(s, r, MigrationEntity.PARENT, MigrationRow.Status.ERROR, parentName, MigrationMessage.LOGIN_TAKEN.msg("username", username)));
            return null;
        }

        Integer id = -1;
        if (s.commit) {
            Parent p = parentProvisioningService.provision(parentName, primaryPhone, email, r.get(MigrationField.PARENT_ADDRESS),
                    s.rootId, s.country, s.job.getActorUserId());
            id = p.getId();
            e164.ifPresent(ph -> s.parentByPhone.put(ph, p.getId()));
            if (!email.isEmpty()) s.parentByEmail.put(email, p.getId());
            recordExternal(s, MigrationEntity.PARENT, pExt, "PARENT", id);
        }
        String newRef = "new:" + (++s.seq);
        s.previewParentRef.put(natural, newRef);
        if (!email.isEmpty()) s.previewParentRef.put("e:" + email, newRef);
        if (!pExt.isEmpty()) s.parentByExt.put(pExt, id);
        s.takenUsernames.add(username);
        out.add(created(row(s, r, MigrationEntity.PARENT, MigrationRow.Status.CREATE, parentName,
                email.isEmpty() ? MigrationMessage.PARENT_NEW_CODE.msg() : MigrationMessage.PARENT_NEW_EMAIL.msg()), "PARENT", id));
        return new ParentRef(id, s.commit ? "id:" + id : newRef);
    }

    /** description_json: mã cũ + liên hệ phụ + cột không map (không mất dữ liệu — SOURCE_FORMATS §7). */
    private String descriptionJson(ParsedRow r, String externalId) {
        List<Map<String, String>> items = new ArrayList<>();
        if (!externalId.isBlank()) items.add(Map.of("title", "External ID", "value", r.get(MigrationField.STUDENT_EXTERNAL_ID).trim()));
        if (r.has(MigrationField.STUDENT_SCHOOL)) items.add(Map.of("title", "School", "value", r.get(MigrationField.STUDENT_SCHOOL)));
        if (r.has(MigrationField.STUDENT_NOTE)) items.add(Map.of("title", "Note", "value", r.get(MigrationField.STUDENT_NOTE)));
        if (r.has(MigrationField.PARENT_SECONDARY)) items.add(Map.of("title", "Secondary contact", "value", r.get(MigrationField.PARENT_SECONDARY)));
        List<String> phones = MigrationNormalizer.splitPhones(r.get(MigrationField.PARENT_PHONE));
        if (phones.size() > 1) items.add(Map.of("title", "Other phone", "value", String.join(" / ", phones.subList(1, phones.size()))));
        if (r.has(MigrationField.BALANCE_DUE)) {
            MigrationNormalizer.parseMoney(r.get(MigrationField.BALANCE_DUE)).filter(v -> v.signum() < 0)
                    .ifPresent(v -> items.add(Map.of("title", "Credit balance (migrated)", "value", v.abs().toPlainString())));
        }
        for (Map.Entry<String, String> e : r.extras().entrySet()) {
            if (items.size() >= 30) break;
            items.add(Map.of("title", e.getKey(), "value", e.getValue()));
        }
        if (items.isEmpty()) return null;
        try { return objectMapper.writeValueAsString(items); } catch (Exception e) { return null; }
    }

    // ───────────────────────── Lead ─────────────────────────

    private void processLead(State s, ParsedRow r, List<MigrationRow> out) {
        String parentName = MigrationNormalizer.cleanName(r.get(MigrationField.PARENT_FULL_NAME));
        List<String> phones = MigrationNormalizer.splitPhones(r.get(MigrationField.PARENT_PHONE));
        String phone = phones.isEmpty() ? "" : MigrationNormalizer.restoreTrunkZero(phones.get(0), s.country);
        Optional<String> e164 = phone.isBlank() ? Optional.empty() : PhoneCanonicalizer.toE164(phone, s.country);
        String email = r.get(MigrationField.PARENT_EMAIL).trim().toLowerCase();
        if (parentName.isEmpty()) { out.add(row(s, r, MigrationEntity.LEAD, MigrationRow.Status.ERROR, null, MigrationMessage.LEAD_NAME_REQUIRED.msg())); return; }
        if (e164.isEmpty() && email.isEmpty()) { out.add(row(s, r, MigrationEntity.LEAD, MigrationRow.Status.ERROR, parentName, MigrationMessage.LEAD_CONTACT_REQUIRED.msg())); return; }
        if (e164.isPresent() && (s.leadPhones.contains(e164.get()) || s.parentByPhone.containsKey(e164.get()))) {
            out.add(row(s, r, MigrationEntity.LEAD, MigrationRow.Status.DUPLICATE, parentName,
                    s.parentByPhone.containsKey(e164.get()) ? MigrationMessage.LEAD_DUP_PARENT.msg() : MigrationMessage.LEAD_DUP_LEAD.msg()));
            return;
        }
        Integer id = -1;
        if (s.commit) {
            Integer staffId = null;
            String owner = r.get(MigrationField.LEAD_OWNER_EMAIL).trim().toLowerCase();
            if (!owner.isEmpty()) staffId = s.staffByEmail.get(owner);
            StringBuilder note = new StringBuilder();
            if (r.has(MigrationField.LEAD_NOTE)) note.append(r.get(MigrationField.LEAD_NOTE));
            if (r.has(MigrationField.LEAD_SOURCE)) note.append(note.length() > 0 ? "\n" : "").append("Source: ").append(r.get(MigrationField.LEAD_SOURCE));
            if (r.has(MigrationField.CLASS_NAME)) note.append(note.length() > 0 ? "\n" : "").append("Interested in: ").append(r.get(MigrationField.CLASS_NAME));
            note.append(note.length() > 0 ? "\n" : "").append("Migrated (job #").append(s.job.getId()).append(")");
            Lead lead = leadRepository.save(Lead.builder()
                    .partnerId(s.rootId).sourcePartnerId(s.rootId).assignedPartnerId(s.partnerForNew())
                    .assignedStaffId(staffId)
                    .parentName(parentName).parentPhone(phone.isBlank() ? null : phone).parentEmail(email.isEmpty() ? null : email)
                    .childName(r.has(MigrationField.STUDENT_FULL_NAME) ? r.get(MigrationField.STUDENT_FULL_NAME) : null)
                    .source(LeadSource.MANUAL)
                    .stage(MigrationNormalizer.parseLeadStage(r.get(MigrationField.LEAD_STAGE)))
                    .note(note.toString())
                    .createdAt(LocalDateTime.now()).lastActivityAt(LocalDateTime.now())
                    .build());
            id = lead.getId();
        }
        e164.ifPresent(s.leadPhones::add);
        out.add(created(row(s, r, MigrationEntity.LEAD, MigrationRow.Status.CREATE, parentName, MigrationMessage.LEAD_NEW.msg()), "LEAD", id));
    }
}
