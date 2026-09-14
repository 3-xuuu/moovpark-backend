package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.response.BulkImportResult;
import com.moovpark.moovparkbackend.dto.response.BulkImportResult.RowStatus;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Lesson;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.LessonRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.RevalidationService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.ResolvedQuota;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import com.moovpark.moovparkbackend.utils.AcademicImportI18n;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/**
 * Round-trip that: sinh file mau roi NAP LAI chinh no qua importer.
 *
 * <p>WHY round-trip chu khong phai assert tren file dung san: hai nua cua tinh nang
 * (sinh header / nhan dien header) deu doc cung mot catalog dich. Neu chi test 1 nua,
 * doi ten cot o catalog van xanh trong khi thuc te user tai template ve roi upload lai
 * se import ra 0 dong. Round-trip la kiem tra DUY NHAT bat duoc lech giua 2 nua do.</p>
 *
 * <p>WHY co ban tieng Thai: bug that cua luong import hoc vien truoc day la doc lai file
 * tai ve bang ngon ngu khong phai vi/en thi KHONG nhan ra cot — file "import thanh cong"
 * voi 0 dong, khong bao loi. Ban vi mot minh se khong bao gio bat duoc ca do.</p>
 *
 * <p>Khong nap Spring context: service chi phu thuoc repository + validator, mock het.</p>
 */
class AcademicImportServiceImplTest {

    private static final int PARTNER_ID = 7;

    private AcademicProgramRepository programRepository;
    private CourseRepository courseRepository;
    private LessonRepository lessonRepository;
    private PartnerRepository partnerRepository;
    private PlanQuotaValidator quotaValidator;
    private RevalidationService revalidationService;
    private ApplicationEventPublisher eventPublisher;

    private AcademicImportServiceImpl service;

    @BeforeEach
    void setUp() {
        programRepository = mock(AcademicProgramRepository.class);
        courseRepository = mock(CourseRepository.class);
        lessonRepository = mock(LessonRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        quotaValidator = mock(PlanQuotaValidator.class);
        revalidationService = mock(RevalidationService.class);
        eventPublisher = mock(ApplicationEventPublisher.class);

        // Trung tam trong tron: moi dong trong file deu phai la CREATE.
        when(programRepository.findByPartnerId(PARTNER_ID)).thenReturn(List.of());
        when(courseRepository.findByPartnerId(PARTNER_ID)).thenReturn(List.of());
        when(lessonRepository.findByCourseIdIn(any())).thenReturn(List.of());

        Partner partner = new Partner();
        partner.setSourceLang("vi");
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(partner));

        // Goi khong gioi han -> quota khong phai bien gay nhieu trong cac assert duoi.
        when(quotaValidator.resolve(eq(QuotaResource.PROGRAM), anyInt()))
                .thenReturn(new ResolvedQuota(QuotaResource.PROGRAM, "Professional", -1, 0));

        service = new AcademicImportServiceImpl(
                programRepository, courseRepository, lessonRepository, partnerRepository,
                quotaValidator, revalidationService, eventPublisher, new ObjectMapper(),
                mock(ImportJobRecorder.class));
    }

    @Test
    void previewOfOwnTemplate_classifiesEveryRowAsCreate() {
        BulkImportResult result = importTemplate("vi", false);

        assertThat(result.committed()).isFalse();
        // Template co 1 chuong trinh + 1 khoa + 1 bai (bai trai 2 dong Excel -> gop lam 1).
        assertThat(result.totalRows()).isEqualTo(3);
        assertThat(result.created()).isEqualTo(3);
        assertThat(result.errors()).isZero();
        assertThat(result.duplicates()).isZero();
        assertThat(result.rows()).extracting(BulkImportResult.RowResult::status)
                .containsOnly(RowStatus.CREATE);
        assertThat(result.breakdown())
                .extracting(BulkImportResult.KindCount::kind, BulkImportResult.KindCount::count)
                .containsExactly(
                        org.assertj.core.api.Assertions.tuple("PROGRAM", 1),
                        org.assertj.core.api.Assertions.tuple("COURSE", 1),
                        org.assertj.core.api.Assertions.tuple("LESSON", 1));

        // PREVIEW la dry-run: khong duoc cham vao DB.
        verify(programRepository, never()).save(any());
        verify(courseRepository, never()).save(any());
        verify(lessonRepository, never()).save(any());
    }

    @Test
    void previewOfThaiTemplate_stillRecognizesColumns() {
        // Neu reverse-lookup header da ngon ngu hong, ban nay ra 0 dong hoac toan ERROR
        // trong khi ban tieng Viet van xanh.
        BulkImportResult result = importTemplate("th", false);

        assertThat(result.errors()).isZero();
        assertThat(result.created()).isEqualTo(3);
    }

    @Test
    void commit_writesTreeInOrderAndSerializesActivities() throws Exception {
        stubSavesWithGeneratedIds();

        BulkImportResult result = importTemplate("vi", true);

        assertThat(result.committed()).isTrue();
        assertThat(result.created()).isEqualTo(3);

        ArgumentCaptor<Course> courseCaptor = ArgumentCaptor.forClass(Course.class);
        verify(courseRepository).save(courseCaptor.capture());
        ArgumentCaptor<Lesson> lessonCaptor = ArgumentCaptor.forClass(Lesson.class);
        verify(lessonRepository).save(lessonCaptor.capture());

        // Khoa hoc phai tro dung id cua chuong trinh vua tao trong CUNG file — day la
        // ca de vo nhat neu thu tu xu ly sheet bi doi.
        assertThat(courseCaptor.getValue().getProgramId()).isEqualTo(1);
        assertThat(lessonCaptor.getValue().getCourseId()).isEqualTo(courseCaptor.getValue().getId());

        // Noi dung bai hoc phai dung shape app giao vien doc: {"Activities":{"Columns","Rows"}}.
        // Sai shape se lam mobile nem "Invalid lesson content data" — loi im lang o phia web.
        JsonNode content = new ObjectMapper().readTree(lessonCaptor.getValue().getContent());
        JsonNode activities = content.get("Activities");
        assertThat(activities).isNotNull();
        assertThat(activities.get("Columns")).hasSize(3);
        // 2 dong vi du cua template la CUNG mot bai hoc -> phai gop thanh 2 hoat dong, khong phai 2 bai.
        assertThat(activities.get("Rows")).hasSize(2);
        assertThat(activities.get("Rows").get(0).properties())
                .allSatisfy(e -> assertThat(e.getValue().isTextual()).isTrue());

        // Cache trang public chi duoc xoa 1 lan sau khi ghi xong ca cay.
        verify(revalidationService, times(1)).invalidateByPartnerId(PARTNER_ID);
    }

    @Test
    void existingProgram_isReusedNotDuplicated() {
        // Chuong trinh cung ten da co san (khac hoa/thuong + thua khoang trang) -> phai LINK.
        AcademicProgram existing = AcademicProgram.builder()
                .partnerId(PARTNER_ID)
                .name("  test tiếng anh MẦM NON ")
                .build();
        existing.setId(99);
        when(programRepository.findByPartnerId(PARTNER_ID)).thenReturn(List.of(existing));

        BulkImportResult result = importTemplate("vi", false);

        assertThat(result.linked()).isEqualTo(1);
        assertThat(result.errors()).isZero();
        // Chuong trinh dung lai, nhung khoa + bai ben duoi van phai tao va van tro dung cha.
        assertThat(result.created()).isEqualTo(2);
    }

    // ───────────────────────── helpers ─────────────────────────

    /**
     * Sinh template rồi nạp lại — header đúng như user tải về. Dot A: sheet dữ liệu không còn
     * dòng ví dụ (nằm ở sheet Hướng dẫn) → test tự ghi dòng ví dụ vào, với tên đổi "Test ..."
     * để không dính rào chặn dòng ví dụ của service.
     */
    private BulkImportResult importTemplate(String lang, boolean commit) {
        byte[] template = service.buildTemplate(lang);
        var samples = ImportTestFiles.deSample(AcademicImportServiceImpl.sampleRows(lang), java.util.Set.of(
                AcademicImportI18n.t(lang, AcademicImportI18n.Key.EX_PROG_NAME),
                AcademicImportI18n.t(lang, AcademicImportI18n.Key.EX_COURSE_TITLE),
                AcademicImportI18n.t(lang, AcademicImportI18n.Key.EX_LESSON_TITLE)));
        return service.importAcademic(ImportTestFiles.file(ImportTestFiles.withRows(template, samples)),
                PARTNER_ID, commit, lang);
    }

    /** save() cua JPA tra ve entity DA co id — mock phai bat chuoc, khong thi cay mat lien ket. */
    private void stubSavesWithGeneratedIds() {
        AtomicInteger programSeq = new AtomicInteger(1);
        when(programRepository.save(any(AcademicProgram.class))).thenAnswer(inv -> {
            AcademicProgram p = inv.getArgument(0);
            p.setId(programSeq.getAndIncrement());
            return p;
        });
        AtomicInteger courseSeq = new AtomicInteger(101);
        when(courseRepository.save(any(Course.class))).thenAnswer(inv -> {
            Course c = inv.getArgument(0);
            c.setId(courseSeq.getAndIncrement());
            return c;
        });
        AtomicInteger lessonSeq = new AtomicInteger(1001);
        when(lessonRepository.save(any(Lesson.class))).thenAnswer(inv -> {
            Lesson l = inv.getArgument(0);
            l.setId(lessonSeq.getAndIncrement());
            return l;
        });
    }
}
