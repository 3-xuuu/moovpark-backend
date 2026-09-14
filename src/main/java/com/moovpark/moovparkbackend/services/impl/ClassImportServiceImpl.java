package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.BulkImportResult;
import com.moovpark.moovparkbackend.dto.response.BulkImportResult.KindCount;
import com.moovpark.moovparkbackend.dto.response.BulkImportResult.RowResult;
import com.moovpark.moovparkbackend.dto.response.BulkImportResult.RowStatus;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.services.ClassImportService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import com.moovpark.moovparkbackend.utils.AcademicImportI18n;
import com.moovpark.moovparkbackend.utils.AcademicImportI18n.Key;
import com.moovpark.moovparkbackend.models.ImportJob;
import com.moovpark.moovparkbackend.models.enums.ImportJobKind;
import com.moovpark.moovparkbackend.services.ImportOptions;
import com.moovpark.moovparkbackend.utils.ExcelImportSupport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;

import static com.moovpark.moovparkbackend.utils.ExcelImportSupport.*;

/**
 * Import lop hoc hang loat tu Excel (1 sheet phang).
 *
 * TRIET LY DEDUPE:
 *   - Lop dedupe theo TEN trong cung partner — dong bo voi
 *     {@code ClassServiceImpl.guardDuplicateClassName} (tao le cung chan trung ten).
 *     Trung ten -> DUPLICATE, skip; KHONG ghi de lop cu (si so/GV cua lop dang chay
 *     la du lieu song, import khong duoc phep dam vao).
 *   - Giao vien chu nhiem match theo EMAIL, khong theo ten: ten giao vien trung nhau la
 *     chuyen thuong; email la khoa dinh danh that. Cung triet ly voi import hoc vien.
 *
 * KIEN TRUC 2 PHA dung chung pipeline: parse -> validate -> classify. Pha commit chay y het
 *   pha preview, chi khac buoc ghi DB.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ClassImportServiceImpl implements ClassImportService {

    private final ClassRepository classRepository;
    private final TeacherRepository teacherRepository;
    private final PartnerRepository partnerRepository;
    private final PlanQuotaValidator quotaValidator;
    private final ImportJobRecorder importJobRecorder;

    private static final String KIND_CLASS = "CLASS";

    /** Dot A: tran file/dong. */
    public static final int MAX_ROWS = 2_000;
    public static final int MAX_FILE_MB = 5;

    /** Email GV o dong vi du — dong du lieu mang email nay = user chep vi du tu sheet Huong dan. */
    static final String SAMPLE_TEACHER_EMAIL = "teacher.example@email.com";
    private static final Set<String> SAMPLE_CLASS_NAMES = buildSampleClassNames();

    private static Set<String> buildSampleClassNames() {
        Set<String> s = new HashSet<>();
        for (String lang : com.moovpark.moovparkbackend.utils.LocalizationHelper.SUPPORTED_LANGS) {
            s.add(normalize(AcademicImportI18n.t(lang, Key.EX_CLASS_NAME)));
        }
        return s;
    }

    /** Dong vi du (chi o sheet Huong dan). Test round-trip dung voi ten/email DA DOI. */
    static String[] sampleRow(String lng) {
        return new String[] { AcademicImportI18n.t(lng, Key.EX_CLASS_NAME), "20", "24",
                SAMPLE_TEACHER_EMAIL, AcademicImportI18n.t(lng, Key.EX_CLASS_NOTE) };
    }

    static boolean isSampleRow(String name, String teacherEmail) {
        return SAMPLE_TEACHER_EMAIL.equalsIgnoreCase(teacherEmail == null ? "" : teacherEmail.trim())
                || SAMPLE_CLASS_NAMES.contains(normalize(name));
    }

    /** Tran si so — dong bo voi rang buoc max={100} cua o nhap tren form web. */
    private static final int MAX_CAPACITY = 100;

    private enum Col { NAME, CAPACITY, SESSIONS, TEACHER_EMAIL, NOTE }

    private static final Key[] HEADERS = {
            Key.H_CLASS_NAME, Key.H_CLASS_CAPACITY, Key.H_CLASS_SESSIONS,
            Key.H_CLASS_TEACHER_EMAIL, Key.H_CLASS_NOTE };

    private static final Map<String, Col> HEADER_LOOKUP =
            buildHeaderLookup(Col.values(), (lang, i) -> AcademicImportI18n.t(lang, HEADERS[i]));

    // ══════════════════════════════ TEMPLATE ══════════════════════════════

    @Override
    public byte[] buildTemplate(String lang) {
        String lng = com.moovpark.moovparkbackend.utils.LocalizationHelper.resolveLangCode(lang);

        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(AcademicImportI18n.t(lng, Key.SHEET_CLASSES));

            String[] headers = new String[HEADERS.length];
            for (int i = 0; i < HEADERS.length; i++) headers[i] = AcademicImportI18n.t(lng, HEADERS[i]);
            CellStyle head = headerStyle(wb);
            writeHeader(sheet, headers, head);
            // Sheet du lieu CHI co header — vi du nam o sheet Huong dan (dot A).

            Sheet guide = wb.createSheet(AcademicImportI18n.t(lng, Key.SHEET_GUIDE));
            String[] lines = {
                    AcademicImportI18n.t(lng, Key.GUIDE_CLASS_TITLE),
                    "",
                    AcademicImportI18n.t(lng, Key.GUIDE_C1),
                    AcademicImportI18n.t(lng, Key.GUIDE_C2),
                    AcademicImportI18n.t(lng, Key.GUIDE_C3),
                    AcademicImportI18n.t(lng, Key.GUIDE_C4),
                    AcademicImportI18n.t(lng, Key.GUIDE_C5),
                    AcademicImportI18n.t(lng, Key.GUIDE_A7), // dung chung: dung xoa dong tieu de
                    AcademicImportI18n.t(lng, Key.GUIDE_A8), // dung chung: quy trinh preview -> commit
                    AcademicImportI18n.t(lng, Key.GUIDE_STRICT, String.valueOf(MAX_ROWS)),
                    "",
            };
            writeGuideSheet(guide, lines);
            ExcelImportSupport.writeExampleTable(guide, lines.length, AcademicImportI18n.t(lng, Key.EX_TABLE_TITLE),
                    headers, List.<String[]>of(sampleRow(lng)), head);
            for (int i = 1; i < headers.length; i++) guide.setColumnWidth(i, 22 * 256);

            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            log.error("Failed to build class import template", e);
            throw new BusinessException(AcademicImportI18n.t(lng, Key.TEMPLATE_BUILD_FAILED));
        }
    }

    // ══════════════════════════════ IMPORT ══════════════════════════════

    @Override
    // ATOMIC all-or-nothing: ca me lop nam trong 1 transaction — loi giua chung thi rollback
    // sach, khong de lai nua danh sach lop. rollbackFor = Exception.class de om ca checked exception.
    @Transactional(rollbackFor = Exception.class)
    public BulkImportResult importClasses(MultipartFile file, Integer partnerId, boolean commit, String lang) {
        String lng = com.moovpark.moovparkbackend.utils.LocalizationHelper.resolveLangCode(lang);
        validateXlsx(file,
                AcademicImportI18n.t(lng, Key.ERR_FILE_REQUIRED),
                AcademicImportI18n.t(lng, Key.ERR_ONLY_XLSX));
        assertFileSize(file, MAX_FILE_MB, AcademicImportI18n.t(lng, Key.ERR_FILE_TOO_LARGE, String.valueOf(MAX_FILE_MB)));

        int rootTenantId = resolveRootTenantId(partnerId);

        // Quota gate (plan_limits): chan import vuot tran lop cua goi — ke ca khi user lach
        // qua import thay vi tao le. Headroom snapshot 1 lan (ca import = 1 transaction).
        var quota = quotaValidator.resolve(QuotaResource.CLASS, partnerId);
        int headroom = quota.remaining();
        int projected = 0;

        // Preload 1 lan de tranh N+1 trong vong lap dong.
        Map<String, Integer> teacherIdByEmail = loadTeachersByEmail(rootTenantId);
        Set<String> existingClassNames = loadExistingClassNames(partnerId);
        Set<String> seenInFile = new HashSet<>();

        List<RowResult> rows = new ArrayList<>();
        int created = 0, duplicates = 0, errors = 0;

        // openWorkbook quy loi dinh dang cua POI (RuntimeException) ve BusinessException →
        // user nhan 4xx co huong dan thay vi 500. Xem ExcelImportSupport.openWorkbook.
        try (Workbook wb = openWorkbook(file,
                AcademicImportI18n.t(lng, Key.ERR_NOT_REAL_XLSX),
                AcademicImportI18n.t(lng, Key.ERR_READ_FAIL))) {
            // Workbook rong (0 sheet) -> getSheetAt(0) nem IllegalArgumentException voi
            // message ky thuat. Chan truoc de tra dung thong bao "file sai dinh dang".
            if (wb.getNumberOfSheets() == 0) {
                throw new BusinessException(AcademicImportI18n.t(lng, Key.ERR_BAD_FORMAT_CLASS));
            }
            Sheet sheet = wb.getSheetAt(0);
            int dataRows = countDataRows(sheet);
            if (dataRows > MAX_ROWS) {
                throw new BusinessException(AcademicImportI18n.t(lng, Key.ERR_TOO_MANY_ROWS, String.valueOf(dataRows), String.valueOf(MAX_ROWS)));
            }
            Map<Col, Integer> cols = mapColumns(sheet, lng);
            String sheetName = sheet.getSheetName();
            DataFormatter fmt = new DataFormatter();

            for (int r = sheet.getFirstRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (isBlankRow(row, cols.values(), fmt)) continue;
                int rowNo = r + 1;

                String name = cell(row, cols.get(Col.NAME), fmt);
                String capacityRaw = cell(row, cols.get(Col.CAPACITY), fmt);
                String sessionsRaw = cell(row, cols.get(Col.SESSIONS), fmt);
                String teacherEmail = cell(row, cols.get(Col.TEACHER_EMAIL), fmt);
                String note = cell(row, cols.get(Col.NOTE), fmt);

                if (name.isBlank()) {
                    rows.add(err(sheetName, rowNo, name, teacherEmail, AcademicImportI18n.t(lng, Key.ERR_MISSING_CLASS_NAME)));
                    errors++;
                    continue;
                }
                if (isSampleRow(name, teacherEmail)) {
                    rows.add(err(sheetName, rowNo, name, teacherEmail, AcademicImportI18n.t(lng, Key.ERR_SAMPLE_ROW)));
                    errors++;
                    continue;
                }

                String nameKey = normalize(name);
                if (!seenInFile.add(nameKey)) {
                    rows.add(new RowResult(sheetName, rowNo, KIND_CLASS, name, teacherEmail,
                            RowStatus.DUPLICATE, AcademicImportI18n.t(lng, Key.DUP_IN_FILE)));
                    duplicates++;
                    continue;
                }
                if (existingClassNames.contains(nameKey)) {
                    rows.add(new RowResult(sheetName, rowNo, KIND_CLASS, name, teacherEmail,
                            RowStatus.DUPLICATE, AcademicImportI18n.t(lng, Key.DUP_CLASS)));
                    duplicates++;
                    continue;
                }

                // ── Si so: cho trong (mac dinh 20 nhu form web), sai dinh dang -> loi dong ──
                Integer capacity;
                try {
                    capacity = parsePositiveInt(capacityRaw);
                    if (capacity != null && capacity > MAX_CAPACITY) throw new IllegalArgumentException("over max");
                } catch (IllegalArgumentException e) {
                    rows.add(err(sheetName, rowNo, name, teacherEmail, AcademicImportI18n.t(lng, Key.ERR_INVALID_CAPACITY)));
                    errors++;
                    continue;
                }

                Integer sessions;
                try {
                    sessions = parsePositiveInt(sessionsRaw);
                } catch (IllegalArgumentException e) {
                    rows.add(err(sheetName, rowNo, name, teacherEmail, AcademicImportI18n.t(lng, Key.ERR_INVALID_NUMBER)));
                    errors++;
                    continue;
                }

                // ── Giao vien: bo trong = chua phan cong (hop le); dien sai email = loi dong ──
                Integer teacherId = null;
                if (!teacherEmail.isBlank()) {
                    teacherId = teacherIdByEmail.get(teacherEmail.trim().toLowerCase());
                    if (teacherId == null) {
                        rows.add(err(sheetName, rowNo, name, teacherEmail,
                                AcademicImportI18n.t(lng, Key.ERR_TEACHER_NOT_FOUND, teacherEmail)));
                        errors++;
                        continue;
                    }
                }

                if (projected >= headroom) {
                    rows.add(err(sheetName, rowNo, name, teacherEmail,
                            AcademicImportI18n.t(lng, Key.ERR_QUOTA_CLASS, quota.planDisplayName(), quota.limit())));
                    errors++;
                    continue;
                }
                projected++;

                if (commit) {
                    classRepository.save(ClassEntity.builder()
                            .partnerId(partnerId)
                            .className(name)
                            .note(note.isBlank() ? null : note)
                            // Mac dinh 20 khop default cua form tao lop le -> hanh vi nhat quan 2 duong.
                            .capacity(capacity != null ? capacity : 20)
                            .numberOfSessions(sessions)
                            .teacherId(teacherId)
                            .build());
                    // Ten vua tao gia nhap pool -> chong trung cho cac dong sau trong cung file.
                    existingClassNames.add(nameKey);
                }

                rows.add(new RowResult(sheetName, rowNo, KIND_CLASS, name, teacherEmail,
                        RowStatus.CREATE, AcademicImportI18n.t(lng, Key.MSG_CREATE_CLASS)));
                created++;
            }
        } catch (IOException e) {
            log.error("Failed to read class import file", e);
            throw new BusinessException(AcademicImportI18n.t(lng, Key.ERR_READ_FAIL));
        }

        if (rows.isEmpty()) {
            throw new BusinessException(AcademicImportI18n.t(lng, Key.ERR_NO_DATA));
        }

        log.info("Class import [{}]: partner={}, rows={}, created={}, dup={}, err={}",
                commit ? "COMMIT" : "PREVIEW", partnerId, rows.size(), created, duplicates, errors);

        return new BulkImportResult(
                commit, false, null, rows.size(), created, 0, duplicates, errors,
                List.of(new KindCount(KIND_CLASS, created)),
                rows);
    }


    // ══════════════════════════════ Dot A: strict + lich su + file loi ══════════════════════════════

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BulkImportResult importClasses(MultipartFile file, Integer partnerId, ImportOptions options) {
        String lng = com.moovpark.moovparkbackend.utils.LocalizationHelper.resolveLangCode(options.lang());
        int rootTenantId = resolveRootTenantId(partnerId);
        if (options.commit() && options.strict()) {
            BulkImportResult dry = importClasses(file, partnerId, false, options.lang());
            if (dry.errors() > 0) {
                importJobRecorder.record(rootTenantId, options.actorUserId(), ImportJobKind.CLASS, file, true,
                        ImportJob.Status.REJECTED, dry.totalRows(), 0, 0, dry.duplicates(), dry.errors());
                return new BulkImportResult(false, true,
                        AcademicImportI18n.t(lng, Key.ERR_STRICT_REJECTED, String.valueOf(dry.errors())),
                        dry.totalRows(), dry.created(), dry.linked(), dry.duplicates(), dry.errors(),
                        dry.breakdown(), dry.rows());
            }
        }
        BulkImportResult result = importClasses(file, partnerId, options.commit(), options.lang());
        if (options.commit()) {
            importJobRecorder.record(rootTenantId, options.actorUserId(), ImportJobKind.CLASS, file, options.strict(),
                    ImportJob.Status.COMMITTED, result.totalRows(), result.created(), result.linked(),
                    result.duplicates(), result.errors());
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] buildAnnotatedFile(MultipartFile file, Integer partnerId, String lang) {
        String lng = com.moovpark.moovparkbackend.utils.LocalizationHelper.resolveLangCode(lang);
        BulkImportResult preview = importClasses(file, partnerId, false, lang);
        Map<Integer, Annotation> byRow = new HashMap<>();
        for (RowResult rr : preview.rows()) {
            byRow.put(rr.rowNumber(), new Annotation(rr.status().name(), rr.message()));
        }
        try (Workbook wb = openWorkbook(file,
                AcademicImportI18n.t(lng, Key.ERR_NOT_REAL_XLSX), AcademicImportI18n.t(lng, Key.ERR_READ_FAIL))) {
            annotate(wb, Map.of("", byRow),
                    AcademicImportI18n.t(lng, Key.ANNOT_RESULT), AcademicImportI18n.t(lng, Key.ANNOT_REASON));
            return toBytes(wb, AcademicImportI18n.t(lng, Key.ERR_READ_FAIL));
        } catch (IOException e) {
            throw new BusinessException(AcademicImportI18n.t(lng, Key.ERR_READ_FAIL));
        }
    }

    // ══════════════════════════ PRIVATE HELPERS ══════════════════════════

    /**
     * Resolve rootTenantId tu partnerId — cung quy tac voi StudentImportServiceImpl:
     * PARTNER (zone) -> root la partner cha; CENTER/COMPLEX (root) -> chinh id.
     * Dung de tra pool giao vien: giao vien gan voi ROOT tenant, khong gan tung zone.
     */
    private int resolveRootTenantId(Integer partnerId) {
        var partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));
        return partner.getParentId() != null ? partner.getParentId() : partner.getId();
    }

    /** Email (trim + lowercase) -> teacherId. Chi lay giao vien dang hoat dong. */
    private Map<String, Integer> loadTeachersByEmail(int rootTenantId) {
        Map<String, Integer> map = new HashMap<>();
        for (Teacher t : teacherRepository.findByRootTenantId(rootTenantId)) {
            if (!t.isActive() || t.getEmail() == null || t.getEmail().isBlank()) continue;
            // putIfAbsent: du lieu cu co the co 2 giao vien trung email -> giu ban gap dau.
            map.putIfAbsent(t.getEmail().trim().toLowerCase(), t.getId());
        }
        return map;
    }

    /**
     * Ten lop hien co cua DUNG partner nay (khong gom zone khac).
     * WHY khong mo rong ra ca chuoi: {@code existsByClassNameAndPartnerId} o luong tao le cung
     *   chi chan trong pham vi partner — 2 zone khac nhau duoc phep co lop cung ten.
     */
    private Set<String> loadExistingClassNames(Integer partnerId) {
        Set<String> names = new HashSet<>();
        for (ClassEntity c : classRepository.findAllByPartnerId(partnerId)) {
            if (c.getClassName() != null) names.add(normalize(c.getClassName()));
        }
        return names;
    }

    /** Map header -> cot logic. Thieu cot ten lop = file sai dinh dang -> chan ca file. */
    private Map<Col, Integer> mapColumns(Sheet sheet, String lng) {
        Map<Col, Integer> map = new EnumMap<>(Col.class);
        Row header = sheet.getRow(sheet.getFirstRowNum());
        if (header != null) {
            for (int i = header.getFirstCellNum(); i < header.getLastCellNum(); i++) {
                Cell c = header.getCell(i);
                if (c == null) continue;
                Col col = HEADER_LOOKUP.get(normalize(c.toString()));
                if (col != null) map.putIfAbsent(col, i);
            }
        }
        if (!map.containsKey(Col.NAME)) {
            throw new BusinessException(AcademicImportI18n.t(lng, Key.ERR_BAD_FORMAT_CLASS));
        }
        return map;
    }

    private RowResult err(String sheet, int rowNo, String name, String ref, String msg) {
        return new RowResult(sheet, rowNo, KIND_CLASS, name, ref, RowStatus.ERROR, msg);
    }
}
