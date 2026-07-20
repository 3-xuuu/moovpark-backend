package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.AcademicRequests.CloneCourseRequest;
import com.moovpark.moovparkbackend.dto.request.AcademicRequests.CloneProgramRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.CourseActivities;
import com.moovpark.moovparkbackend.models.Lesson;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.RevalidationService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/**
 * Nhan ban chuong trinh / khoa hoc — deep copy.
 *
 * <p>WHY test rieng cho clone: hai rui ro cua deep copy deu IM LANG neu chi nhin man hinh.
 * (1) Bo sot bai hoc — user thay chuong trinh moi hien ra, tuong da xong, mai sau moi phat
 * hien khoa rong. (2) Sao chep ca {@code fileUrl} — hai khoa tro chung 1 file tren dia, xoa
 * ban sao se lam hong giao trinh cua ban goc ({@code deleteCourse} co goi
 * {@code fileService.deleteFile}). Ca hai deu khong lam test compile do.</p>
 */
class AcademicServiceCloneTest {

    private static final int PARTNER_ID = 7;
    private static final int SOURCE_PROGRAM_ID = 10;
    private static final int SOURCE_COURSE_ID = 20;

    private AcademicProgramRepository programRepository;
    private CourseRepository courseRepository;
    private LessonRepository lessonRepository;
    private PlanQuotaValidator quotaValidator;
    private RevalidationService revalidationService;
    private FileService fileService;

    private AcademicServiceImpl service;

    @BeforeEach
    void setUp() {
        programRepository = mock(AcademicProgramRepository.class);
        courseRepository = mock(CourseRepository.class);
        lessonRepository = mock(LessonRepository.class);
        AttachmentRepository attachmentRepository = mock(AttachmentRepository.class);
        fileService = mock(FileService.class);
        PartnerRepository partnerRepository = mock(PartnerRepository.class);
        ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
        revalidationService = mock(RevalidationService.class);
        quotaValidator = mock(PlanQuotaValidator.class);

        Partner partner = new Partner();
        partner.setSourceLang("vi");
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(partner));

        // Chuong trinh nguon + khoa hoc nguon nam trong scope cua partner.
        when(programRepository.findByIdAndPartnerId(SOURCE_PROGRAM_ID, PARTNER_ID))
                .thenReturn(Optional.of(program(SOURCE_PROGRAM_ID, "Tiếng Anh Mầm non")));
        when(courseRepository.findByIdAndPartnerId(SOURCE_COURSE_ID, PARTNER_ID))
                .thenReturn(Optional.of(sourceCourse()));

        when(programRepository.findByPartnerId(PARTNER_ID)).thenReturn(List.of());
        when(courseRepository.findByProgramId(anyInt())).thenReturn(List.of());
        when(lessonRepository.findByCourseId(anyInt())).thenReturn(List.of());

        stubSavesWithGeneratedIds();

        service = new AcademicServiceImpl(
                programRepository, courseRepository, lessonRepository, attachmentRepository,
                fileService, partnerRepository, eventPublisher, revalidationService, quotaValidator);
    }

    @Test
    void cloneProgram_copiesEveryCourseAndLesson() {
        when(courseRepository.findByProgramId(SOURCE_PROGRAM_ID)).thenReturn(List.of(sourceCourse()));
        when(lessonRepository.findByCourseId(SOURCE_COURSE_ID))
                .thenReturn(List.of(lesson(1, "Bài 1"), lesson(2, "Bài 2")));

        service.cloneProgram(SOURCE_PROGRAM_ID, new CloneProgramRequest("Tiếng Anh Mầm non 2027"), PARTNER_ID);

        ArgumentCaptor<AcademicProgram> programCaptor = ArgumentCaptor.forClass(AcademicProgram.class);
        verify(programRepository).save(programCaptor.capture());
        assertThat(programCaptor.getValue().getName()).isEqualTo("Tiếng Anh Mầm non 2027");
        // Ban sao thuoc partner DANG THAO TAC, khong phai partner cua ban goc (root xem duoc
        // chuong trinh cua zone con nen day la duong de ghi lac cho).
        assertThat(programCaptor.getValue().getPartnerId()).isEqualTo(PARTNER_ID);

        ArgumentCaptor<Course> courseCaptor = ArgumentCaptor.forClass(Course.class);
        verify(courseRepository).save(courseCaptor.capture());
        Course clonedCourse = courseCaptor.getValue();
        assertThat(clonedCourse.getTitle()).isEqualTo("Starters 1");
        assertThat(clonedCourse.getProgramId()).isEqualTo(programCaptor.getValue().getId());

        // Bai hoc phai theo sang DU — bo sot la loi im lang nhat cua deep copy.
        ArgumentCaptor<Lesson> lessonCaptor = ArgumentCaptor.forClass(Lesson.class);
        verify(lessonRepository, times(2)).save(lessonCaptor.capture());
        assertThat(lessonCaptor.getAllValues()).extracting(Lesson::getTitle)
                .containsExactly("Bài 1", "Bài 2");
        assertThat(lessonCaptor.getAllValues()).allSatisfy(l ->
                assertThat(l.getCourseId()).isEqualTo(clonedCourse.getId()));
        // Nội dung giáo án phải giữ nguyên, không rỗng hoá.
        assertThat(lessonCaptor.getAllValues()).extracting(Lesson::getContent)
                .allMatch(c -> c != null && c.contains("Activities"));
    }

    @Test
    void cloneProgram_doesNotShareCourseFileUrl() {
        when(courseRepository.findByProgramId(SOURCE_PROGRAM_ID)).thenReturn(List.of(sourceCourse()));

        service.cloneProgram(SOURCE_PROGRAM_ID, new CloneProgramRequest("Bản 2027"), PARTNER_ID);

        ArgumentCaptor<Course> courseCaptor = ArgumentCaptor.forClass(Course.class);
        verify(courseRepository).save(courseCaptor.capture());
        // Dung chung fileUrl = xoa ban sao lam hong giao trinh ban goc.
        assertThat(courseCaptor.getValue().getFileUrl()).isNull();
        verifyNoInteractions(fileService);
    }

    @Test
    void cloneProgram_rejectsNameAlreadyUsed() {
        // Khac hoa/thuong + thua khoang trang van phai coi la trung: ten chuong trinh la
        // khoa noi sheet khi import Excel, trung ten lam file import khong xac dinh duoc cha.
        when(programRepository.findByPartnerId(PARTNER_ID))
                .thenReturn(List.of(program(55, "  bản 2027 ")));

        assertThatThrownBy(() ->
                service.cloneProgram(SOURCE_PROGRAM_ID, new CloneProgramRequest("Bản 2027"), PARTNER_ID))
                .isInstanceOf(BusinessException.class);

        verify(programRepository, never()).save(any());
    }

    @Test
    void cloneProgram_enforcesProgramQuota() {
        doThrow(new BusinessException("quota"))
                .when(quotaValidator).assertCanAdd(eq(QuotaResource.PROGRAM), eq(PARTNER_ID));

        assertThatThrownBy(() ->
                service.cloneProgram(SOURCE_PROGRAM_ID, new CloneProgramRequest("Bản 2027"), PARTNER_ID))
                .isInstanceOf(BusinessException.class);

        // Quota phải chặn TRƯỚC khi ghi bất cứ thứ gì.
        verify(programRepository, never()).save(any());
    }

    @Test
    void cloneCourse_intoAnotherProgram_reparentsCopy() {
        int targetProgramId = 77;
        when(programRepository.findByIdAndPartnerId(targetProgramId, PARTNER_ID))
                .thenReturn(Optional.of(program(targetProgramId, "Chương trình khác")));
        when(lessonRepository.findByCourseId(SOURCE_COURSE_ID)).thenReturn(List.of(lesson(1, "Bài 1")));

        service.cloneCourse(SOURCE_COURSE_ID, new CloneCourseRequest("Starters 1 (bản sao)", targetProgramId), PARTNER_ID);

        ArgumentCaptor<Course> captor = ArgumentCaptor.forClass(Course.class);
        verify(courseRepository).save(captor.capture());
        assertThat(captor.getValue().getProgramId()).isEqualTo(targetProgramId);
        assertThat(captor.getValue().getTitle()).isEqualTo("Starters 1 (bản sao)");
        verify(lessonRepository, times(1)).save(any());
        // Khoa hoc khong bi gioi han theo goi (quota o cap PROGRAM) -> khong duoc chan oan.
        verify(quotaValidator, never()).assertCanAdd(any(), anyInt());
    }

    @Test
    void cloneCourse_withoutTarget_staysInSourceProgram() {
        service.cloneCourse(SOURCE_COURSE_ID, new CloneCourseRequest("Starters 1 (bản sao)", null), PARTNER_ID);

        ArgumentCaptor<Course> captor = ArgumentCaptor.forClass(Course.class);
        verify(courseRepository).save(captor.capture());
        assertThat(captor.getValue().getProgramId()).isEqualTo(SOURCE_PROGRAM_ID);
        verify(revalidationService).invalidateByPartnerId(PARTNER_ID);
    }

    @Test
    void cloneCourse_rejectsTitleAlreadyUsedInTargetProgram() {
        Course existing = sourceCourse();
        existing.setTitle("Starters 1 (bản sao)");
        when(courseRepository.findByProgramId(SOURCE_PROGRAM_ID)).thenReturn(List.of(existing));

        assertThatThrownBy(() ->
                service.cloneCourse(SOURCE_COURSE_ID, new CloneCourseRequest("starters 1 (BẢN SAO)", null), PARTNER_ID))
                .isInstanceOf(BusinessException.class);

        verify(courseRepository, never()).save(any());
    }

    // ───────────────────────── fixtures ─────────────────────────

    private AcademicProgram program(int id, String name) {
        AcademicProgram p = AcademicProgram.builder()
                .partnerId(PARTNER_ID).name(name).description("mô tả").imageUrl("/img/a.png").build();
        p.setId(id);
        return p;
    }

    private Course sourceCourse() {
        Course c = Course.builder()
                .partnerId(PARTNER_ID)
                .programId(SOURCE_PROGRAM_ID)
                .title("Starters 1")
                .level("Cơ bản")
                .totalLessons(12)
                .fileUrl("course/documents/original.pdf")
                .activities(new CourseActivities("Starters 1", List.of("Time"), List.of(Map.of("Time", "10p"))))
                .build();
        c.setId(SOURCE_COURSE_ID);
        return c;
    }

    private Lesson lesson(int id, String title) {
        Lesson l = Lesson.builder()
                .courseId(SOURCE_COURSE_ID)
                .title(title)
                .content("{\"Activities\":{\"Columns\":[\"Time\"],\"Rows\":[]}}")
                .description("mô tả bài")
                .build();
        l.setId(id);
        return l;
    }

    /** save() cua JPA tra ve entity DA co id — mock phai bat chuoc, khong thi cay mat lien ket. */
    private void stubSavesWithGeneratedIds() {
        AtomicInteger programSeq = new AtomicInteger(500);
        when(programRepository.save(any(AcademicProgram.class))).thenAnswer(inv -> {
            AcademicProgram p = inv.getArgument(0);
            p.setId(programSeq.getAndIncrement());
            return p;
        });
        AtomicInteger courseSeq = new AtomicInteger(600);
        when(courseRepository.save(any(Course.class))).thenAnswer(inv -> {
            Course c = inv.getArgument(0);
            c.setId(courseSeq.getAndIncrement());
            return c;
        });
        AtomicInteger lessonSeq = new AtomicInteger(700);
        when(lessonRepository.save(any(Lesson.class))).thenAnswer(inv -> {
            Lesson l = inv.getArgument(0);
            l.setId(lessonSeq.getAndIncrement());
            return l;
        });
    }
}
