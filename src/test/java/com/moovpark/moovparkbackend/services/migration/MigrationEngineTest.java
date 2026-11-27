package com.moovpark.moovparkbackend.services.migration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.MigrationJob;
import com.moovpark.moovparkbackend.models.MigrationRow;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.MoovPassKeyService;
import com.moovpark.moovparkbackend.services.ParentProvisioningService;
import com.moovpark.moovparkbackend.services.TeacherManagementService;
import com.moovpark.moovparkbackend.services.migration.MigrationEngine.ParsedRow;
import com.moovpark.moovparkbackend.services.migration.MigrationEngine.State;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.Mapping;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.SheetProfile;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.Summary;
import org.apache.poi.ss.usermodel.Workbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/**
 * Migration Center — profile/heuristic/parse/preview trên 4 file giả (MIGRATION_CENTER_PLAN B11).
 * Trung tâm trống (mock), preview = không ghi DB. Đủ để khoá hợp đồng mapping + phân loại.
 */
class MigrationEngineTest {

    private static final int ROOT = 7;

    private ParentRepository parentRepository;
    private StudentRepository studentRepository;
    private ClassRepository classRepository;
    private UserRepository userRepository;
    private MigrationEngine engine;
    private com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator quotaValidator;

    @BeforeEach
    void setUp() {
        parentRepository = mock(ParentRepository.class);
        studentRepository = mock(StudentRepository.class);
        classRepository = mock(ClassRepository.class);
        userRepository = mock(UserRepository.class);
        TeacherRepository teacherRepository = mock(TeacherRepository.class);
        StaffRepository staffRepository = mock(StaffRepository.class);
        LeadRepository leadRepository = mock(LeadRepository.class);
        PartnerRepository partnerRepository = mock(PartnerRepository.class);
        ExternalReferenceRepository extRepo = mock(ExternalReferenceRepository.class);

        Partner root = Partner.builder().country("VN").build();
        root.setId(ROOT);
        when(partnerRepository.findById(ROOT)).thenReturn(Optional.of(root));
        when(partnerRepository.findByParentId(ROOT)).thenReturn(List.of());
        when(parentRepository.findByPartnerId(ROOT)).thenReturn(List.of());
        when(studentRepository.findDedupeTuplesByRootTenantId(ROOT)).thenReturn(List.of());
        when(classRepository.findByPartnerId(ROOT)).thenReturn(List.of());
        when(teacherRepository.findByRootTenantId(ROOT)).thenReturn(List.of());
        when(staffRepository.findActiveWithUserByPartnerId(ROOT)).thenReturn(List.of());
        when(leadRepository.findAllByRootScope(ROOT)).thenReturn(List.of());
        when(userRepository.findByUsernameInOrEmailIn(any(), any())).thenReturn(List.of());
        when(extRepo.findByRootPartnerIdAndSourceSystemAndEntityType(anyInt(), any(), any())).thenReturn(List.of());

        engine = new MigrationEngine(parentRepository, studentRepository, mock(StudentClassRepository.class), classRepository,
                teacherRepository, staffRepository, leadRepository, userRepository, partnerRepository,
                mock(RegistrationRequestRepository.class), mock(TuitionChargeRepository.class), extRepo,
                mock(ParentProvisioningService.class), mock(TeacherManagementService.class), mock(MoovPassKeyService.class),
                new ObjectMapper(), quotaValidator = unlimitedStudentQuota());
    }

    private static com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator unlimitedStudentQuota() {
        var validator = mock(com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.class);
        when(validator.resolve(eq(com.moovpark.moovparkbackend.services.quota.QuotaResource.STUDENT), any()))
                .thenReturn(new com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.ResolvedQuota(
                        com.moovpark.moovparkbackend.services.quota.QuotaResource.STUDENT, "Test", -1, 0));
        return validator;
    }

    // ───────────────────────── (a) Excel tay VN ─────────────────────────

    @Test
    void vietnameseHandmade_headerDetectedBelowDecorativeTitle_andColumnsMapped() throws IOException {
        List<SheetProfile> profiles = profile(FakeSourceFiles.vietnameseHandmade());
        assertThat(profiles).hasSize(1);
        SheetProfile p = profiles.get(0);
        assertThat(p.headerRow()).isEqualTo(2);
        assertThat(p.rowCount()).isEqualTo(5); // dòng chỉ có STT vẫn đếm ở profile; engine.parse mới bỏ

        Mapping m = MigrationHeaderMatcher.heuristic(profiles);
        Map<String, String> cols = m.sheets.get(p.name()).columns;
        assertThat(cols).containsEntry("1", "student.fullName")
                .containsEntry("2", "student.dob")
                .containsEntry("3", "student.gender")
                .containsEntry("4", "class.name")
                .containsEntry("5", "parent.fullName")
                .containsEntry("6", "parent.phone")
                .containsEntry("7", "parent.email")
                .containsEntry("8", "balance.paid")
                .containsEntry("9", "balance.due")
                .containsEntry("10", "credits.remaining")
                .containsEntry("11", "student.note");
        assertThat(m.sheets.get(p.name()).entity).isEqualTo("STUDENT");
    }

    @Test
    void preview_blocksStudentRowsBeyondPlanQuota() throws IOException {
        byte[] file = FakeSourceFiles.vietnameseHandmade();
        List<SheetProfile> profiles = profile(file);
        Mapping mapping = MigrationHeaderMatcher.heuristic(profiles);
        // Gói còn đúng 2 chỗ: 4 HS mới trong file → 2 CREATE, 2 ERROR (không dòng nào bị lọt qua hạn mức).
        when(quotaValidator.resolve(eq(com.moovpark.moovparkbackend.services.quota.QuotaResource.STUDENT), any()))
                .thenReturn(new com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.ResolvedQuota(
                        com.moovpark.moovparkbackend.services.quota.QuotaResource.STUDENT, "Professional", 10, 8));

        List<MigrationRow> students = byEntity(preview(file, profiles, mapping), "STUDENT");

        assertThat(students).extracting(MigrationRow::getStatus)
                .containsExactly(MigrationRow.Status.CREATE, MigrationRow.Status.CREATE,
                        MigrationRow.Status.ERROR, MigrationRow.Status.ERROR);
    }

    @Test
    void vietnameseHandmade_preview_dedupesParentAcrossPhoneSpellings_andFlagsUnknownClass() throws IOException {
        byte[] file = FakeSourceFiles.vietnameseHandmade();
        List<SheetProfile> profiles = profile(file);
        Mapping mapping = MigrationHeaderMatcher.heuristic(profiles);
        ClassEntity ballet = ClassEntity.builder().partnerId(ROOT).className("Ballet A").build();
        ballet.setId(11);
        ClassEntity gym = ClassEntity.builder().partnerId(ROOT).className("Gym nhí B").build();
        gym.setId(12);
        when(classRepository.findByPartnerId(ROOT)).thenReturn(List.of(ballet, gym));

        List<MigrationRow> rows = preview(file, profiles, mapping);

        // Dòng 1+2: cùng PH "Nguyễn Thị Hoa" (901234567 mất 0 đầu vs +84 901 234 567) → 1 CREATE + 1 LINK.
        List<MigrationRow> parents = byEntity(rows, "PARENT");
        assertThat(parents).extracting(MigrationRow::getStatus)
                .containsExactly(MigrationRow.Status.CREATE, MigrationRow.Status.LINK, MigrationRow.Status.CREATE, MigrationRow.Status.CREATE);
        // 4 HS đều mới.
        assertThat(byEntity(rows, "STUDENT")).extracting(MigrationRow::getStatus).containsOnly(MigrationRow.Status.CREATE);
        // Lớp có sẵn → LINK báo 1 lần/lớp (Ballet A xuất hiện 2 dòng), lớp lạ → CREATE (Migration Center tạo lớp mới).
        assertThat(byEntity(rows, "CLASS")).extracting(MigrationRow::getStatus)
                .containsExactly(MigrationRow.Status.LINK, MigrationRow.Status.LINK, MigrationRow.Status.CREATE);
        // Nợ: dòng 1 (1.200.000) + dòng 3 (3,500,000) → CREATE; dòng 2 nợ 0 → SKIPPED.
        assertThat(byEntity(rows, "BALANCE")).extracting(MigrationRow::getStatus)
                .containsExactly(MigrationRow.Status.CREATE, MigrationRow.Status.SKIPPED, MigrationRow.Status.CREATE);
        // Buổi còn: 8 và 12 → CREATE.
        assertThat(byEntity(rows, "CREDITS")).extracting(MigrationRow::getStatus)
                .containsExactly(MigrationRow.Status.CREATE, MigrationRow.Status.CREATE);
        assertThat(rows).noneMatch(r -> r.getStatus() == MigrationRow.Status.ERROR);
    }

    // ───────────────────────── (b) Jackrabbit-like ─────────────────────────

    @Test
    void jackrabbitLike_threeSheets_mapFirstLastAndFamilyIds() throws IOException {
        List<SheetProfile> profiles = profile(FakeSourceFiles.jackrabbitLike());
        assertThat(profiles).extracting(SheetProfile::name).containsExactly("Families", "Students", "Enrollments");
        Mapping m = MigrationHeaderMatcher.heuristic(profiles);

        Map<String, String> fam = m.sheets.get("Families").columns;
        assertThat(fam).containsEntry("0", "parent.externalId")
                .containsEntry("3", "parent.phone")
                .containsEntry("4", "parent.email")
                .containsEntry("7", "location")
                .containsEntry("8", "balance.due")
                .containsEntry("9", "parent.secondaryContact")
                .containsEntry("10", "parent.secondaryContact");

        Map<String, String> st = m.sheets.get("Students").columns;
        assertThat(st).containsEntry("0", "student.externalId")
                .containsEntry("1", "parent.externalId")
                .containsEntry("2", "student.firstName")
                .containsEntry("3", "student.lastName")
                .containsEntry("4", "student.dob")
                .containsEntry("5", "student.gender");
        assertThat(m.sheets.get("Students").entity).isEqualTo("STUDENT");

        Map<String, String> en = m.sheets.get("Enrollments").columns;
        assertThat(en).containsEntry("0", "student.externalId").containsEntry("1", "class.externalId")
                .containsEntry("2", "class.name").containsEntry("3", "enrollment.startDate");
    }

    @Test
    void jackrabbitLike_parse_joinsFirstLast_andDetectsMdyDates() throws IOException {
        byte[] file = FakeSourceFiles.jackrabbitLike();
        List<SheetProfile> profiles = profile(file);
        Mapping mapping = MigrationHeaderMatcher.heuristic(profiles);
        try (Workbook wb = MigrationWorkbook.open(file, "jr.xlsx")) {
            List<ParsedRow> rows = engine.parse(profiles, mapping, wb);
            ParsedRow lily = rows.stream().filter(r -> r.sheet().equals("Students") && r.rowNo() == 2).findFirst().orElseThrow();
            assertThat(lily.entity()).isEqualTo(MigrationEntity.STUDENT);
            assertThat(MigrationNormalizer.joinName(lily.values().get(MigrationField.STUDENT_FIRST_NAME),
                    lily.values().get(MigrationField.STUDENT_LAST_NAME), null)).isEqualTo("Smith Lily");
            // "11/30/2020" trong cột → MDY được dò.
            assertThat(lily.dateOrder()).isEqualTo(MigrationNormalizer.DateOrder.MDY);
            // Cột không map (City) không mất; "UDF Allergies" được heuristic nhận là student.note.
            ParsedRow family = rows.stream().filter(r -> r.sheet().equals("Families")).findFirst().orElseThrow();
            assertThat(family.extras()).containsKey("City");
            assertThat(family.values()).containsEntry(MigrationField.STUDENT_NOTE, "peanuts");
        }
    }

    // ───────────────────────── (c) POS-like ─────────────────────────

    @Test
    void posLike_customersBecomeLeads_andDuplicatePhoneIsFlagged() throws IOException {
        byte[] file = FakeSourceFiles.posLike();
        List<SheetProfile> profiles = profile(file);
        Mapping mapping = MigrationHeaderMatcher.heuristic(profiles);
        assertThat(mapping.sheets.get("KhachHang").columns)
                .containsEntry("0", "parent.externalId").containsEntry("1", "parent.fullName")
                .containsEntry("2", "parent.phone").containsEntry("4", "balance.due");
        assertThat(mapping.sheets.get("KhachHang").entity).isEqualTo("LEAD");

        List<MigrationRow> rows = preview(file, profiles, mapping);
        assertThat(byEntity(rows, "LEAD")).extracting(MigrationRow::getStatus)
                .containsExactly(MigrationRow.Status.CREATE, MigrationRow.Status.CREATE, MigrationRow.Status.DUPLICATE);
    }

    // ───────────────────────── (d) PSE One-like ─────────────────────────

    @Test
    void pseOneLike_mdyDatesAndNumericCodes_areRead() throws IOException {
        byte[] file = FakeSourceFiles.pseOneLike();
        List<SheetProfile> profiles = profile(file);
        Mapping mapping = MigrationHeaderMatcher.heuristic(profiles);
        Map<String, String> cols = mapping.sheets.get("Students").columns;
        assertThat(cols).containsEntry("0", "location").containsEntry("1", "student.externalId")
                .containsEntry("2", "student.fullName").containsEntry("3", "student.dob")
                .containsEntry("4", "student.gender").containsEntry("5", "student.status")
                .containsEntry("6", "parent.fullName").containsEntry("7", "parent.phone")
                .containsEntry("8", "class.name");

        List<MigrationRow> rows = preview(file, profiles, mapping);
        assertThat(rows).noneMatch(r -> r.getStatus() == MigrationRow.Status.ERROR);
        // 2 HS cùng PH (0905000001) → PARENT: CREATE, LINK; PH thứ 3 CREATE.
        assertThat(byEntity(rows, "PARENT")).extracting(MigrationRow::getStatus)
                .containsExactly(MigrationRow.Status.CREATE, MigrationRow.Status.LINK, MigrationRow.Status.CREATE);
        // Lớp chưa có → CREATE 2 lớp; HS 3 không có lớp → không có dòng CLASS.
        assertThat(byEntity(rows, "CLASS")).hasSize(2);
    }

    @Test
    void existingParentInTenant_isLinkedNotRecreated() throws IOException {
        Parent existing = Parent.builder().partnerId(ROOT).fullName("Vũ Văn Tài").phone("0905000001").build();
        existing.setId(42);
        when(parentRepository.findByPartnerId(ROOT)).thenReturn(List.of(existing));
        byte[] file = FakeSourceFiles.pseOneLike();
        List<SheetProfile> profiles = profile(file);
        List<MigrationRow> rows = preview(file, profiles, MigrationHeaderMatcher.heuristic(profiles));
        List<MigrationRow> parents = byEntity(rows, "PARENT");
        assertThat(parents.get(0).getStatus()).isEqualTo(MigrationRow.Status.LINK);
        assertThat(parents.get(0).getTargetId()).isEqualTo(42);
    }

    // ───────────────────────── mã lỗi ─────────────────────────

    @Test
    void errorRowsCarryCodeAndParams_notJustAnEnglishSentence() throws IOException {
        byte[] file = studentFile(
                new String[]{"Họ tên học viên", "Ngày sinh", "Tên phụ huynh", "SĐT phụ huynh"},
                new String[]{"Bé A", "15/03/2016", "Phụ huynh A", ""},              // thiếu SĐT/email PH
                new String[]{"Bé B", "không phải ngày", "Phụ huynh B", "0900000002"}, // ngày sinh không đọc được
                new String[]{"Bé C", "15/03/2016", "Phụ huynh C", "0900000003"});    // hợp lệ
        List<SheetProfile> profiles = profile(file);
        List<MigrationRow> rows = preview(file, profiles, MigrationHeaderMatcher.heuristic(profiles));

        MigrationRow noContact = rows.stream().filter(r -> "PARENT_CONTACT_REQUIRED".equals(r.getCode())).findFirst().orElseThrow();
        assertThat(noContact.getStatus()).isEqualTo(MigrationRow.Status.ERROR);
        assertThat(noContact.getMessage()).isEqualTo("Parent phone or email is required.");
        assertThat(noContact.getParamsJson()).isNull();

        MigrationRow badDob = rows.stream().filter(r -> "STUDENT_DOB_UNREADABLE".equals(r.getCode())).findFirst().orElseThrow();
        assertThat(badDob.getMessage()).isEqualTo("Unreadable date of birth: không phải ngày");
        assertThat(badDob.getParamsJson()).isEqualTo("{\"value\":\"không phải ngày\"}");

        // Dòng hợp lệ cũng có mã: FE không phải đoán từ câu chữ.
        assertThat(rows).allSatisfy(r -> assertThat(r.getCode()).isNotBlank());
        assertThat(rows).filteredOn(r -> r.getStatus() == MigrationRow.Status.ERROR).hasSize(2);
    }

    @Test
    void parentLinkedByPhone_namesTheMatchedParentAndWhyInParams() throws IOException {
        Parent existing = Parent.builder().partnerId(ROOT).fullName("Vũ Văn Tài").phone("0905000001").build();
        existing.setId(42);
        when(parentRepository.findByPartnerId(ROOT)).thenReturn(List.of(existing));
        byte[] file = studentFile(
                new String[]{"Họ tên học viên", "Tên phụ huynh", "SĐT phụ huynh"},
                new String[]{"Bé A", "Một Cái Tên Khác", "0905000001"});
        List<SheetProfile> profiles = profile(file);
        List<MigrationRow> rows = preview(file, profiles, MigrationHeaderMatcher.heuristic(profiles));

        MigrationRow linked = byEntity(rows, "PARENT").get(0);
        assertThat(linked.getCode()).isEqualTo("PARENT_LINKED_NAME_DIFFERS");
        assertThat(linked.getParamsJson()).contains("\"existing\":\"\\\"Vũ Văn Tài\\\"\"").contains("\"by\":\"phone\"")
                .contains("\"fileName\":\"Một Cái Tên Khác\"");
        assertThat(linked.getMessage()).isEqualTo(
                "Linked to existing parent \"Vũ Văn Tài\" (same phone) - name in file \"Một Cái Tên Khác\" was NOT applied.");
    }

    // ───────────────────────── helpers ─────────────────────────

    /** File 1 sheet: header + các dòng dữ liệu (chuỗi) — đủ để dựng tình huống lỗi từng dòng. */
    private static byte[] studentFile(String[] headers, String[]... rows) {
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
            org.apache.poi.ss.usermodel.Sheet sheet = wb.createSheet("HS");
            String[][] all = new String[rows.length + 1][];
            all[0] = headers;
            System.arraycopy(rows, 0, all, 1, rows.length);
            for (int i = 0; i < all.length; i++) {
                org.apache.poi.ss.usermodel.Row row = sheet.createRow(i);
                for (int c = 0; c < all[i].length; c++) row.createCell(c).setCellValue(all[i][c]);
            }
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) { throw new IllegalStateException(e); }
    }

    private static List<SheetProfile> profile(byte[] file) throws IOException {
        try (Workbook wb = MigrationWorkbook.open(file, "f.xlsx")) {
            return MigrationWorkbook.profile(wb);
        }
    }

    private List<MigrationRow> preview(byte[] file, List<SheetProfile> profiles, Mapping mapping) throws IOException {
        MigrationJob job = MigrationJob.builder().rootPartnerId(ROOT).status(MigrationJob.Status.MAPPED).sourceSystem("test").build();
        job.setId(1L);
        List<MigrationRow> out = new ArrayList<>();
        try (Workbook wb = MigrationWorkbook.open(file, "f.xlsx")) {
            List<ParsedRow> rows = engine.parse(profiles, mapping, wb);
            State state = engine.newState(job, false);
            engine.preloadUsernames(state, rows);
            Summary summary = new Summary();
            for (ParsedRow r : rows) out.addAll(engine.process(state, r, summary));
        }
        return out;
    }

    private static List<MigrationRow> byEntity(List<MigrationRow> rows, String entity) {
        return rows.stream().filter(r -> r.getEntityType().equals(entity)).toList();
    }
}
