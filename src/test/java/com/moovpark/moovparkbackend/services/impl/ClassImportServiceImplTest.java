package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.BulkImportResult;
import com.moovpark.moovparkbackend.dto.response.BulkImportResult.RowStatus;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.ResolvedQuota;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/**
 * Round-trip: sinh file mau lop hoc roi nap lai chinh no.
 *
 * <p>Ly do chon round-trip va ly do co ban tieng Thai: xem
 * {@link AcademicImportServiceImplTest} — cung mot lop rui ro (header sinh ra va header
 * doc lai deu tu 1 catalog dich, lech nhau la import ra 0 dong ma khong bao loi).</p>
 */
class ClassImportServiceImplTest {

    private static final int PARTNER_ID = 7;
    /** Email giao vien trong dong vi du cua template — nguon chan ly la chinh template. */
    // Email/ten KHAC vi du trong template — dot A chan dong vi du (teacher.example@email.com).
    private static final String TEMPLATE_TEACHER_EMAIL = "teacher.test@email.com";

    private ClassRepository classRepository;
    private TeacherRepository teacherRepository;
    private PartnerRepository partnerRepository;
    private PlanQuotaValidator quotaValidator;

    private ClassImportServiceImpl service;

    @BeforeEach
    void setUp() {
        classRepository = mock(ClassRepository.class);
        teacherRepository = mock(TeacherRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        quotaValidator = mock(PlanQuotaValidator.class);

        when(classRepository.findAllByPartnerId(PARTNER_ID)).thenReturn(List.of());

        // Partner root (khong co parent) -> rootTenantId = chinh no.
        Partner partner = new Partner();
        partner.setId(PARTNER_ID);
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(partner));

        when(teacherRepository.findByRootTenantId(PARTNER_ID)).thenReturn(List.of(teacher(55, TEMPLATE_TEACHER_EMAIL, true)));

        when(quotaValidator.resolve(eq(QuotaResource.CLASS), anyInt()))
                .thenReturn(new ResolvedQuota(QuotaResource.CLASS, "Professional", -1, 0));

        service = new ClassImportServiceImpl(classRepository, teacherRepository, partnerRepository, quotaValidator,
                mock(ImportJobRecorder.class));
    }

    @Test
    void previewOfOwnTemplate_createsOneClassAndResolvesTeacher() {
        BulkImportResult result = importTemplate("vi", false);

        assertThat(result.totalRows()).isEqualTo(1);
        assertThat(result.created()).isEqualTo(1);
        assertThat(result.errors()).isZero();
        assertThat(result.rows().get(0).status()).isEqualTo(RowStatus.CREATE);
        verify(classRepository, never()).save(any()); // dry-run khong duoc cham DB
    }

    @Test
    void previewOfThaiTemplate_stillRecognizesColumns() {
        BulkImportResult result = importTemplate("th", false);

        assertThat(result.errors()).isZero();
        assertThat(result.created()).isEqualTo(1);
    }

    @Test
    void commit_mapsTeacherByEmailAndPersists() {
        BulkImportResult result = importTemplate("vi", true);

        assertThat(result.committed()).isTrue();

        ArgumentCaptor<ClassEntity> captor = ArgumentCaptor.forClass(ClassEntity.class);
        verify(classRepository).save(captor.capture());
        ClassEntity saved = captor.getValue();

        assertThat(saved.getPartnerId()).isEqualTo(PARTNER_ID);
        // Email -> teacherId la ca de hong nhat (dedupe theo email, khong theo ten).
        assertThat(saved.getTeacherId()).isEqualTo(55);
        assertThat(saved.getCapacity()).isEqualTo(20);
        assertThat(saved.getNumberOfSessions()).isEqualTo(24);
    }

    @Test
    void unknownTeacherEmail_isRowErrorNotSilentNull() {
        // Giao vien khong ton tai trong trung tam -> phai bao loi DONG, tuyet doi khong
        // duoc am tham tao lop khong chu nhiem (user se khong bao gio biet minh go sai email).
        when(teacherRepository.findByRootTenantId(PARTNER_ID)).thenReturn(List.of());

        BulkImportResult result = importTemplate("vi", false);

        assertThat(result.errors()).isEqualTo(1);
        assertThat(result.created()).isZero();
        assertThat(result.rows().get(0).message()).contains(TEMPLATE_TEACHER_EMAIL);
    }

    @Test
    void inactiveTeacher_isNotMatched() {
        // Giao vien da tat hoat dong khong duoc phep nhan lop moi.
        when(teacherRepository.findByRootTenantId(PARTNER_ID))
                .thenReturn(List.of(teacher(55, TEMPLATE_TEACHER_EMAIL, false)));

        BulkImportResult result = importTemplate("vi", false);

        assertThat(result.errors()).isEqualTo(1);
    }

    @Test
    void existingClassName_isDuplicateNotOverwrite() {
        // Ten lop da co (khac hoa/thuong + thua khoang trang) -> DUPLICATE, khong ghi de lop dang chay.
        ClassEntity existing = ClassEntity.builder()
                .partnerId(PARTNER_ID)
                .className("  test lớp MẦM a1 ")
                .build();
        when(classRepository.findAllByPartnerId(PARTNER_ID)).thenReturn(List.of(existing));

        BulkImportResult result = importTemplate("vi", true);

        assertThat(result.duplicates()).isEqualTo(1);
        assertThat(result.created()).isZero();
        verify(classRepository, never()).save(any());
    }

    @Test
    void quotaExhausted_blocksRowWithPlanMessage() {
        when(quotaValidator.resolve(eq(QuotaResource.CLASS), anyInt()))
                .thenReturn(new ResolvedQuota(QuotaResource.CLASS, "Trial", 5, 5));

        BulkImportResult result = importTemplate("vi", false);

        assertThat(result.errors()).isEqualTo(1);
        assertThat(result.rows().get(0).message()).contains("Trial");
    }

    // ───────────────────────── helpers ─────────────────────────

    /** Template dot A chi co header → test ghi 1 dong du lieu (ten "Test ...", email test) vao sheet 0. */
    private BulkImportResult importTemplate(String lang, boolean commit) {
        byte[] template = service.buildTemplate(lang);
        String[] row = ClassImportServiceImpl.sampleRow(lang).clone();
        row[0] = "Test " + row[0];
        row[3] = TEMPLATE_TEACHER_EMAIL;
        byte[] bytes = ImportTestFiles.withRows(template, java.util.Map.of(0, java.util.List.<String[]>of(row)));
        return service.importClasses(ImportTestFiles.file(bytes), PARTNER_ID, commit, lang);
    }

    private Teacher teacher(int id, String email, boolean active) {
        Teacher t = new Teacher();
        t.setId(id);
        t.setEmail(email);
        t.setActive(active);
        t.setRootTenantId(PARTNER_ID);
        return t;
    }
}
