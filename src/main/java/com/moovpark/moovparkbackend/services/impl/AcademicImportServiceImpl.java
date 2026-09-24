package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.response.BulkImportResult;
import com.moovpark.moovparkbackend.dto.response.BulkImportResult.KindCount;
import com.moovpark.moovparkbackend.dto.response.BulkImportResult.RowResult;
import com.moovpark.moovparkbackend.dto.response.BulkImportResult.RowStatus;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.CourseActivities;
import com.moovpark.moovparkbackend.models.Lesson;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.LessonRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.AcademicImportService;
import com.moovpark.moovparkbackend.services.RevalidationService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import com.moovpark.moovparkbackend.utils.AcademicImportI18n;
import com.moovpark.moovparkbackend.utils.AcademicImportI18n.Key;
import com.moovpark.moovparkbackend.utils.ExcelImportSupport;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import com.moovpark.moovparkbackend.models.ImportJob;
import com.moovpark.moovparkbackend.models.enums.ImportJobKind;
import com.moovpark.moovparkbackend.services.ImportOptions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;

import static com.moovpark.moovparkbackend.utils.ExcelImportSupport.*;

/**
 * Import cay hoc thuat tu Excel 3 sheet: Chuong trinh -> Khoa hoc -> Bai hoc.
 *
 * TRIET LY NOI SHEET BANG TEN (khong bang id):
 *   - Nguoi nhap lieu o trung tam KHONG biet id noi bo. Bat ho tra id = bat ho lam viec cua may.
 *   - Sheet Khoa hoc tro ve chuong trinh qua «Ten chuong trinh»; sheet Bai hoc tro ve khoa hoc
 *     qua «Ten khoa hoc». Ten duoc chuan hoa (bo dau, lowercase) truoc khi so khop nen sai dau
 *     hay khac hoa/thuong van khop.
 *   - Ten da ton tai trong trung tam -> LINK (dung lai, KHONG ghi de du lieu cu). Day la diem
 *     khac biet quan trong so voi import hoc vien: o day "trung ten" thuong la Y DINH cua user
 *     (them khoa vao chuong trinh san co), khong phai loi.
 *
 * TRIET LY GOP BAI HOC:
 *   - 1 bai hoc co NHIEU hoat dong. Excel la bang phang nen user viet moi hoat dong 1 dong,
 *     lap lai ten bai hoc. He thong gom cac dong cung «Ten bai hoc» (trong cung khoa hoc)
 *     thanh 1 Lesson, moi dong thanh 1 hang trong bang hoat dong.
 *   - Cot hoat dong KHONG co dinh: moi cot khong phai 3 cot co dinh deu tro thanh 1 cot cua
 *     bang hoat dong, lay nguyen ten header. Nho vay tung trung tam tu dinh nghia giao an
 *     ma khong can doi code. Ket qua serialize dung shape {"Activities":{"Columns","Rows"}}
 *     ma app giao vien dang doc.
 *
 * KIEN TRUC 2 PHA dung chung pipeline (DRY): parse -> validate -> classify. Pha commit chay
 *   y het pha preview, chi khac buoc ghi DB.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AcademicImportServiceImpl implements AcademicImportService {

    private final AcademicProgramRepository programRepository;
    private final CourseRepository courseRepository;
    private final LessonRepository lessonRepository;
    private final PartnerRepository partnerRepository;
    private final PlanQuotaValidator quotaValidator;
    private final RevalidationService revalidationService;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;
    private final ImportJobRecorder importJobRecorder;

    /** Dot A: tran file/dong (docs/MIGRATION_CENTER_PLAN.md §2 A5). Dot B bo tran qua job nen. */
    public static final int MAX_ROWS = 3_000;
    public static final int MAX_FILE_MB = 5;

    /** Ten mau (moi ngon ngu, da chuan hoa) — dong du lieu khop = user chep vi du tu sheet Huong dan. */
    private static final Set<String> SAMPLE_PROGRAM_NAMES = sampleSet(Key.EX_PROG_NAME);
    private static final Set<String> SAMPLE_COURSE_TITLES = sampleSet(Key.EX_COURSE_TITLE);
    private static final Set<String> SAMPLE_LESSON_TITLES = sampleSet(Key.EX_LESSON_TITLE);

    private static Set<String> sampleSet(Key key) {
        Set<String> s = new HashSet<>();
        for (String lang : LocalizationHelper.SUPPORTED_LANGS) s.add(normalize(AcademicImportI18n.t(lang, key)));
        return s;
    }

    /**
     * Dong vi du cho 3 sheet (0=chuong trinh, 1=khoa, 2=bai). Chi ghi vao sheet Huong dan;
     * test round-trip cung dung ham nay de dung file thu (voi ten DA DOI de khong dinh rao isSample*).
     */
    static Map<Integer, List<String[]>> sampleRows(String lng) {
        Map<Integer, List<String[]>> m = new HashMap<>();
        m.put(0, List.<String[]>of(new String[] {
                AcademicImportI18n.t(lng, Key.EX_PROG_NAME), AcademicImportI18n.t(lng, Key.EX_PROG_DESC) }));
        m.put(1, List.<String[]>of(new String[] {
                AcademicImportI18n.t(lng, Key.EX_PROG_NAME), AcademicImportI18n.t(lng, Key.EX_COURSE_TITLE),
                AcademicImportI18n.t(lng, Key.EX_COURSE_LEVEL), "12" }));
        // 2 dong CUNG mot bai hoc → minh hoa quy tac gop nhieu hoat dong.
        m.put(2, List.of(
                new String[] {
                        AcademicImportI18n.t(lng, Key.EX_COURSE_TITLE), AcademicImportI18n.t(lng, Key.EX_LESSON_TITLE),
                        AcademicImportI18n.t(lng, Key.EX_LESSON_DESC), AcademicImportI18n.t(lng, Key.EX_ACT_TIME),
                        AcademicImportI18n.t(lng, Key.EX_ACT_ACTIVITY), AcademicImportI18n.t(lng, Key.EX_ACT_NOTE) },
                new String[] {
                        AcademicImportI18n.t(lng, Key.EX_COURSE_TITLE), AcademicImportI18n.t(lng, Key.EX_LESSON_TITLE),
                        "", AcademicImportI18n.t(lng, Key.EX_ACT_TIME),
                        AcademicImportI18n.t(lng, Key.EX_ACT_ACTIVITY), AcademicImportI18n.t(lng, Key.EX_ACT_NOTE) }));
        return m;
    }

    static boolean isSampleProgram(String name) { return SAMPLE_PROGRAM_NAMES.contains(normalize(name)); }
    static boolean isSampleCourse(String title) { return SAMPLE_COURSE_TITLES.contains(normalize(title)); }
    static boolean isSampleLesson(String title) { return SAMPLE_LESSON_TITLES.contains(normalize(title)); }


    /** Ma loai thuc the tra ve FE (FE map sang nhan i18n cua no). */
    private static final String KIND_PROGRAM = "PROGRAM";
    private static final String KIND_COURSE = "COURSE";
    private static final String KIND_LESSON = "LESSON";

    // ───────────────────────── Cot logic tung sheet ─────────────────────────

    private enum ProgCol { NAME, DESC }
    private enum CourseCol { PROGRAM, TITLE, LEVEL, TOTAL_LESSONS }
    private enum LessonCol { COURSE, TITLE, DESC }

    private static final Key[] PROG_HEADERS = { Key.H_PROG_NAME, Key.H_PROG_DESC };
    private static final Key[] COURSE_HEADERS = {
            Key.H_COURSE_PROGRAM, Key.H_COURSE_TITLE, Key.H_COURSE_LEVEL, Key.H_COURSE_TOTAL_LESSONS };
    private static final Key[] LESSON_HEADERS = {
            Key.H_LESSON_COURSE, Key.H_LESSON_TITLE, Key.H_LESSON_DESC };
    /** Cot hoat dong mac dinh trong template — user duoc doi ten / them / bot tuy y. */
    private static final Key[] ACTIVITY_HEADERS = { Key.H_ACT_TIME, Key.H_ACT_ACTIVITY, Key.H_ACT_NOTE };

    // Reverse-lookup header da ngon ngu: xem ExcelImportSupport.buildHeaderLookup.
    private static final Map<String, ProgCol> PROG_LOOKUP =
            buildHeaderLookup(ProgCol.values(), (lang, i) -> AcademicImportI18n.t(lang, PROG_HEADERS[i]));
    private static final Map<String, CourseCol> COURSE_LOOKUP =
            buildHeaderLookup(CourseCol.values(), (lang, i) -> AcademicImportI18n.t(lang, COURSE_HEADERS[i]));
    private static final Map<String, LessonCol> LESSON_LOOKUP =
            buildHeaderLookup(LessonCol.values(), (lang, i) -> AcademicImportI18n.t(lang, LESSON_HEADERS[i]));

    // ══════════════════════════════ TEMPLATE ══════════════════════════════

    @Override
    public byte[] buildTemplate(String lang) {
        String lng = LocalizationHelper.resolveLangCode(lang); // chuan hoa 1 lan o bien gioi

        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle head = headerStyle(wb);

            // ── Sheet 1: Chuong trinh ──
            Sheet programs = wb.createSheet(AcademicImportI18n.t(lng, Key.SHEET_PROGRAMS));
            writeHeader(programs, headerTexts(lng, PROG_HEADERS), head);
            // Sheet du lieu CHI co header — dong vi du nam o sheet Huong dan (dot A: user quen xoa
            // vi du → tao chuong trinh "mau" that; BE con rao thu 2 isSampleRow()).

            // ── Sheet 2: Khoa hoc ──
            Sheet courses = wb.createSheet(AcademicImportI18n.t(lng, Key.SHEET_COURSES));
            writeHeader(courses, headerTexts(lng, COURSE_HEADERS), head);

            // ── Sheet 3: Bai hoc (3 cot co dinh + 3 cot hoat dong mac dinh) ──
            Sheet lessons = wb.createSheet(AcademicImportI18n.t(lng, Key.SHEET_LESSONS));
            String[] lessonHead = new String[LESSON_HEADERS.length + ACTIVITY_HEADERS.length];
            System.arraycopy(headerTexts(lng, LESSON_HEADERS), 0, lessonHead, 0, LESSON_HEADERS.length);
            System.arraycopy(headerTexts(lng, ACTIVITY_HEADERS), 0, lessonHead, LESSON_HEADERS.length, ACTIVITY_HEADERS.length);
            writeHeader(lessons, lessonHead, head);

            // ── Sheet 4: Huong dan (+ 3 bang vi du) ──
            Sheet guide = wb.createSheet(AcademicImportI18n.t(lng, Key.SHEET_GUIDE));
            String[] lines = {
                    AcademicImportI18n.t(lng, Key.GUIDE_ACADEMIC_TITLE),
                    "",
                    AcademicImportI18n.t(lng, Key.GUIDE_A1),
                    AcademicImportI18n.t(lng, Key.GUIDE_A2),
                    AcademicImportI18n.t(lng, Key.GUIDE_A3),
                    AcademicImportI18n.t(lng, Key.GUIDE_A4),
                    AcademicImportI18n.t(lng, Key.GUIDE_A5),
                    AcademicImportI18n.t(lng, Key.GUIDE_A6),
                    AcademicImportI18n.t(lng, Key.GUIDE_A7),
                    AcademicImportI18n.t(lng, Key.GUIDE_A8),
                    AcademicImportI18n.t(lng, Key.GUIDE_STRICT, String.valueOf(MAX_ROWS)),
                    "",
            };
            writeGuideSheet(guide, lines);
            int r = lines.length;
            Map<Integer, List<String[]>> samples = sampleRows(lng);
            r = ExcelImportSupport.writeExampleTable(guide, r,
                    AcademicImportI18n.t(lng, Key.EX_TABLE_TITLE) + " " + AcademicImportI18n.t(lng, Key.SHEET_PROGRAMS),
                    headerTexts(lng, PROG_HEADERS), samples.get(0), head);
            r = ExcelImportSupport.writeExampleTable(guide, r,
                    AcademicImportI18n.t(lng, Key.EX_TABLE_TITLE) + " " + AcademicImportI18n.t(lng, Key.SHEET_COURSES),
                    headerTexts(lng, COURSE_HEADERS), samples.get(1), head);
            ExcelImportSupport.writeExampleTable(guide, r,
                    AcademicImportI18n.t(lng, Key.EX_TABLE_TITLE) + " " + AcademicImportI18n.t(lng, Key.SHEET_LESSONS),
                    lessonHead, samples.get(2), head);
            for (int i = 1; i < lessonHead.length; i++) guide.setColumnWidth(i, 22 * 256);

            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            log.error("Failed to build academic import template", e);
            throw new BusinessException(AcademicImportI18n.t(lng, Key.TEMPLATE_BUILD_FAILED));
        }
    }

    private String[] headerTexts(String lng, Key[] keys) {
        String[] out = new String[keys.length];
        for (int i = 0; i < keys.length; i++) out[i] = AcademicImportI18n.t(lng, keys[i]);
        return out;
    }

    // ══════════════════════════════ IMPORT ══════════════════════════════

    @Override
    // ATOMIC all-or-nothing: ca cay (chuong trinh + khoa + bai) nam trong 1 transaction.
    // Bat ky loi nao giua chung -> rollback SACH, khong de lai cay dang dở (vd co khoa hoc
    // nhung mat chuong trinh cha). rollbackFor = Exception.class de bao gom ca checked exception.
    @Transactional(rollbackFor = Exception.class)
    public BulkImportResult importAcademic(MultipartFile file, Integer partnerId, boolean commit, String lang) {
        String lng = LocalizationHelper.resolveLangCode(lang);
        validateXlsx(file,
                AcademicImportI18n.t(lng, Key.ERR_FILE_REQUIRED),
                AcademicImportI18n.t(lng, Key.ERR_ONLY_XLSX));
        assertFileSize(file, MAX_FILE_MB, AcademicImportI18n.t(lng, Key.ERR_FILE_TOO_LARGE, String.valueOf(MAX_FILE_MB)));

        String srcLang = partnerRepository.findById(partnerId).map(p -> p.getSourceLang()).orElse(null);
        Ctx ctx = new Ctx(partnerId, commit, lng, srcLang);

        // openWorkbook quy loi dinh dang cua POI (RuntimeException) ve BusinessException →
        // user nhan 4xx co huong dan thay vi 500. Xem ExcelImportSupport.openWorkbook.
        try (Workbook wb = openWorkbook(file,
                AcademicImportI18n.t(lng, Key.ERR_NOT_REAL_XLSX),
                AcademicImportI18n.t(lng, Key.ERR_READ_FAIL))) {
            Sheet programSheet = findSheet(wb, lng, Key.SHEET_PROGRAMS, 0);
            Sheet courseSheet = findSheet(wb, lng, Key.SHEET_COURSES, 1);
            Sheet lessonSheet = findSheet(wb, lng, Key.SHEET_LESSONS, 2);

            if (programSheet == null && courseSheet == null && lessonSheet == null) {
                throw new BusinessException(AcademicImportI18n.t(lng, Key.ERR_BAD_FORMAT_ACADEMIC));
            }
            int dataRows = countDataRows(programSheet, courseSheet, lessonSheet);
            if (dataRows > MAX_ROWS) {
                throw new BusinessException(AcademicImportI18n.t(lng, Key.ERR_TOO_MANY_ROWS, String.valueOf(dataRows), String.valueOf(MAX_ROWS)));
            }

            preloadExisting(ctx);

            // THU TU BAT BUOC: chuong trinh truoc (khoa hoc can id cha), roi khoa, roi bai.
            if (programSheet != null) processPrograms(programSheet, ctx);
            if (courseSheet != null) processCourses(courseSheet, ctx);
            if (lessonSheet != null) processLessons(lessonSheet, ctx);

        } catch (IOException e) {
            log.error("Failed to read academic import file", e);
            throw new BusinessException(AcademicImportI18n.t(lng, Key.ERR_READ_FAIL));
        }

        if (ctx.rows.isEmpty()) {
            throw new BusinessException(AcademicImportI18n.t(lng, Key.ERR_NO_DATA));
        }

        if (commit) {
            // 1 lan sau khi ghi xong ca cay — khong goi trong vong lap (N request revalidate vo ich).
            revalidationService.invalidateByPartnerId(partnerId);
        }

        log.info("Academic import [{}]: partner={}, rows={}, programs={}, courses={}, lessons={}, link={}, dup={}, err={}",
                commit ? "COMMIT" : "PREVIEW", partnerId, ctx.rows.size(),
                ctx.createdPrograms, ctx.createdCourses, ctx.createdLessons, ctx.linked, ctx.duplicates, ctx.errors);

        return new BulkImportResult(
                commit, false, null,
                ctx.rows.size(),
                ctx.createdPrograms + ctx.createdCourses + ctx.createdLessons,
                ctx.linked, ctx.duplicates, ctx.errors,
                List.of(
                        new KindCount(KIND_PROGRAM, ctx.createdPrograms),
                        new KindCount(KIND_COURSE, ctx.createdCourses),
                        new KindCount(KIND_LESSON, ctx.createdLessons)),
                ctx.rows);
    }


    // ══════════════════════════════ Dot A: strict + lich su + file loi ══════════════════════════════

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BulkImportResult importAcademic(MultipartFile file, Integer partnerId, ImportOptions options) {
        String lng = LocalizationHelper.resolveLangCode(options.lang());
        if (options.commit() && options.strict()) {
            BulkImportResult dry = importAcademic(file, partnerId, false, options.lang());
            if (dry.errors() > 0) {
                importJobRecorder.record(partnerId, options.actorUserId(), ImportJobKind.ACADEMIC, file, true,
                        ImportJob.Status.REJECTED, dry.totalRows(), 0, 0, dry.duplicates(), dry.errors());
                return new BulkImportResult(false, true,
                        AcademicImportI18n.t(lng, Key.ERR_STRICT_REJECTED, String.valueOf(dry.errors())),
                        dry.totalRows(), dry.created(), dry.linked(), dry.duplicates(), dry.errors(),
                        dry.breakdown(), dry.rows());
            }
        }
        BulkImportResult result = importAcademic(file, partnerId, options.commit(), options.lang());
        if (options.commit()) {
            importJobRecorder.record(partnerId, options.actorUserId(), ImportJobKind.ACADEMIC, file, options.strict(),
                    ImportJob.Status.COMMITTED, result.totalRows(), result.created(), result.linked(),
                    result.duplicates(), result.errors());
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] buildAnnotatedFile(MultipartFile file, Integer partnerId, String lang) {
        String lng = LocalizationHelper.resolveLangCode(lang);
        BulkImportResult preview = importAcademic(file, partnerId, false, lang);
        Map<String, Map<Integer, Annotation>> bySheet = new HashMap<>();
        for (BulkImportResult.RowResult rr : preview.rows()) {
            bySheet.computeIfAbsent(rr.sheet() == null ? "" : rr.sheet(), k -> new HashMap<>())
                    .put(rr.rowNumber(), new Annotation(rr.status().name(), rr.message()));
        }
        try (Workbook wb = openWorkbook(file,
                AcademicImportI18n.t(lng, Key.ERR_NOT_REAL_XLSX), AcademicImportI18n.t(lng, Key.ERR_READ_FAIL))) {
            annotate(wb, bySheet, AcademicImportI18n.t(lng, Key.ANNOT_RESULT), AcademicImportI18n.t(lng, Key.ANNOT_REASON));
            return toBytes(wb, AcademicImportI18n.t(lng, Key.ERR_READ_FAIL));
        } catch (IOException e) {
            throw new BusinessException(AcademicImportI18n.t(lng, Key.ERR_READ_FAIL));
        }
    }

    // ───────────────────────── Preload du lieu da co ─────────────────────────

    /**
     * Nap 1 lan toan bo cay hien co cua partner de tranh N+1 trong vong lap dong.
     *
     * Khoa dung ten DA CHUAN HOA vi file cua user chi co ten:
     *   - chuong trinh: normalize(ten)
     *   - khoa hoc:     normalize(ten chuong trinh) + "|" + normalize(ten khoa)
     *   - bai hoc:      khoa-cua-khoa-hoc + "|" + normalize(ten bai)
     */
    private void preloadExisting(Ctx ctx) {
        Map<Integer, String> programKeyById = new HashMap<>();
        for (AcademicProgram p : programRepository.findByPartnerId(ctx.partnerId)) {
            String key = normalize(p.getName());
            programKeyById.put(p.getId(), key);
            // putIfAbsent: du lieu cu co the co 2 chuong trinh trung ten -> giu ban gap dau.
            ctx.programIdByKey.putIfAbsent(key, p.getId());
            ctx.programKeys.add(key);
        }

        Map<Integer, String> courseKeyById = new HashMap<>();
        for (Course c : courseRepository.findByPartnerId(ctx.partnerId)) {
            String progKey = programKeyById.get(c.getProgramId());
            if (progKey == null) continue; // khoa mo coi (chuong trinh ngoai scope) -> bo qua
            String key = progKey + "|" + normalize(c.getTitle());
            courseKeyById.put(c.getId(), key);
            ctx.courseIdByKey.putIfAbsent(key, c.getId());
            ctx.courseKeys.add(key);
            ctx.courseKeysByTitle.computeIfAbsent(normalize(c.getTitle()), k -> new ArrayList<>()).add(key);
        }

        if (!courseKeyById.isEmpty()) {
            for (Lesson l : lessonRepository.findByCourseIdIn(new ArrayList<>(courseKeyById.keySet()))) {
                String courseKey = courseKeyById.get(l.getCourseId());
                if (courseKey != null) ctx.lessonKeys.add(courseKey + "|" + normalize(l.getTitle()));
            }
        }
    }

    // ───────────────────────── Sheet 1: Chuong trinh ─────────────────────────

    private void processPrograms(Sheet sheet, Ctx ctx) {
        Map<ProgCol, Integer> cols = mapColumns(sheet, PROG_LOOKUP, ProgCol.class);
        if (!cols.containsKey(ProgCol.NAME)) return; // sheet khong nhan dien duoc -> bo qua, khong lam vo ca file
        String sheetName = sheet.getSheetName();
        DataFormatter fmt = new DataFormatter();

        // Quota chi ap o cap CHUONG TRINH (goi gioi han o day; khoa/bai la unlimited).
        // Snapshot headroom 1 lan vi ca import nam trong 1 transaction.
        var quota = quotaValidator.resolve(QuotaResource.PROGRAM, ctx.partnerId);
        int headroom = quota.remaining();
        int projected = 0;

        Set<String> seenInFile = new HashSet<>();

        for (int r = sheet.getFirstRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (isBlankRow(row, cols.values(), fmt)) continue;
            int rowNo = r + 1;

            String name = cell(row, cols.get(ProgCol.NAME), fmt);
            String desc = cell(row, cols.get(ProgCol.DESC), fmt);

            if (name.isBlank()) {
                ctx.error(sheetName, rowNo, KIND_PROGRAM, name, null, Key.ERR_MISSING_PROG_NAME);
                continue;
            }
            if (isSampleProgram(name)) {
                ctx.error(sheetName, rowNo, KIND_PROGRAM, name, null, Key.ERR_SAMPLE_ROW);
                continue;
            }

            String key = normalize(name);
            if (!seenInFile.add(key)) {
                ctx.duplicate(sheetName, rowNo, KIND_PROGRAM, name, null, Key.DUP_PROGRAM);
                continue;
            }
            // Da co trong trung tam -> DUNG LAI lam cha cho khoa hoc, KHONG ghi de mo ta cu.
            if (ctx.programKeys.contains(key)) {
                ctx.link(sheetName, rowNo, KIND_PROGRAM, name, null, Key.MSG_LINK_PROGRAM);
                continue;
            }

            if (projected >= headroom) {
                ctx.errorRaw(sheetName, rowNo, KIND_PROGRAM, name, null,
                        AcademicImportI18n.t(ctx.lng, Key.ERR_QUOTA_PROGRAM, quota.planDisplayName(), quota.limit()));
                continue;
            }
            projected++;

            // Dang ky key NGAY o pha preview (chua co id) de sheet Khoa hoc ben duoi coi la hop le.
            ctx.programKeys.add(key);

            if (ctx.commit) {
                AcademicProgram saved = programRepository.save(AcademicProgram.builder()
                        .partnerId(ctx.partnerId)
                        .name(name)
                        .description(desc.isBlank() ? null : desc)
                        .build());
                ctx.programIdByKey.put(key, saved.getId());
                publishTranslate(ctx, "academic_program", saved.getId(), "name", saved.getName());
                publishTranslate(ctx, "academic_program", saved.getId(), "description", saved.getDescription());
            }

            ctx.create(sheetName, rowNo, KIND_PROGRAM, name, null, Key.MSG_CREATE_PROGRAM);
            ctx.createdPrograms++;
        }
    }

    // ───────────────────────── Sheet 2: Khoa hoc ─────────────────────────

    private void processCourses(Sheet sheet, Ctx ctx) {
        Map<CourseCol, Integer> cols = mapColumns(sheet, COURSE_LOOKUP, CourseCol.class);
        if (!cols.containsKey(CourseCol.TITLE)) return;
        String sheetName = sheet.getSheetName();
        DataFormatter fmt = new DataFormatter();

        Set<String> seenInFile = new HashSet<>();

        for (int r = sheet.getFirstRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (isBlankRow(row, cols.values(), fmt)) continue;
            int rowNo = r + 1;

            String programName = cell(row, cols.get(CourseCol.PROGRAM), fmt);
            String title = cell(row, cols.get(CourseCol.TITLE), fmt);
            String level = cell(row, cols.get(CourseCol.LEVEL), fmt);
            String totalRaw = cell(row, cols.get(CourseCol.TOTAL_LESSONS), fmt);

            if (title.isBlank()) {
                ctx.error(sheetName, rowNo, KIND_COURSE, title, programName, Key.ERR_MISSING_COURSE_TITLE);
                continue;
            }
            if (isSampleCourse(title)) {
                ctx.error(sheetName, rowNo, KIND_COURSE, title, programName, Key.ERR_SAMPLE_ROW);
                continue;
            }
            if (programName.isBlank()) {
                ctx.error(sheetName, rowNo, KIND_COURSE, title, null, Key.ERR_MISSING_COURSE_PROGRAM);
                continue;
            }

            String progKey = normalize(programName);
            if (!ctx.programKeys.contains(progKey)) {
                ctx.errorRaw(sheetName, rowNo, KIND_COURSE, title, programName,
                        AcademicImportI18n.t(ctx.lng, Key.ERR_PROGRAM_NOT_FOUND, programName));
                continue;
            }

            Integer totalLessons;
            try {
                totalLessons = parsePositiveInt(totalRaw);
            } catch (IllegalArgumentException e) {
                ctx.error(sheetName, rowNo, KIND_COURSE, title, programName, Key.ERR_INVALID_NUMBER);
                continue;
            }

            String key = progKey + "|" + normalize(title);
            if (!seenInFile.add(key)) {
                ctx.duplicate(sheetName, rowNo, KIND_COURSE, title, programName, Key.DUP_COURSE);
                continue;
            }
            if (ctx.courseKeys.contains(key)) {
                ctx.link(sheetName, rowNo, KIND_COURSE, title, programName, Key.MSG_LINK_COURSE);
                continue;
            }

            ctx.courseKeys.add(key);
            ctx.courseKeysByTitle.computeIfAbsent(normalize(title), k -> new ArrayList<>()).add(key);

            if (ctx.commit) {
                Integer programId = ctx.programIdByKey.get(progKey);
                if (programId == null) {
                    // Khong the xay ra: programKeys chua key nay nghia la chuong trinh da ton tai
                    // hoac vua duoc tao ngay tren (co id). Giu nhanh nay de fail nhanh neu logic doi.
                    throw new IllegalStateException("Program id missing for key after commit: " + progKey);
                }
                Course saved = courseRepository.save(Course.builder()
                        .partnerId(ctx.partnerId)
                        .programId(programId)
                        .title(title)
                        .level(level.isBlank() ? null : level)
                        .totalLessons(totalLessons)
                        // Bang hoat dong CAP KHOA de rong: giao an chi tiet nam o tung Bai hoc
                        // (sheet 3). Giu shape rong thay vi null de dong bo voi createCourse.
                        .activities(new CourseActivities(title, List.of(), List.of()))
                        .build());
                ctx.courseIdByKey.put(key, saved.getId());
                publishTranslate(ctx, "course", saved.getId(), "title", saved.getTitle());
                publishTranslate(ctx, "course", saved.getId(), "level", saved.getLevel());
            }

            ctx.create(sheetName, rowNo, KIND_COURSE, title, programName, Key.MSG_CREATE_COURSE);
            ctx.createdCourses++;
        }
    }

    // ───────────────────────── Sheet 3: Bai hoc ─────────────────────────

    /** Ban nhap 1 bai hoc — gom tu nhieu dong Excel cung «Ten bai hoc» trong cung khoa hoc. */
    private static final class LessonDraft {
        int firstRowNo;
        String courseRef;         // ten khoa hoc user go (giu nguyen de hien lai cho user)
        String courseKey;         // khoa noi bo da resolve
        String title;
        String description = "";
        final List<Map<String, String>> activityRows = new ArrayList<>();
    }

    private void processLessons(Sheet sheet, Ctx ctx) {
        Map<LessonCol, Integer> cols = mapColumns(sheet, LESSON_LOOKUP, LessonCol.class);
        if (!cols.containsKey(LessonCol.TITLE)) return;
        String sheetName = sheet.getSheetName();
        DataFormatter fmt = new DataFormatter();

        // Cot hoat dong = MOI cot khong phai 3 cot co dinh va co header khong rong.
        // Giu thu tu xuat hien de bang hoat dong hien dung thu tu user thiet ke.
        LinkedHashMap<Integer, String> activityCols = resolveActivityColumns(sheet, cols, fmt);

        // Gom theo bai hoc TRUOC, phan loai SAU: mot bai trai nhieu dong nen khong the
        // quyet dinh CREATE/DUPLICATE ngay tren tung dong.
        LinkedHashMap<String, LessonDraft> drafts = new LinkedHashMap<>();
        // Cac o can doc de nhan dien dong trong = cot co dinh + cot hoat dong.
        List<Integer> allCols = new ArrayList<>(cols.values());
        allCols.addAll(activityCols.keySet());

        for (int r = sheet.getFirstRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (isBlankRow(row, allCols, fmt)) continue;
            int rowNo = r + 1;

            String courseRef = cell(row, cols.get(LessonCol.COURSE), fmt);
            String title = cell(row, cols.get(LessonCol.TITLE), fmt);
            String desc = cell(row, cols.get(LessonCol.DESC), fmt);

            if (title.isBlank()) {
                ctx.error(sheetName, rowNo, KIND_LESSON, title, courseRef, Key.ERR_MISSING_LESSON_TITLE);
                continue;
            }
            if (isSampleLesson(title)) {
                ctx.error(sheetName, rowNo, KIND_LESSON, title, courseRef, Key.ERR_SAMPLE_ROW);
                continue;
            }
            if (courseRef.isBlank()) {
                ctx.error(sheetName, rowNo, KIND_LESSON, title, null, Key.ERR_MISSING_LESSON_COURSE);
                continue;
            }

            // Sheet Bai hoc chi co TEN KHOA (khong co ten chuong trinh) -> resolve theo ten khoa.
            List<String> matches = ctx.courseKeysByTitle.get(normalize(courseRef));
            if (matches == null || matches.isEmpty()) {
                ctx.errorRaw(sheetName, rowNo, KIND_LESSON, title, courseRef,
                        AcademicImportI18n.t(ctx.lng, Key.ERR_COURSE_NOT_FOUND, courseRef));
                continue;
            }
            if (matches.size() > 1) {
                // Cung ten khoa o nhieu chuong trinh -> khong doan bua, bat user doi ten cho phan biet.
                ctx.errorRaw(sheetName, rowNo, KIND_LESSON, title, courseRef,
                        AcademicImportI18n.t(ctx.lng, Key.ERR_COURSE_AMBIGUOUS, courseRef));
                continue;
            }
            String courseKey = matches.get(0);

            String draftKey = courseKey + "|" + normalize(title);
            LessonDraft draft = drafts.computeIfAbsent(draftKey, k -> {
                LessonDraft d = new LessonDraft();
                d.firstRowNo = rowNo;
                d.courseRef = courseRef;
                d.courseKey = courseKey;
                d.title = title;
                return d;
            });
            // Mo ta lay o dong DAU co noi dung — cac dong sau cua cung bai thuong de trong.
            if (draft.description.isBlank() && !desc.isBlank()) draft.description = desc;

            Map<String, String> activityRow = new LinkedHashMap<>();
            boolean anyValue = false;
            for (Map.Entry<Integer, String> ac : activityCols.entrySet()) {
                String v = cell(row, ac.getKey(), fmt);
                activityRow.put(ac.getValue(), v);
                if (!v.isBlank()) anyValue = true;
            }
            // Dong khong co gia tri hoat dong nao = dong khai bao bai hoc thuan -> khong tao hang rong.
            if (anyValue) draft.activityRows.add(activityRow);
        }

        List<String> columnNames = new ArrayList<>(activityCols.values());
        for (LessonDraft d : drafts.values()) {
            if (ctx.lessonKeys.contains(d.courseKey + "|" + normalize(d.title))) {
                ctx.duplicate(sheetName, d.firstRowNo, KIND_LESSON, d.title, d.courseRef, Key.DUP_LESSON);
                continue;
            }
            ctx.lessonKeys.add(d.courseKey + "|" + normalize(d.title));

            if (ctx.commit) {
                Integer courseId = ctx.courseIdByKey.get(d.courseKey);
                if (courseId == null) {
                    throw new IllegalStateException("Course id missing for key after commit: " + d.courseKey);
                }
                Lesson saved = lessonRepository.save(Lesson.builder()
                        .courseId(courseId)
                        .title(d.title)
                        .description(d.description.isBlank() ? null : d.description)
                        .content(serializeActivities(columnNames, d.activityRows))
                        .build());
                publishTranslate(ctx, "lesson", saved.getId(), "title", saved.getTitle());
                publishTranslate(ctx, "lesson", saved.getId(), "content", saved.getContent());
                publishTranslate(ctx, "lesson", saved.getId(), "description", saved.getDescription());
            }

            ctx.createRaw(sheetName, d.firstRowNo, KIND_LESSON, d.title, d.courseRef,
                    AcademicImportI18n.t(ctx.lng, Key.MSG_CREATE_LESSON, d.activityRows.size()));
            ctx.createdLessons++;
        }
    }

    /**
     * Nhan dien cac cot HOAT DONG cua sheet Bai hoc = cot co header khong rong va khong phai
     * 1 trong 3 cot co dinh. Ten cot giu NGUYEN VAN (khong normalize) vi no tro thanh tieu de
     * hien thi trong bang hoat dong tren app giao vien.
     */
    private LinkedHashMap<Integer, String> resolveActivityColumns(
            Sheet sheet, Map<LessonCol, Integer> fixedCols, DataFormatter fmt) {

        LinkedHashMap<Integer, String> out = new LinkedHashMap<>();
        Row header = sheet.getRow(sheet.getFirstRowNum());
        if (header == null) return out;

        Set<Integer> fixed = new HashSet<>(fixedCols.values());
        for (int i = header.getFirstCellNum(); i < header.getLastCellNum(); i++) {
            if (fixed.contains(i)) continue;
            String name = cell(header, i, fmt);
            if (name.isBlank()) continue;
            out.put(i, name);
        }
        return out;
    }

    /**
     * Serialize bang hoat dong sang DUNG shape app giao vien doc:
     * {@code {"Activities":{"Columns":[...],"Rows":[{...}]}}}.
     *
     * WHY khong de content = null khi khong co hoat dong?
     *   -> App mobile parse content va bao loi khi shape la. Ghi shape rong (Rows: []) an toan hon
     *      cho ca 2 phia va giong het thu form web dang gui.
     */
    private String serializeActivities(List<String> columns, List<Map<String, String>> rows) {
        // Chi giu key thuoc columns -> khong ro ri cot da bi user xoa khoi header.
        List<Map<String, String>> cleanRows = new ArrayList<>(rows.size());
        for (Map<String, String> r : rows) {
            Map<String, String> clean = new LinkedHashMap<>();
            for (String c : columns) clean.put(c, r.getOrDefault(c, ""));
            cleanRows.add(clean);
        }
        try {
            return objectMapper.writeValueAsString(
                    Map.of("Activities", Map.of("Columns", columns, "Rows", cleanRows)));
        } catch (JsonProcessingException e) {
            // Khong the xay ra voi Map<String,String> thuan; ghi shape rong con hon lam vo ca import.
            log.warn("Failed to serialize lesson activities, falling back to empty shape", e);
            return "{\"Activities\":{\"Columns\":[],\"Rows\":[]}}";
        }
    }

    // ───────────────────────── Helpers dung chung ─────────────────────────

    /**
     * Tim sheet theo TEN da dich (thu ca 6 ngon ngu), fallback ve vi tri index cua template.
     *
     * WHY fallback theo index?
     *   -> User hay doi ten sheet ("Chuong trinh 2026"). Vi tri sheet thi hiem khi bi dao.
     *      Hai tang nay cong lai chiu duoc ca 2 kieu chinh sua thuong gap.
     */
    private Sheet findSheet(Workbook wb, String lng, Key nameKey, int fallbackIndex) {
        for (String lang : LocalizationHelper.SUPPORTED_LANGS) {
            String want = normalize(AcademicImportI18n.t(lang, nameKey));
            for (int i = 0; i < wb.getNumberOfSheets(); i++) {
                if (normalize(wb.getSheetName(i)).equals(want)) return wb.getSheetAt(i);
            }
        }
        // Fallback: dung vi tri, nhung KHONG lay nham sheet Huong dan (sheet cuoi cua template).
        if (fallbackIndex < wb.getNumberOfSheets()) {
            Sheet s = wb.getSheetAt(fallbackIndex);
            String guide = normalize(AcademicImportI18n.t(lng, Key.SHEET_GUIDE));
            if (!normalize(s.getSheetName()).equals(guide)) return s;
        }
        return null;
    }

    /** Map header -> cot logic bang reverse-lookup da ngon ngu. Cot khong nhan ra -> bo qua. */
    private <C extends Enum<C>> Map<C, Integer> mapColumns(Sheet sheet, Map<String, C> lookup, Class<C> type) {
        Map<C, Integer> map = new EnumMap<>(type);
        Row header = sheet.getRow(sheet.getFirstRowNum());
        if (header == null) return map;
        for (int i = header.getFirstCellNum(); i < header.getLastCellNum(); i++) {
            Cell c = header.getCell(i);
            if (c == null) continue;
            C col = lookup.get(normalize(c.toString()));
            if (col != null) map.putIfAbsent(col, i); // cot trung ten -> giu cot trai nhat
        }
        return map;
    }

    private void publishTranslate(Ctx ctx, String entityType, Integer id, String field, String text) {
        if (text == null || text.isBlank()) return;
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                entityType, id, field, text, ctx.srcLang, ctx.partnerId));
    }

    // ───────────────────────── Context tich luy ─────────────────────────

    /**
     * Gom toan bo state chay xuyen 3 sheet vao 1 object.
     *
     * WHY khong truyen 10 tham so qua tung method?
     *   -> Ba sheet chia se cung tap ban do ten->id va cung bo dem. Truyen roi le se tao chu ky
     *      method dai va de quen cap nhat 1 bien. Object noi bo (private) giu tat ca lien mach.
     */
    private final class Ctx {
        final Integer partnerId;
        final boolean commit;
        final String lng;
        final String srcLang;

        /** Ten chuong trinh (da chuan hoa) -> id. Chi co id khi ban ghi that su ton tai. */
        final Map<String, Integer> programIdByKey = new HashMap<>();
        /** Ten chuong trinh duoc coi la HOP LE (da co trong DB hoac se tao trong file nay). */
        final Set<String> programKeys = new HashSet<>();

        final Map<String, Integer> courseIdByKey = new HashMap<>();
        final Set<String> courseKeys = new HashSet<>();
        /** Ten khoa (chuan hoa) -> danh sach khoa day du. >1 phan tu = ten khoa bi trung giua cac chuong trinh. */
        final Map<String, List<String>> courseKeysByTitle = new HashMap<>();

        final Set<String> lessonKeys = new HashSet<>();

        final List<RowResult> rows = new ArrayList<>();
        int createdPrograms, createdCourses, createdLessons, linked, duplicates, errors;

        Ctx(Integer partnerId, boolean commit, String lng, String srcLang) {
            this.partnerId = partnerId;
            this.commit = commit;
            this.lng = lng;
            this.srcLang = srcLang;
        }

        void create(String sheet, int rowNo, String kind, String name, String ref, Key msg) {
            createRaw(sheet, rowNo, kind, name, ref, AcademicImportI18n.t(lng, msg));
        }

        void createRaw(String sheet, int rowNo, String kind, String name, String ref, String msg) {
            rows.add(new RowResult(sheet, rowNo, kind, name, ref, RowStatus.CREATE, msg));
        }

        void link(String sheet, int rowNo, String kind, String name, String ref, Key msg) {
            rows.add(new RowResult(sheet, rowNo, kind, name, ref, RowStatus.LINK, AcademicImportI18n.t(lng, msg)));
            linked++;
        }

        void duplicate(String sheet, int rowNo, String kind, String name, String ref, Key msg) {
            rows.add(new RowResult(sheet, rowNo, kind, name, ref, RowStatus.DUPLICATE, AcademicImportI18n.t(lng, msg)));
            duplicates++;
        }

        void error(String sheet, int rowNo, String kind, String name, String ref, Key msg) {
            errorRaw(sheet, rowNo, kind, name, ref, AcademicImportI18n.t(lng, msg));
        }

        void errorRaw(String sheet, int rowNo, String kind, String name, String ref, String msg) {
            rows.add(new RowResult(sheet, rowNo, kind, name, ref, RowStatus.ERROR, msg));
            errors++;
        }
    }
}
