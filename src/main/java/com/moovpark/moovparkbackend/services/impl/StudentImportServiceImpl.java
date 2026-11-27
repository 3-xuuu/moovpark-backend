package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.response.StudentImportResult;
import com.moovpark.moovparkbackend.dto.response.StudentImportResult.RowResult;
import com.moovpark.moovparkbackend.dto.response.StudentImportResult.RowStatus;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ImportJob;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.Gender;
import com.moovpark.moovparkbackend.models.enums.ImportJobKind;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.ParentProvisioningService;
import com.moovpark.moovparkbackend.services.StudentAccessContext;
import com.moovpark.moovparkbackend.services.StudentImportService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import com.moovpark.moovparkbackend.utils.ExcelImportSupport;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import com.moovpark.moovparkbackend.utils.PhoneCanonicalizer;
import com.moovpark.moovparkbackend.utils.StudentImportI18n;
import com.moovpark.moovparkbackend.utils.StudentImportI18n.Key;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Import hoc vien + phu huynh tu Excel (xem {@link StudentImportService}).
 *
 * <p>Pipeline: parse → validate → classify (CREATE/LINK/DUPLICATE/ERROR) → (commit) ghi DB.
 * Preview va commit chay CUNG pipeline, chi khac buoc ghi.
 *
 * <p>Dot A (docs/MIGRATION_CENTER_PLAN.md) — thay doi so voi ban dau:
 * <ul>
 *   <li>KHONG con mat khau mac dinh. Phu huynh moi = tai khoan CHUA kich hoat + ma kich hoat
 *       ({@link ParentProvisioningService}).</li>
 *   <li>Email phu huynh KHONG bat buoc. Khoa dinh danh = SDT chuan hoa E.164 (VN da so chi co
 *       SDT), fallback email. Khong email → username = SDT.</li>
 *   <li>Dong VI DU khong con nam o sheet du lieu (chi o sheet Huong dan) + rao thu 2: dong khop
 *       du lieu mau bi ERROR, khong bao gio ghi.</li>
 *   <li>strict mode (mac dinh): con dong loi → khong ghi gi (rejected=true).</li>
 *   <li>Cot «Lop» (tuy chon) → xep lop ngay (StudentClass, khong invoice/MoovPass).</li>
 *   <li>Tran 5.000 dong / 10MB; ghi import_jobs moi lan commit/reject.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StudentImportServiceImpl implements StudentImportService {

    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final UserRepository userRepository;
    private final PartnerRepository partnerRepository;
    private final ClassRepository classRepository;
    private final StudentClassRepository studentClassRepository;
    private final ImportJobRecorder importJobRecorder;
    private final PlanQuotaValidator quotaValidator;
    private final DelegationGuard delegationGuard;
    private final ParentProvisioningService parentProvisioningService;
    private final ObjectMapper objectMapper;

    public static final int MAX_ROWS = 5_000;
    public static final int MAX_FILE_MB = 10;
    private static final long MAX_FILE_BYTES = MAX_FILE_MB * 1024L * 1024L;

    /** Gia tri o dong vi du (sheet Huong dan). Dong du lieu khop 2 gia tri nay = user chep nham vi du. */
    static final String SAMPLE_EMAIL = "parent.example@email.com";
    static final String SAMPLE_PHONE = "0901234567";
    static final String SAMPLE_DOB = "2015-09-01";

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("d/M/yyyy"),
            DateTimeFormatter.ofPattern("dd-MM-yyyy")
    );

    enum Col { STUDENT_NAME, DOB, GENDER, PARENT_NAME, PARENT_PHONE, PARENT_EMAIL, PARENT_ADDRESS, CLASS_NAME, EXTERNAL_CODE }

    static final Col[] TEMPLATE_COLS = {
            Col.STUDENT_NAME, Col.DOB, Col.GENDER, Col.PARENT_NAME, Col.PARENT_PHONE, Col.PARENT_EMAIL,
            Col.PARENT_ADDRESS, Col.CLASS_NAME, Col.EXTERNAL_CODE
    };
    private static final Key[] HEADER_KEYS = {
            Key.H_STUDENT_NAME, Key.H_DOB, Key.H_GENDER, Key.H_PARENT_NAME, Key.H_PARENT_PHONE, Key.H_PARENT_EMAIL,
            Key.H_PARENT_ADDRESS, Key.H_CLASS_NAME, Key.H_EXTERNAL_CODE
    };

    private static final Map<String, Col> HEADER_LOOKUP = buildHeaderLookup();
    private static final Set<String> SAMPLE_STUDENT_NAMES = buildSampleNames();

    private static Map<String, Col> buildHeaderLookup() {
        Map<String, Col> lookup = new HashMap<>();
        for (String lang : LocalizationHelper.SUPPORTED_LANGS) {
            for (int i = 0; i < HEADER_KEYS.length; i++) {
                lookup.putIfAbsent(normalize(StudentImportI18n.t(lang, HEADER_KEYS[i])), TEMPLATE_COLS[i]);
            }
        }
        // Header phien ban cu (email co dau *) van phai nhan ra — file mau tai truoc dot A.
        for (String lang : LocalizationHelper.SUPPORTED_LANGS) {
            lookup.putIfAbsent(normalize(StudentImportI18n.t(lang, Key.H_PARENT_EMAIL) + " *"), Col.PARENT_EMAIL);
        }
        return lookup;
    }

    private static Set<String> buildSampleNames() {
        Set<String> names = new HashSet<>();
        for (String lang : LocalizationHelper.SUPPORTED_LANGS) {
            names.add(normalize(StudentImportI18n.t(lang, Key.EX_STUDENT_NAME)));
        }
        return names;
    }

    /** Dong vi du — dung cho sheet Huong dan (va test round-trip). Thu tu = TEMPLATE_COLS. */
    static String[] sampleRow(String lng) {
        return new String[] {
                StudentImportI18n.t(lng, Key.EX_STUDENT_NAME), SAMPLE_DOB, StudentImportI18n.t(lng, Key.EX_GENDER),
                StudentImportI18n.t(lng, Key.EX_PARENT_NAME), SAMPLE_PHONE, SAMPLE_EMAIL,
                StudentImportI18n.t(lng, Key.EX_PARENT_ADDRESS), StudentImportI18n.t(lng, Key.EX_CLASS_NAME), "HS-0001"
        };
    }

    // ═══════════════════════════ TEMPLATE ═══════════════════════════

    @Override
    public byte[] buildTemplate(String lang) {
        String lng = LocalizationHelper.resolveLangCode(lang);

        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(StudentImportI18n.t(lng, Key.SHEET_STUDENTS));

            CellStyle headerStyle = wb.createCellStyle();
            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            // Sheet du lieu CHI co header. WHY: dong vi du o day tung bi user quen xoa → tao
            // hoc vien "Nguyen Van An" that. Vi du chuyen sang sheet Huong dan.
            Row header = sheet.createRow(0);
            for (int i = 0; i < HEADER_KEYS.length; i++) {
                Cell c = header.createCell(i);
                c.setCellValue(StudentImportI18n.t(lng, HEADER_KEYS[i]));
                c.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, 26 * 256);
            }

            Sheet guide = wb.createSheet(StudentImportI18n.t(lng, Key.SHEET_GUIDE));
            String[] notes = {
                    StudentImportI18n.t(lng, Key.GUIDE_TITLE),
                    "",
                    StudentImportI18n.t(lng, Key.GUIDE_1),
                    StudentImportI18n.t(lng, Key.GUIDE_2),
                    StudentImportI18n.t(lng, Key.GUIDE_2A),
                    StudentImportI18n.t(lng, Key.GUIDE_2B),
                    StudentImportI18n.t(lng, Key.GUIDE_3),
                    StudentImportI18n.t(lng, Key.GUIDE_4),
                    StudentImportI18n.t(lng, Key.GUIDE_5),
                    StudentImportI18n.t(lng, Key.GUIDE_6),
                    StudentImportI18n.t(lng, Key.GUIDE_7),
                    StudentImportI18n.t(lng, Key.GUIDE_8),
                    StudentImportI18n.t(lng, Key.GUIDE_9, String.valueOf(MAX_ROWS)),
                    "",
                    StudentImportI18n.t(lng, Key.EX_TABLE_TITLE)
            };
            int r = 0;
            for (String note : notes) guide.createRow(r++).createCell(0).setCellValue(note);

            // Bang vi du: header + 1 dong, giong het sheet du lieu de user hinh dung.
            Row exHeader = guide.createRow(r++);
            for (int i = 0; i < HEADER_KEYS.length; i++) {
                Cell c = exHeader.createCell(i);
                c.setCellValue(StudentImportI18n.t(lng, HEADER_KEYS[i]));
                c.setCellStyle(headerStyle);
            }
            Row exRow = guide.createRow(r);
            String[] sample = sampleRow(lng);
            for (int i = 0; i < sample.length; i++) exRow.createCell(i).setCellValue(sample[i]);
            guide.setColumnWidth(0, 60 * 256);
            for (int i = 1; i < HEADER_KEYS.length; i++) guide.setColumnWidth(i, 22 * 256);

            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            log.error("Failed to build student import template", e);
            throw new BusinessException(StudentImportI18n.t(lng, Key.TEMPLATE_BUILD_FAILED));
        }
    }

    // ═══════════════════════════ IMPORT ═══════════════════════════

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StudentImportResult importStudents(MultipartFile file, StudentAccessContext context, Options options) {
        String lng = LocalizationHelper.resolveLangCode(options.lang());
        validateFile(file, lng);
        if (!options.canAssignClassViaImport()) {
            assertClassColumnEmpty(file, lng);
        }
        Scope scope = resolveScope(context, options.branchId());

        try {
            // Strict + commit: chay kho truoc; con loi → khong ghi gi, van luu vet REJECTED.
            if (options.commit() && options.strict()) {
                StudentImportResult dry = run(file, scope, lng, false, options.actorUserId());
                if (dry.errors() > 0) {
                    recordJob(scope, options, file, dry, ImportJob.Status.REJECTED);
                    return new StudentImportResult(false, true,
                            StudentImportI18n.t(lng, Key.ERR_STRICT_REJECTED, String.valueOf(dry.errors())),
                            dry.totalRows(), dry.toCreateParent(), dry.toLinkParent(), dry.duplicates(),
                            dry.errors(), 0, 0, dry.rows(), dry.quota());
                }
            }
            StudentImportResult result = run(file, scope, lng, options.commit(), options.actorUserId());
            if (options.commit()) recordJob(scope, options, file, result, ImportJob.Status.COMMITTED);
            return result;
        } finally {
            ParentProvisioningServiceImpl.endBatch();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] buildAnnotatedFile(MultipartFile file, StudentAccessContext context, String lang, Integer branchId) {
        String lng = LocalizationHelper.resolveLangCode(lang);
        validateFile(file, lng);
        Scope scope = resolveScope(context, branchId);
        StudentImportResult preview = run(file, scope, lng, false, null);
        Map<Integer, ExcelImportSupport.Annotation> byRow = new HashMap<>();
        for (RowResult rr : preview.rows()) {
            byRow.put(rr.rowNumber(), new ExcelImportSupport.Annotation(rr.status().name(), rr.message()));
        }
        try (Workbook wb = ExcelImportSupport.openWorkbook(file,
                StudentImportI18n.t(lng, Key.ERR_READ_FAIL), StudentImportI18n.t(lng, Key.ERR_READ_FAIL))) {
            ExcelImportSupport.annotate(wb, Map.of("", byRow),
                    StudentImportI18n.t(lng, Key.ANNOT_RESULT), StudentImportI18n.t(lng, Key.ANNOT_REASON));
            return ExcelImportSupport.toBytes(wb, StudentImportI18n.t(lng, Key.ERR_READ_FAIL));
        } catch (IOException e) {
            throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_READ_FAIL));
        }
    }

    // ═══════════════════════════ PIPELINE ═══════════════════════════

    /** Pham vi tenant da resolve 1 lan: root, chi nhanh nha cua HS, country (chuan hoa SDT). */
    record Scope(int rootTenantId, Integer homeBranch, String country) {}

    /** Tham chieu phu huynh trong pham vi 1 file: id thuc (LINK san co) hoac so thu tu tam (CREATE trong file). */
    private record ParentRef(Integer existingId, int fileSeq) {
        String key() { return existingId != null ? "id:" + existingId : "new:" + fileSeq; }
    }

    /**
     * ROLE-AUDIT P0-12 (Đợt D, 22/09/2026): RECEPTION/SALES import được học viên
     * nhưng KHÔNG được xếp lớp qua đường này — chủ trường/ACADEMIC mới được, xếp lớp
     * qua đơn đăng ký là đường đúng cho 2 role kia. Từ chối CẢ FILE (không lặng lẽ bỏ
     * qua cột) ngay khi phát hiện bất kỳ dòng nào điền cột Lớp — trước khi chạm DB.
     * Đọc file 1 lần riêng ở đây (nhẹ, chỉ 1 cột); {@code run()} đọc lại đầy đủ sau đó
     * — {@link MultipartFile} cho phép mở lại nhiều lần (đã có tiền lệ: {@code run()}
     * tự nó có thể được gọi 2 lần trong {@code importStudents} — dry-run rồi commit).
     */
    private void assertClassColumnEmpty(MultipartFile file, String lng) {
        List<Integer> rowsWithClass = new ArrayList<>();
        try (Workbook wb = ExcelImportSupport.openWorkbook(file,
                StudentImportI18n.t(lng, Key.ERR_READ_FAIL), StudentImportI18n.t(lng, Key.ERR_READ_FAIL))) {
            Sheet sheet = wb.getSheetAt(0);
            Map<Col, Integer> colIndex = mapColumns(sheet.getRow(sheet.getFirstRowNum()), lng);
            Integer classColIdx = colIndex.get(Col.CLASS_NAME);
            if (classColIdx == null) return; // Không có cột Lớp trong file — không có gì để chặn.
            DataFormatter formatter = new DataFormatter();
            for (int r = sheet.getFirstRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (isBlankRow(row, colIndex, formatter)) continue;
                if (!cell(row, classColIdx, formatter).isBlank()) {
                    rowsWithClass.add(r + 1); // excelRowNo, khớp đánh số ở run()
                }
            }
        } catch (IOException e) {
            throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_READ_FAIL));
        }
        if (!rowsWithClass.isEmpty()) {
            throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_CLASS_COLUMN_NOT_ALLOWED,
                    String.valueOf(rowsWithClass.size())) + " Rows: " + rowsWithClass + ".");
        }
    }

    private StudentImportResult run(MultipartFile file, Scope scope, String lng, boolean commit, Integer actorUserId) {
        int rootTenantId = scope.rootTenantId();

        var studentQuota = quotaValidator.resolve(QuotaResource.STUDENT, scope.rootTenantId());
        int studentHeadroom = studentQuota.remaining();
        int projectedNewStudents = 0;
        int quotaBlockedRows = 0;

        // Preload 1 lan: PH cua tenant theo SDT E.164 + theo email; khoa dedupe HS; lop theo ten.
        Map<String, Integer> tenantParentByPhone = new HashMap<>();
        Map<String, Integer> tenantParentByEmail = new HashMap<>();
        loadTenantParents(rootTenantId, scope.country(), tenantParentByPhone, tenantParentByEmail);
        Set<String> existingStudentKeys = loadExistingStudentKeys(rootTenantId);
        Map<String, List<ClassEntity>> classesByName = loadClassesByName(rootTenantId);

        // Cache trong pham vi 1 file.
        Map<String, ParentRef> inFileParentByKey = new HashMap<>(); // "p:<e164>" / "e:<email>" → ref
        Map<String, Integer> createdParentIdByRefKey = new HashMap<>(); // commit: "new:N" → id vua tao
        Set<String> seenStudentKeysInFile = new HashSet<>();
        int fileSeq = 0;

        List<RowResult> results = new ArrayList<>();
        int toCreate = 0, toLink = 0, duplicates = 0, errors = 0, imported = 0, enrolled = 0;

        try (Workbook wb = ExcelImportSupport.openWorkbook(file,
                StudentImportI18n.t(lng, Key.ERR_READ_FAIL), StudentImportI18n.t(lng, Key.ERR_READ_FAIL))) {
            Sheet sheet = wb.getSheetAt(0);
            int dataRows = sheet.getLastRowNum() - sheet.getFirstRowNum();
            if (dataRows > MAX_ROWS) {
                throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_TOO_MANY_ROWS, String.valueOf(dataRows), String.valueOf(MAX_ROWS)));
            }
            Map<Col, Integer> colIndex = mapColumns(sheet.getRow(sheet.getFirstRowNum()), lng);
            DataFormatter formatter = new DataFormatter();

            // Preload 1 LAN username da bi chiem toan he thong (email + SDT E.164 trong file).
            Set<String> identitiesInFile = new HashSet<>();
            for (int r = sheet.getFirstRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                String em = normEmail(cell(row, colIndex.get(Col.PARENT_EMAIL), formatter));
                if (!em.isEmpty()) identitiesInFile.add(em);
                PhoneCanonicalizer.toE164(cell(row, colIndex.get(Col.PARENT_PHONE), formatter), scope.country())
                        .ifPresent(identitiesInFile::add);
            }
            Set<String> takenUsernames = new HashSet<>();
            if (!identitiesInFile.isEmpty()) {
                for (User u : userRepository.findByUsernameInOrEmailIn(identitiesInFile, identitiesInFile)) {
                    if (u.getUsername() != null) takenUsernames.add(u.getUsername().trim().toLowerCase());
                    if (u.getEmail() != null) takenUsernames.add(u.getEmail().trim().toLowerCase());
                }
            }

            for (int r = sheet.getFirstRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (isBlankRow(row, colIndex, formatter)) continue;
                int excelRowNo = r + 1;

                String studentName = cell(row, colIndex.get(Col.STUDENT_NAME), formatter);
                String genderRaw   = cell(row, colIndex.get(Col.GENDER), formatter);
                String parentName  = cell(row, colIndex.get(Col.PARENT_NAME), formatter);
                String parentPhone = cell(row, colIndex.get(Col.PARENT_PHONE), formatter);
                String parentEmail = cell(row, colIndex.get(Col.PARENT_EMAIL), formatter);
                String parentAddr  = cell(row, colIndex.get(Col.PARENT_ADDRESS), formatter);
                String className   = cell(row, colIndex.get(Col.CLASS_NAME), formatter);
                String externalCode = cell(row, colIndex.get(Col.EXTERNAL_CODE), formatter);

                // ── Validate ─────────────────────────────────────────────
                if (studentName.isBlank()) {
                    results.add(error(excelRowNo, studentName, parentEmail, parentPhone, className,
                            StudentImportI18n.t(lng, Key.ERR_MISSING_STUDENT_NAME))); errors++; continue;
                }
                if (isSampleRow(studentName, parentEmail, parentPhone)) {
                    results.add(error(excelRowNo, studentName, parentEmail, parentPhone, className,
                            StudentImportI18n.t(lng, Key.ERR_SAMPLE_ROW))); errors++; continue;
                }
                String emailKey = normEmail(parentEmail);
                if (!emailKey.isEmpty() && !EMAIL_PATTERN.matcher(emailKey).matches()) {
                    results.add(error(excelRowNo, studentName, parentEmail, parentPhone, className,
                            StudentImportI18n.t(lng, Key.ERR_INVALID_EMAIL))); errors++; continue;
                }
                Optional<String> phoneE164 = parentPhone.isBlank()
                        ? Optional.empty() : PhoneCanonicalizer.toE164(parentPhone, scope.country());
                if (!parentPhone.isBlank() && phoneE164.isEmpty()) {
                    results.add(error(excelRowNo, studentName, parentEmail, parentPhone, className,
                            StudentImportI18n.t(lng, Key.ERR_INVALID_PHONE))); errors++; continue;
                }
                if (emailKey.isEmpty() && phoneE164.isEmpty()) {
                    results.add(error(excelRowNo, studentName, parentEmail, parentPhone, className,
                            StudentImportI18n.t(lng, Key.ERR_MISSING_PARENT_CONTACT))); errors++; continue;
                }
                LocalDate dob;
                try {
                    dob = parseDate(row, colIndex.get(Col.DOB), formatter);
                } catch (IllegalArgumentException ex) {
                    results.add(error(excelRowNo, studentName, parentEmail, parentPhone, className,
                            StudentImportI18n.t(lng, Key.ERR_INVALID_DOB))); errors++; continue;
                }

                // ── Lop (tuy chon) ─────────────────────────────────────
                ClassEntity targetClass = null;
                if (!className.isBlank()) {
                    List<ClassEntity> candidates = classesByName.getOrDefault(normalize(className), List.of());
                    if (scope.homeBranch() != null) {
                        candidates = candidates.stream().filter(c -> c.getPartnerId() == scope.homeBranch()).toList();
                    }
                    if (candidates.isEmpty()) {
                        results.add(error(excelRowNo, studentName, parentEmail, parentPhone, className,
                                StudentImportI18n.t(lng, Key.ERR_CLASS_NOT_FOUND, className))); errors++; continue;
                    }
                    if (candidates.size() > 1) {
                        results.add(error(excelRowNo, studentName, parentEmail, parentPhone, className,
                                StudentImportI18n.t(lng, Key.ERR_CLASS_AMBIGUOUS, className))); errors++; continue;
                    }
                    targetClass = candidates.get(0);
                }

                // ── Phan loai phu huynh: LINK san co / LINK trong-file / CREATE ──
                String phoneKey = phoneE164.map(p -> "p:" + p).orElse(null);
                String emailMapKey = emailKey.isEmpty() ? null : "e:" + emailKey;

                Integer existingId = phoneE164.map(tenantParentByPhone::get).orElse(null);
                if (existingId == null && !emailKey.isEmpty()) existingId = tenantParentByEmail.get(emailKey);

                ParentRef ref = null;
                if (existingId != null) {
                    ref = new ParentRef(existingId, 0);
                } else {
                    if (phoneKey != null) ref = inFileParentByKey.get(phoneKey);
                    if (ref == null && emailMapKey != null) ref = inFileParentByKey.get(emailMapKey);
                }
                boolean createNew = ref == null;

                if (createNew) {
                    String username = !emailKey.isEmpty() ? emailKey : phoneE164.orElseThrow();
                    if (takenUsernames.contains(username)) {
                        results.add(error(excelRowNo, studentName, parentEmail, parentPhone, className,
                                StudentImportI18n.t(lng, emailKey.isEmpty() ? Key.ERR_PHONE_TAKEN : Key.ERR_EMAIL_TAKEN)));
                        errors++; continue;
                    }
                    if (parentName.isBlank()) {
                        results.add(error(excelRowNo, studentName, parentEmail, parentPhone, className,
                                StudentImportI18n.t(lng, Key.ERR_MISSING_PARENT_NAME))); errors++; continue;
                    }
                }

                // Ref tam cho PH moi — cap so ngay de khoa dedupe HS ben duoi on dinh (dong bi loi
                // quota/dup van tieu ton 1 so, vo hai). Chi dang ky vao inFileParentByKey khi dong hop le.
                if (createNew) ref = new ParentRef(null, ++fileSeq);

                // ── Dedupe hoc vien: trong-file + trong DB (chi voi PH da ton tai) ──
                String dobPart = dob == null ? "" : dob.toString();
                String fileKey = studentName.toLowerCase() + "|" + dobPart + "|" + ref.key();
                boolean dupInFile = !seenStudentKeysInFile.add(fileKey);
                boolean dupInDb = existingId != null
                        && existingStudentKeys.contains(studentName.toLowerCase() + "|" + dobPart + "|" + existingId);
                if (dupInFile || dupInDb) {
                    results.add(new RowResult(excelRowNo, studentName, parentEmail, parentPhone, className,
                            RowStatus.DUPLICATE, StudentImportI18n.t(lng, dupInFile ? Key.DUP_IN_FILE : Key.DUP_IN_DB)));
                    duplicates++;
                    continue;
                }

                // ── Quota ─────────────────────────────────────────────
                if (projectedNewStudents >= studentHeadroom) {
                    results.add(error(excelRowNo, studentName, parentEmail, parentPhone, className,
                            StudentImportI18n.t(lng, Key.ERR_QUOTA, studentQuota.planDisplayName(), studentQuota.limit())));
                    errors++;
                    quotaBlockedRows++;
                    continue;
                }
                projectedNewStudents++;

                // ── Hop le ────────────────────────────────────────────
                if (createNew) {
                    if (phoneKey != null) inFileParentByKey.put(phoneKey, ref);
                    if (emailMapKey != null) inFileParentByKey.put(emailMapKey, ref);
                    toCreate++;
                } else {
                    toLink++;
                }

                if (commit) {
                    Integer parentId;
                    if (ref.existingId() != null) {
                        parentId = ref.existingId();
                    } else if (createdParentIdByRefKey.containsKey(ref.key())) {
                        parentId = createdParentIdByRefKey.get(ref.key());
                    } else {
                        Parent p = parentProvisioningService.provision(parentName, parentPhone, emailKey, parentAddr,
                                rootTenantId, scope.country(), actorUserId);
                        parentId = p.getId();
                        createdParentIdByRefKey.put(ref.key(), parentId);
                        // PH moi gia nhap pool → dong sau cung file (khac ref) van khong tao trung.
                        phoneE164.ifPresent(ph -> tenantParentByPhone.putIfAbsent(ph, p.getId()));
                        if (!emailKey.isEmpty()) tenantParentByEmail.putIfAbsent(emailKey, p.getId());
                    }
                    Student saved = studentRepository.save(buildStudent(
                            studentName, genderRaw, dob, rootTenantId, parentId, scope.homeBranch(), externalCode, lng));
                    existingStudentKeys.add(studentName.toLowerCase() + "|" + dobPart + "|" + parentId);
                    imported++;
                    if (targetClass != null) {
                        studentClassRepository.save(StudentClass.builder()
                                .studentId(saved.getId())
                                .classId(targetClass.getId())
                                .registrationDate(LocalDateTime.now())
                                .build());
                        enrolled++;
                    }
                }

                String msg = StudentImportI18n.t(lng, createNew ? Key.MSG_CREATE : Key.MSG_LINK);
                if (targetClass != null) msg += StudentImportI18n.t(lng, Key.MSG_ENROLL_SUFFIX, targetClass.getClassName());
                results.add(new RowResult(excelRowNo, studentName, parentEmail, parentPhone, className,
                        createNew ? RowStatus.CREATE : RowStatus.LINK, msg));
            }
        } catch (IOException e) {
            log.error("Failed to read student import file", e);
            throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_READ_FAIL));
        }

        if (results.isEmpty()) {
            throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_NO_DATA));
        }

        log.info("Student import [{}]: tenant={}, rows={}, create={}, link={}, dup={}, err={}, imported={}, enrolled={}",
                commit ? "COMMIT" : "PREVIEW", rootTenantId, results.size(), toCreate, toLink, duplicates, errors,
                imported, enrolled);

        return new StudentImportResult(commit, false, null, results.size(), toCreate, toLink, duplicates, errors,
                imported, enrolled, results,
                quotaBlockedRows > 0
                        ? new StudentImportResult.QuotaNotice(studentQuota.planDisplayName(), studentQuota.limit(), studentHeadroom, quotaBlockedRows)
                        : null);
    }

    // ═══════════════════════════ HELPERS ═══════════════════════════

    private void validateFile(MultipartFile file, String lng) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_FILE_REQUIRED));
        }
        String name = file.getOriginalFilename();
        if (name == null || !name.toLowerCase().endsWith(".xlsx")) {
            throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_ONLY_XLSX));
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_FILE_TOO_LARGE, String.valueOf(MAX_FILE_MB)));
        }
    }

    /**
     * Root tenant + chi nhanh nha + country. Cung quy tac voi StudentServiceImpl.resolveScope:
     * PARTNER (zone) → root = cha, home = zone (can MANAGE_STUDENTS neu la chu zone);
     * CENTER/COMPLEX → root = chinh no, home = branchId chon (phai la con truc tiep) hoac null.
     */
    private Scope resolveScope(StudentAccessContext context, Integer requestedBranchId) {
        Partner partner = partnerRepository.findById(context.partnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + context.partnerId()));
        int rootId = partner.getParentId() != null ? partner.getParentId() : partner.getId();
        Integer home;
        if (partner.getParentId() != null) {
            if (context.requiresBranchDelegation()) {
                delegationGuard.assertDelegated(partner.getId(), DelegatedCapability.MANAGE_STUDENTS);
            }
            home = partner.getId();
        } else if (requestedBranchId == null) {
            home = null;
        } else {
            if (!partnerRepository.existsByIdAndParentId(requestedBranchId, partner.getId())) {
                throw new BusinessException("Invalid branch or the branch does not belong to your center.");
            }
            home = requestedBranchId;
        }
        String country = partner.getCountry();
        if ((country == null || country.isBlank()) && partner.getParentId() != null) {
            country = partnerRepository.findById(partner.getParentId()).map(Partner::getCountry).orElse(null);
        }
        return new Scope(rootId, home, country);
    }

    private void recordJob(Scope scope, Options options, MultipartFile file, StudentImportResult result,
                           ImportJob.Status status) {
        importJobRecorder.record(scope.rootTenantId(), options.actorUserId(), ImportJobKind.STUDENT, file,
                options.strict(), status, result.totalRows(), result.imported(), result.toLinkParent(),
                result.duplicates(), result.errors());
    }

    private static String normEmail(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase();
    }

    /** Dong khop du lieu vi du trong file mau → user quen xoa/chep nham. Khong bao gio ghi. */
    static boolean isSampleRow(String studentName, String parentEmail, String parentPhone) {
        if (SAMPLE_EMAIL.equalsIgnoreCase(normEmail(parentEmail))) return true;
        String phoneDigits = parentPhone == null ? "" : parentPhone.replaceAll("[^0-9]", "");
        return SAMPLE_PHONE.equals(phoneDigits) && SAMPLE_STUDENT_NAMES.contains(normalize(studentName));
    }

    private void loadTenantParents(int rootTenantId, String country,
                                   Map<String, Integer> byPhone, Map<String, Integer> byEmail) {
        for (Parent p : parentRepository.findByPartnerId(rootTenantId)) {
            // putIfAbsent: legacy co 2 parent trung khoa → giu ban gap dau (id nho, thuong cu hon).
            PhoneCanonicalizer.toE164(p.getPhone(), country).ifPresent(e164 -> byPhone.putIfAbsent(e164, p.getId()));
            if (p.getEmail() != null && !p.getEmail().isBlank()) byEmail.putIfAbsent(normEmail(p.getEmail()), p.getId());
        }
    }

    private Set<String> loadExistingStudentKeys(int rootTenantId) {
        Set<String> keys = new HashSet<>();
        for (Object[] t : studentRepository.findDedupeTuplesByRootTenantId(rootTenantId)) {
            String name = t[0] == null ? "" : ((String) t[0]).toLowerCase();
            String dob = t[1] == null ? "" : t[1].toString();
            Object parentId = t[2];
            if (parentId != null) keys.add(name + "|" + dob + "|" + parentId);
        }
        return keys;
    }

    /** Lop dang mo cua ca tenant (root + zone), gom theo ten chuan hoa. Lop da dong bo qua. */
    private Map<String, List<ClassEntity>> loadClassesByName(int rootTenantId) {
        Map<String, List<ClassEntity>> map = new HashMap<>();
        for (ClassEntity c : classRepository.findByPartnerId(rootTenantId)) {
            if (!c.isAcceptingEnrollments() || c.getClassName() == null) continue;
            map.computeIfAbsent(normalize(c.getClassName()), k -> new ArrayList<>()).add(c);
        }
        return map;
    }

    private Student buildStudent(String fullName, String genderRaw, LocalDate dob, int rootTenantId,
                                 Integer parentId, Integer branchId, String externalCode, String lng) {
        return Student.builder()
                .fullName(fullName)
                .gender(parseGender(genderRaw))
                .dateOfBirth(dob)
                .status(StudentStatus.CURRENTLY_STUDYING)
                .rootTenantId(rootTenantId)
                .branchId(branchId)
                .parentId(parentId)
                .descriptionJson(externalCodeJson(externalCode, lng))
                .build();
    }

    /** Ma HS cu → 1 muc mo ta {title, value} — cung shape StudentServiceImpl.serializeDescriptions. Dot B doi sang external_reference_map. */
    private String externalCodeJson(String externalCode, String lng) {
        if (externalCode == null || externalCode.isBlank()) return null;
        String title = StudentImportI18n.t(lng, Key.H_EXTERNAL_CODE).replaceAll("\\s*\\(.*?\\)\\s*$", "").trim();
        try {
            return objectMapper.writeValueAsString(List.of(Map.of("title", title, "value", externalCode.trim())));
        } catch (Exception e) {
            return null;
        }
    }

    // ───────── Excel parsing helpers ─────────

    /**
     * Map header → Col. 2 tang nhan dien (chiu duoc dao cot + da ngon ngu):
     *   1) EXACT: normalized(header) khop HEADER_LOOKUP (header sinh tu template, bat ky lang nao).
     *   2) HEURISTIC: matchColumn() theo tu khoa VI/EN — cuu file go tay / legacy / lang la.
     * Bat buoc: STUDENT_NAME + (PARENT_PHONE hoac PARENT_EMAIL).
     */
    private Map<Col, Integer> mapColumns(Row header, String lng) {
        if (header == null) throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_NO_HEADER));
        Map<Col, Integer> map = new EnumMap<>(Col.class);
        for (int i = header.getFirstCellNum(); i < header.getLastCellNum(); i++) {
            Cell c = header.getCell(i);
            if (c == null) continue;
            String h = normalize(c.toString());
            Col col = HEADER_LOOKUP.getOrDefault(h, matchColumn(h));
            if (col != null) map.putIfAbsent(col, i);
        }
        if (!map.containsKey(Col.STUDENT_NAME)
                || (!map.containsKey(Col.PARENT_PHONE) && !map.containsKey(Col.PARENT_EMAIL))) {
            throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_BAD_FORMAT));
        }
        return map;
    }

    /** Thu tu kiem tra co chu dich: cot phu huynh (email/sdt/dia chi) tach truoc cot 'ho ten' chung. */
    static Col matchColumn(String h) {
        if (h.contains("ngay sinh") || h.contains("birth") || h.contains("dob")) return Col.DOB;
        if (h.contains("gioi tinh") || h.contains("gender") || h.equals("sex")) return Col.GENDER;
        if (h.contains("email")) return Col.PARENT_EMAIL;
        if (h.contains("sdt") || h.contains("dien thoai") || h.contains("phone") || h.contains("zalo")
                || h.contains("mobile")) return Col.PARENT_PHONE;
        if (h.contains("dia chi") || h.contains("address")) return Col.PARENT_ADDRESS;
        if (h.contains("ma hs") || h.contains("ma hoc vien") || h.contains("student id")
                || h.contains("external")) return Col.EXTERNAL_CODE;
        if (h.contains("lop") || h.contains("class")) return Col.CLASS_NAME;
        if (h.contains("phu huynh") || h.contains("parent") || h.contains("guardian")) return Col.PARENT_NAME;
        if (h.contains("hoc vien") || h.contains("hoc sinh") || h.contains("ho ten")
                || h.contains("ho va ten") || h.contains("student") || h.contains("child")) return Col.STUDENT_NAME;
        return null;
    }

    private boolean isBlankRow(Row row, Map<Col, Integer> colIndex, DataFormatter formatter) {
        if (row == null) return true;
        for (Integer idx : colIndex.values()) {
            if (!cell(row, idx, formatter).isBlank()) return false;
        }
        return true;
    }

    private String cell(Row row, Integer idx, DataFormatter formatter) {
        return ExcelImportSupport.cell(row, idx, formatter);
    }

    private LocalDate parseDate(Row row, Integer idx, DataFormatter formatter) {
        if (idx == null || row == null) return null;
        Cell c = row.getCell(idx);
        if (c == null) return null;

        if (c.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(c)) {
            return c.getLocalDateTimeCellValue().toLocalDate();
        }
        String raw = formatter.formatCellValue(c).trim();
        if (raw.isBlank()) return null;
        for (DateTimeFormatter fmt : DATE_FORMATS) {
            try {
                return LocalDate.parse(raw, fmt);
            } catch (Exception ignored) { /* thu dinh dang ke tiep */ }
        }
        throw new IllegalArgumentException("Unparseable date: " + raw);
    }

    private static final Set<String> FEMALE_TOKENS = Set.of(
            "nu",                   // vi (đa normalize: nữ -> nu)
            "female", "f",          // en
            "perempuan", "wanita",  // id / ms
            "หญิง",                  // th
            "女"                     // zh
    );

    private Gender parseGender(String raw) {
        String g = normalize(raw);
        return FEMALE_TOKENS.contains(g) ? Gender.FEMALE : Gender.MALE;
    }

    static String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.trim().toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return n.replace('đ', 'd').replaceAll("\\s+", " ");
    }

    private RowResult error(int rowNo, String name, String email, String phone, String className, String msg) {
        return new RowResult(rowNo, name, email, phone, className, RowStatus.ERROR, msg);
    }
}
