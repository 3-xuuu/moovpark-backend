package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.response.StudentImportResult;
import com.moovpark.moovparkbackend.dto.response.StudentImportResult.RowStatus;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.ParentProvisioningService;
import com.moovpark.moovparkbackend.services.StudentAccessContext;
import com.moovpark.moovparkbackend.services.StudentImportService.Options;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.ResolvedQuota;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Import hoc vien — dot A (docs/MIGRATION_CENTER_PLAN.md §2 A7). Truoc dot A luong nay
 * KHONG co test nao du dang chay production.
 */
class StudentImportServiceImplTest {

    private static final int PARTNER_ID = 7;
    private static final StudentAccessContext CTX = new StudentAccessContext(PARTNER_ID, false);

    private StudentRepository studentRepository;
    private ParentRepository parentRepository;
    private UserRepository userRepository;
    private PartnerRepository partnerRepository;
    private ClassRepository classRepository;
    private StudentClassRepository studentClassRepository;
    private ImportJobRecorder importJobRecorder;
    private PlanQuotaValidator quotaValidator;
    private DelegationGuard delegationGuard;
    private ParentProvisioningService provisioning;

    private StudentImportServiceImpl service;

    @BeforeEach
    void setUp() {
        studentRepository = mock(StudentRepository.class);
        parentRepository = mock(ParentRepository.class);
        userRepository = mock(UserRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        classRepository = mock(ClassRepository.class);
        studentClassRepository = mock(StudentClassRepository.class);
        importJobRecorder = mock(ImportJobRecorder.class);
        quotaValidator = mock(PlanQuotaValidator.class);
        delegationGuard = mock(DelegationGuard.class);
        provisioning = mock(ParentProvisioningService.class);

        Partner partner = Partner.builder().country("VN").build();
        partner.setId(PARTNER_ID);
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(partner));

        // Trung tam trong: khong PH, khong HS, khong lop, khong username nao bi chiem.
        when(parentRepository.findByPartnerId(PARTNER_ID)).thenReturn(List.of());
        when(studentRepository.findDedupeTuplesByRootTenantId(PARTNER_ID)).thenReturn(List.of());
        when(classRepository.findByPartnerId(PARTNER_ID)).thenReturn(List.of());
        when(userRepository.findByUsernameInOrEmailIn(any(), any())).thenReturn(List.of());
        when(quotaValidator.resolve(eq(QuotaResource.STUDENT), anyInt()))
                .thenReturn(new ResolvedQuota(QuotaResource.STUDENT, "Professional", -1, 0));

        AtomicInteger parentSeq = new AtomicInteger(500);
        when(provisioning.provision(anyString(), any(), any(), any(), anyInt(), any(), any()))
                .thenAnswer(inv -> {
                    Parent p = Parent.builder().fullName(inv.getArgument(0)).phone(inv.getArgument(1))
                            .email(inv.getArgument(2)).partnerId(PARTNER_ID).build();
                    p.setId(parentSeq.getAndIncrement());
                    return p;
                });
        AtomicInteger studentSeq = new AtomicInteger(1000);
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> {
            Student s = inv.getArgument(0);
            s.setId(studentSeq.getAndIncrement());
            return s;
        });

        service = new StudentImportServiceImpl(studentRepository, parentRepository, userRepository,
                partnerRepository, classRepository, studentClassRepository, importJobRecorder,
                quotaValidator, delegationGuard, provisioning, new ObjectMapper());
    }

    // ───────────────────────── template / dong vi du ─────────────────────────

    @Test
    void downloadedTemplate_hasNoDataRows_andImportingItReportsNoData() {
        // Truoc dot A: template co dong vi du o sheet du lieu → user quen xoa = tao HS "Nguyen Van An" that.
        byte[] template = service.buildTemplate("vi");
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(template))) {
            Sheet data = wb.getSheetAt(0);
            assertThat(data.getLastRowNum()).isZero(); // chi header
            assertThat(wb.getNumberOfSheets()).isEqualTo(2);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        assertThatThrownBy(() -> preview(template)).isInstanceOf(BusinessException.class);
    }

    @Test
    void sampleRowCopiedFromGuide_isRejectedNeverWritten() {
        // Rao thu 2: user chep dong vi du tu sheet Huong dan sang sheet du lieu.
        byte[] file = withRows("vi", List.<String[]>of(StudentImportServiceImpl.sampleRow("vi")));

        StudentImportResult result = service.importStudents(ImportTestFiles.file(file), CTX,
                new Options(true, false, "vi", null, 1, true));

        assertThat(result.errors()).isEqualTo(1);
        assertThat(result.rows().get(0).status()).isEqualTo(RowStatus.ERROR);
        verify(studentRepository, never()).save(any());
        verify(provisioning, never()).provision(any(), any(), any(), any(), anyInt(), any(), any());
    }

    // ───────────────────────── SDT la khoa, email tuy chon ─────────────────────────

    @Test
    void rowsBeyondPlanQuota_areBlocked_andResultCarriesQuotaNotice() {
        // Gói Professional tối đa 4, đang có 3 → còn đúng 1 chỗ; file có 3 học viên mới.
        when(quotaValidator.resolve(eq(QuotaResource.STUDENT), anyInt()))
                .thenReturn(new ResolvedQuota(QuotaResource.STUDENT, "Professional", 4, 3));
        byte[] file = withRows("vi", List.<String[]>of(
                row("Bé An", "2018-03-04", "Nữ", "Chị Hoa", "0901 234 567", "", "", "", ""),
                row("Bé Bình", "2017-01-02", "Nam", "Chị Lan", "0902 345 678", "", "", "", ""),
                row("Bé Chi", "2016-05-06", "Nữ", "Chị Mai", "0903 456 789", "", "", "", "")));

        StudentImportResult result = preview(file);

        assertThat(result.toCreateParent()).isEqualTo(1);
        assertThat(result.errors()).isEqualTo(2);
        assertThat(result.quota()).isNotNull();
        assertThat(result.quota().planName()).isEqualTo("Professional");
        assertThat(result.quota().limit()).isEqualTo(4);
        assertThat(result.quota().slotsLeft()).isEqualTo(1);
        assertThat(result.quota().blockedRows()).isEqualTo(2);
    }

    @Test
    void withinQuota_hasNoQuotaNotice() {
        byte[] file = withRows("vi", List.<String[]>of(
                row("Bé An", "2018-03-04", "Nữ", "Chị Hoa", "0901 234 567", "", "", "", "")));

        assertThat(preview(file).quota()).isNull();
    }

    @Test
    void phoneOnlyParent_isCreatedWithoutEmail() {
        byte[] file = withRows("vi", List.<String[]>of(
                row("Bé An", "2018-03-04", "Nữ", "Chị Hoa", "0901 234 567", "", "", "", "")));

        StudentImportResult result = service.importStudents(ImportTestFiles.file(file), CTX,
                new Options(true, true, "vi", null, 1, true));

        assertThat(result.committed()).isTrue();
        assertThat(result.errors()).isZero();
        assertThat(result.toCreateParent()).isEqualTo(1);
        verify(provisioning).provision(eq("Chị Hoa"), eq("0901 234 567"), eq(""), any(), eq(PARTNER_ID), eq("VN"), eq(1));
    }

    @Test
    void samePhoneDifferentSpelling_linksToOneParent() {
        // "+84 901234567" va "0901234567" la CUNG mot phu huynh → dong 2 phai LINK, khong tao PH thu 2.
        byte[] file = withRows("vi", List.of(
                row("Bé An", "2018-03-04", "Nữ", "Chị Hoa", "0901234567", "", "", "", ""),
                row("Bé Bình", "2020-05-06", "Nam", "Chị Hoa", "+84 901234567", "", "", "", "")));

        StudentImportResult result = preview(file);

        assertThat(result.errors()).isZero();
        assertThat(result.toCreateParent()).isEqualTo(1);
        assertThat(result.toLinkParent()).isEqualTo(1);
    }

    @Test
    void existingParentMatchedByPhone_evenWhenStoredWithTrunkZero() {
        Parent existing = Parent.builder().partnerId(PARTNER_ID).fullName("Chị Hoa").phone("0901234567").build();
        existing.setId(42);
        when(parentRepository.findByPartnerId(PARTNER_ID)).thenReturn(List.of(existing));

        byte[] file = withRows("vi", List.<String[]>of(
                row("Bé An", "2018-03-04", "Nữ", "", "+84901234567", "", "", "", "")));

        StudentImportResult result = preview(file);

        assertThat(result.toLinkParent()).isEqualTo(1);
        assertThat(result.toCreateParent()).isZero();
    }

    @Test
    void noPhoneNoEmail_isRowError() {
        byte[] file = withRows("vi", List.<String[]>of(
                row("Bé An", "", "", "Chị Hoa", "", "", "", "", "")));

        StudentImportResult result = preview(file);

        assertThat(result.errors()).isEqualTo(1);
    }

    @Test
    void phoneAlreadyUsedByAnotherAccount_isRowError() {
        User taken = User.builder().username("84901234567").password("x").build();
        when(userRepository.findByUsernameInOrEmailIn(any(), any())).thenReturn(List.of(taken));

        byte[] file = withRows("vi", List.<String[]>of(
                row("Bé An", "", "", "Chị Hoa", "0901234567", "", "", "", "")));

        StudentImportResult result = preview(file);

        assertThat(result.errors()).isEqualTo(1);
        assertThat(result.rows().get(0).status()).isEqualTo(RowStatus.ERROR);
    }

    @Test
    void oldTemplateHeaderWithStarredEmail_isStillRecognized() {
        // File mau tai TRUOC dot A co header "Email phụ huynh *" → van phai doc duoc.
        byte[] file = customHeaders(
                new String[] {"Họ và tên học viên *", "Email phụ huynh *", "SĐT phụ huynh *", "Họ và tên phụ huynh *"},
                List.<String[]>of(new String[] {"Bé An", "hoa@example.com", "0901234567", "Chị Hoa"}));

        StudentImportResult result = preview(file);

        assertThat(result.errors()).isZero();
        assertThat(result.toCreateParent()).isEqualTo(1);
    }

    // ───────────────────────── strict mode ─────────────────────────

    @Test
    void strictCommitWithErrors_writesNothingAndReturnsRejected() {
        byte[] file = withRows("vi", List.of(
                row("Bé An", "2018-03-04", "Nữ", "Chị Hoa", "0901234567", "", "", "", ""),
                row("Bé Lỗi", "", "", "", "", "", "", "", ""))); // thieu lien he

        StudentImportResult result = service.importStudents(ImportTestFiles.file(file), CTX,
                new Options(true, true, "vi", null, 1, true));

        assertThat(result.rejected()).isTrue();
        assertThat(result.committed()).isFalse();
        assertThat(result.rejectedMessage()).isNotBlank();
        assertThat(result.errors()).isEqualTo(1);
        verify(studentRepository, never()).save(any());
        verify(provisioning, never()).provision(any(), any(), any(), any(), anyInt(), any(), any());
        // Van luu vet REJECTED de biet user da thu.
        verify(importJobRecorder).record(eq(PARTNER_ID), eq(1), any(), any(), eq(true),
                eq(com.moovpark.moovparkbackend.models.ImportJob.Status.REJECTED),
                anyInt(), anyInt(), anyInt(), anyInt(), eq(1));
    }

    @Test
    void lenientCommitWithErrors_writesValidRowsOnly() {
        byte[] file = withRows("vi", List.of(
                row("Bé An", "2018-03-04", "Nữ", "Chị Hoa", "0901234567", "", "", "", ""),
                row("Bé Lỗi", "", "", "", "", "", "", "", "")));

        StudentImportResult result = service.importStudents(ImportTestFiles.file(file), CTX,
                new Options(true, false, "vi", null, 1, true));

        assertThat(result.rejected()).isFalse();
        assertThat(result.committed()).isTrue();
        assertThat(result.imported()).isEqualTo(1);
        verify(studentRepository, times(1)).save(any());
    }

    // ───────────────────────── cot Lop ─────────────────────────

    @Test
    void classColumn_enrollsStudentImmediately() {
        ClassEntity ballet = ClassEntity.builder().partnerId(PARTNER_ID).className("Ballet A").build();
        ballet.setId(77);
        when(classRepository.findByPartnerId(PARTNER_ID)).thenReturn(List.of(ballet));

        byte[] file = withRows("vi", List.<String[]>of(
                row("Bé An", "2018-03-04", "Nữ", "Chị Hoa", "0901234567", "", "", "ballet a", "HS-01")));

        StudentImportResult result = service.importStudents(ImportTestFiles.file(file), CTX,
                new Options(true, true, "vi", null, 1, true));

        assertThat(result.errors()).isZero();
        assertThat(result.enrolled()).isEqualTo(1);
        ArgumentCaptor<StudentClass> sc = ArgumentCaptor.forClass(StudentClass.class);
        verify(studentClassRepository).save(sc.capture());
        assertThat(sc.getValue().getClassId()).isEqualTo(77);
        assertThat(sc.getValue().getStudentId()).isEqualTo(1000);
        // Ma HS cu duoc giu lai trong description_json.
        ArgumentCaptor<Student> st = ArgumentCaptor.forClass(Student.class);
        verify(studentRepository).save(st.capture());
        assertThat(st.getValue().getDescriptionJson()).contains("HS-01");
    }

    @Test
    void unknownClass_isRowError() {
        byte[] file = withRows("vi", List.<String[]>of(
                row("Bé An", "", "", "Chị Hoa", "0901234567", "", "", "Lớp không có", "")));

        StudentImportResult result = preview(file);

        assertThat(result.errors()).isEqualTo(1);
        assertThat(result.rows().get(0).message()).contains("Lớp không có");
    }

    // ───────────────────────── tran ─────────────────────────

    @Test
    void tooManyRows_isRejectedBeforeParsing() {
        List<String[]> rows = new ArrayList<>();
        for (int i = 0; i < StudentImportServiceImpl.MAX_ROWS + 1; i++) {
            rows.add(row("HS " + i, "", "", "PH " + i, "09" + String.format("%08d", i), "", "", "", ""));
        }
        byte[] file = withRows("vi", rows);

        assertThatThrownBy(() -> preview(file)).isInstanceOf(BusinessException.class)
                .hasMessageContaining(String.valueOf(StudentImportServiceImpl.MAX_ROWS));
    }

    // ───────────────────────── file loi danh dau ─────────────────────────

    @Test
    void annotatedFile_appendsResultAndReasonColumns() throws Exception {
        byte[] file = withRows("vi", List.of(
                row("Bé An", "", "", "Chị Hoa", "0901234567", "", "", "", ""),
                row("Bé Lỗi", "", "", "", "", "", "", "", "")));

        byte[] annotated = service.buildAnnotatedFile(ImportTestFiles.file(file), CTX, "vi", null);

        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(annotated))) {
            Sheet s = wb.getSheetAt(0);
            Row header = s.getRow(0);
            int last = header.getLastCellNum();
            assertThat(header.getCell(last - 2).getStringCellValue()).isEqualTo("Kết quả");
            assertThat(header.getCell(last - 1).getStringCellValue()).isEqualTo("Lý do");
            assertThat(s.getRow(1).getCell(last - 2).getStringCellValue()).isEqualTo("CREATE");
            assertThat(s.getRow(2).getCell(last - 2).getStringCellValue()).isEqualTo("ERROR");
            assertThat(s.getRow(2).getCell(last - 1).getStringCellValue()).isNotBlank();
        }
        verify(studentRepository, never()).save(any());
    }

    // ───────────────────────── helpers ─────────────────────────

    private StudentImportResult preview(byte[] bytes) {
        return service.importStudents(ImportTestFiles.file(bytes), CTX, new Options(false, true, "vi", null, 1, true));
    }

    /** Thu tu cot = TEMPLATE_COLS: ten HS, DOB, gioi tinh, ten PH, SDT, email, dia chi, lop, ma cu. */
    private static String[] row(String... cells) {
        return cells;
    }

    private byte[] withRows(String lang, List<String[]> rows) {
        return ImportTestFiles.withRows(service.buildTemplate(lang), Map.of(0, rows));
    }

    private static byte[] customHeaders(String[] headers, List<String[]> rows) {
        try (Workbook wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook();
             java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            Sheet s = wb.createSheet("Học viên");
            Row h = s.createRow(0);
            for (int i = 0; i < headers.length; i++) h.createCell(i).setCellValue(headers[i]);
            int r = 1;
            for (String[] values : rows) {
                Row row = s.createRow(r++);
                for (int c = 0; c < values.length; c++) row.createCell(c).setCellValue(values[c]);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
