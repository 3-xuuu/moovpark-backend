package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.AiDraftRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.CreateReportRequest;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportDetail;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.models.enums.Gender;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.ReportService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Kiểm tra bằng DB THẬT (H2, MODE=PostgreSQL — Flyway tắt, schema sinh trực tiếp từ entity, xem
 * application-test.yml) 4 query JPQL mới + logic gom dữ liệu trong
 * {@code ReportServiceImpl.generateAiDraft} (review 2026-09-17 — làm giàu input AI, Mục 2):
 * <ul>
 *   <li>{@code AttendanceRepository.aggregateByStudentAndClassInRange} — điểm danh ĐÚNG lớp + kỳ,
 *       tách absent/excused.</li>
 *   <li>{@code AssignmentRepository.findByClassIdAndDateRange} — bài tập đúng lớp/kỳ.</li>
 *   <li>{@code ClassScheduleLessonRepository.findLessonTitlesByClassIdAndDateRange} — lesson đã dạy.</li>
 *   <li>{@code AttendanceRepository.findSessionNotesByStudentAndClassInRange} — micro-note GV.</li>
 * </ul>
 * WHY @SpringBootTest thay vì @DataJpaTest: cần {@code ReportServiceImpl} thật (không mock từng
 * repo) để test luôn cả logic tính {@code periodFrom} + ghép field vào `body` — chỉ mock
 * {@link AiServiceClient} (gọi HTTP ra ngoài, không phải thứ đang test). Test dùng JOIN theo ID
 * thô (`JOIN ClassSchedule cs ON cs.id = a.classScheduleId`) trong 2/4 query — cú pháp này KHÔNG
 * được javac kiểm tra (chỉ là chuỗi @Query), chỉ lộ lỗi khi Hibernate parse lúc chạy thật; test
 * này là nơi DUY NHẤT bắt được lỗi đó trước khi lên prod.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "app.ai.report-draft-enabled=true")
@Transactional // rollback sau mỗi test — không cần dọn tay
class ReportServiceImplAiDraftDataTest {

    @Autowired
    private ReportService reportService;
    @Autowired
    private PartnerRepository partnerRepository;
    @Autowired
    private StudentRepository studentRepository;
    @Autowired
    private ClassRepository classRepository;
    @Autowired
    private TeacherRepository teacherRepository;
    @Autowired
    private ClassScheduleRepository classScheduleRepository;
    @Autowired
    private ReportTemplateRepository reportTemplateRepository;
    @Autowired
    private ReportRepository reportRepository;
    @Autowired
    private StudentClassRepository studentClassRepository;
    @Autowired
    private AttendanceRepository attendanceRepository;
    @Autowired
    private AssignmentRepository assignmentRepository;
    @Autowired
    private AssignmentSubmissionRepository assignmentSubmissionRepository;
    @Autowired
    private AcademicProgramRepository academicProgramRepository;
    @Autowired
    private CourseRepository courseRepository;
    @Autowired
    private LessonRepository lessonRepository;
    @Autowired
    private ParentRepository parentRepository;
    @Autowired
    private com.moovpark.moovparkbackend.services.ParentConsentService parentConsentService;
    @Autowired
    private ClassScheduleLessonRepository classScheduleLessonRepository;

    @MockitoBean
    private AiServiceClient aiServiceClient;

    @Test
    void createReport_forcesPendingAndPersistsReviewedAiDraftPayload() {
        Partner partner = partnerRepository.saveAndFlush(Partner.builder()
                .name("Batch Report Center")
                .type(PartnerType.CENTER)
                .build());
        int rootId = partner.getId();
        Teacher teacher = teacherRepository.saveAndFlush(Teacher.builder().fullName("Teacher Batch").build());
        ClassEntity clazz = classRepository.saveAndFlush(ClassEntity.builder()
                .partnerId(rootId)
                .className("Batch Class")
                .teacherId(teacher.getId())
                .build());
        Student student = studentRepository.saveAndFlush(Student.builder()
                .rootTenantId(rootId)
                .fullName("Batch Student")
                .build());
        studentClassRepository.saveAndFlush(StudentClass.builder()
                .studentId(student.getId())
                .classId(clazz.getId())
                .registrationDate(LocalDateTime.now().minusDays(30))
                .build());
        ReportTemplate template = reportTemplateRepository.saveAndFlush(ReportTemplate.builder()
                .rootTenantId(rootId)
                .title("Batch Template")
                .status("PUBLISHED")
                .build());

        CreateReportRequest request = new CreateReportRequest(
                student.getId(), clazz.getId(), null, teacher.getId(), template.getId(),
                "K2", "SESSION", null, "Reviewed teacher comment", List.of(),
                LocalDate.of(2026, 10, 1), "Original AI comment",
                List.of("Clear speech"), List.of("Listen longer"), List.of("Practise weekly"));

        ReportDetail created = reportService.createReport(request, null, rootId, null);
        Report stored = reportRepository.findById(created.id()).orElseThrow();

        assertThat(created.status()).isEqualTo("PENDING");
        assertThat(created.aiDraftUsed()).isTrue();
        assertThat(created.aiDraftEditRatio()).isNotNull();
        assertThat(stored.getStatus()).isEqualTo("PENDING");
        assertThat(stored.getPeriodType()).isEqualTo("SESSION");
        assertThat(stored.getTerm()).isNull();
        assertThat(stored.getSessionDate()).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(stored.getComment()).isEqualTo("Reviewed teacher comment");
        assertThat(stored.getAiStrengths()).containsExactly("Clear speech");
        assertThat(stored.getAiImprovements()).containsExactly("Listen longer");
        assertThat(stored.getAiNextSteps()).containsExactly("Practise weekly");
    }

    @Test
    void generateAiDraft_refusesWhenParentHasNotConsentedToAi() {
        Partner partner = partnerRepository.saveAndFlush(Partner.builder().name("No consent center").build());
        int rootId = partner.getId();
        ClassEntity clazz = classRepository.saveAndFlush(
                ClassEntity.builder().partnerId(rootId).className("Class").build());
        Parent parent = parentRepository.saveAndFlush(Parent.builder().partnerId(rootId).fullName("PH").build());
        Student student = studentRepository.saveAndFlush(Student.builder()
                .rootTenantId(rootId).parentId(parent.getId()).fullName("Bé").build());
        var request = new AiDraftRequest(student.getId(), clazz.getId(), null, null, null, null, null, null,
                null, null, null);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> reportService.generateAiDraft(request, rootId, null))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.BusinessException.class)
                .hasMessageContaining("has not consented to AI");
    }

    @Test
    void generateAiDraft_refusesClassOfAnotherTenant() {
        Partner mine = partnerRepository.saveAndFlush(Partner.builder().name("Mine").type(PartnerType.CENTER).build());
        Partner other = partnerRepository.saveAndFlush(Partner.builder().name("Other").type(PartnerType.CENTER).build());
        ClassEntity foreign = classRepository.saveAndFlush(
                ClassEntity.builder().partnerId(other.getId()).className("Foreign Class").build());
        Parent parent = parentRepository.saveAndFlush(Parent.builder().partnerId(mine.getId()).fullName("PH").build());
        parentConsentService.record(parent.getId(), com.moovpark.moovparkbackend.models.enums.ConsentPurpose.AI_PROCESSING, true, "APP", null, null);
        Student student = studentRepository.saveAndFlush(Student.builder()
                .rootTenantId(mine.getId()).parentId(parent.getId()).fullName("Be").build());
        var request = new AiDraftRequest(student.getId(), foreign.getId(), null, null, null, null, null, null,
                null, null, null);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> reportService.generateAiDraft(request, mine.getId(), null))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ForbiddenException.class)
                .hasMessageContaining("outside your report scope");
        org.mockito.Mockito.verifyNoInteractions(aiServiceClient);
    }

    @Test
    @SuppressWarnings("unchecked")
    void generateAiDraft_scopesAttendanceHomeworkLessonsAndNotesToClassAndPeriod() throws Exception {
        // ── Tenant + lớp (2 lớp — để chứng minh scope ĐÚNG LỚP loại được lớp kia) ──
        Partner partner = partnerRepository.saveAndFlush(Partner.builder().name("Test Center").type(PartnerType.CENTER).build());
        int rootId = partner.getId();
        ClassEntity clazz = classRepository.saveAndFlush(
                ClassEntity.builder().partnerId(rootId).className("Coding Kids").build());
        ClassEntity otherClass = classRepository.saveAndFlush(
                ClassEntity.builder().partnerId(rootId).className("Other Class").build());
        Teacher teacher = teacherRepository.saveAndFlush(Teacher.builder().fullName("Cô Lan").build());

        // ── Học sinh + ghi danh (ngày ghi danh CỐ Ý xa để chứng minh periodFrom lấy từ report
        //    trước đó, không lấy ngày ghi danh, khi cả 2 đều tồn tại). ──
        Parent parent = parentRepository.saveAndFlush(Parent.builder().partnerId(rootId).fullName("PH A").build());
        parentConsentService.record(parent.getId(), com.moovpark.moovparkbackend.models.enums.ConsentPurpose.AI_PROCESSING, true, "APP", null, null);
        Student student = studentRepository.saveAndFlush(Student.builder()
                .rootTenantId(rootId)
                .parentId(parent.getId())
                .fullName("Nguyễn Văn A")
                .dateOfBirth(LocalDate.now().minusYears(7))
                .gender(Gender.MALE)
                .build());
        studentClassRepository.saveAndFlush(StudentClass.builder()
                .studentId(student.getId()).classId(clazz.getId())
                .registrationDate(LocalDateTime.now().minusDays(200))
                .build());

        // ── Template 1 section/1 tiêu chí — dùng cho cả report TRƯỚC lẫn criteria đang chấm. ──
        ReportTemplate template = reportTemplateRepository.saveAndFlush(ReportTemplate.builder()
                .rootTenantId(rootId)
                .title("Coding Kids Template")
                .sections(List.of(ReportTemplateSection.builder()
                        .heading("Kỹ năng viết code").sortOrder(0)
                        .criteria(List.of(ReportTemplateCriterion.builder()
                                .label("Tạo block lệnh").ratingType("STARS").sortOrder(0).build()))
                        .build()))
                .build());
        Integer criterionId = template.getSections().get(0).getCriteria().get(0).getId();
        Integer sectionId = template.getSections().get(0).getId();

        // ── Report TRƯỚC ĐÓ (10 ngày trước) — điểm 2/5 (0.4) để so sánh section_scores_previous. ──
        reportRepository.saveAndFlush(Report.builder()
                .rootTenantId(rootId).studentId(student.getId()).classId(clazz.getId())
                .reportTemplateId(template.getId())
                .comment("Con còn rụt rè khi viết code.")
                .sessionDate(LocalDate.now().minusDays(10))
                .results(List.of(new ReportDetailInfo(null, null, criterionId, sectionId, "Tạo block lệnh", "2")))
                .build());

        // ── 1 Lesson thật (cần Program+Course vì Lesson.courseId có FK not-null). ──
        AcademicProgram program = academicProgramRepository.saveAndFlush(
                AcademicProgram.builder().partnerId(rootId).name("STEM").build());
        Course course = courseRepository.saveAndFlush(
                Course.builder().partnerId(rootId).programId(program.getId()).title("Coding 101").build());
        Lesson lesson = lessonRepository.saveAndFlush(
                Lesson.builder().courseId(course.getId()).title("Vòng lặp cơ bản").build());

        // ── 4 buổi học: 1 TRƯỚC periodFrom (phải bị loại), 2 TRONG kỳ ở ĐÚNG lớp, 1 ở LỚP KHÁC. ──
        ClassSchedule scheduleBefore = classScheduleRepository.saveAndFlush(ClassSchedule.builder()
                .classId(clazz.getId()).partnerId(rootId).teacherId(teacher.getId()).date(LocalDate.now().minusDays(15)).build());
        ClassSchedule schedule1 = classScheduleRepository.saveAndFlush(ClassSchedule.builder()
                .classId(clazz.getId()).partnerId(rootId).teacherId(teacher.getId()).date(LocalDate.now().minusDays(8)).build());
        ClassSchedule schedule2 = classScheduleRepository.saveAndFlush(ClassSchedule.builder()
                .classId(clazz.getId()).partnerId(rootId).teacherId(teacher.getId()).date(LocalDate.now().minusDays(4)).build());
        ClassSchedule scheduleOtherClass = classScheduleRepository.saveAndFlush(ClassSchedule.builder()
                .classId(otherClass.getId()).partnerId(rootId).teacherId(teacher.getId()).date(LocalDate.now().minusDays(3)).build());

        // ── Điểm danh: present@schedule1 (kèm micro-note), absent KHÔNG PHÉP@schedule2,
        //    absent@scheduleBefore (NGOÀI kỳ — phải bị loại khỏi count), late@lớp khác (phải bị loại). ──
        attendanceRepository.saveAndFlush(Attendance.builder()
                .classScheduleId(schedule1.getId()).studentId(student.getId()).partnerId(rootId)
                .status(AttendanceStatus.PRESENT).sessionDate(schedule1.getDate())
                .note("giúp bạn dọn đồ chơi").build());
        attendanceRepository.saveAndFlush(Attendance.builder()
                .classScheduleId(schedule2.getId()).studentId(student.getId()).partnerId(rootId)
                .status(AttendanceStatus.ABSENT).sessionDate(schedule2.getDate()).build());
        attendanceRepository.saveAndFlush(Attendance.builder()
                .classScheduleId(scheduleBefore.getId()).studentId(student.getId()).partnerId(rootId)
                .status(AttendanceStatus.ABSENT).sessionDate(scheduleBefore.getDate())
                .note("KHÔNG được xuất hiện — ngoài kỳ").build());
        attendanceRepository.saveAndFlush(Attendance.builder()
                .classScheduleId(scheduleOtherClass.getId()).studentId(student.getId()).partnerId(rootId)
                .status(AttendanceStatus.LATE).sessionDate(scheduleOtherClass.getDate())
                .note("KHÔNG được xuất hiện — lớp khác").build());

        // ── Bài tập: 1 bài@schedule1 (đã nộp, đúng hạn), 1 bài@schedule2 (CHƯA nộp),
        //    1 bài@scheduleBefore (ngoài kỳ — phải bị loại khỏi count). ──
        Assignment a1 = assignmentRepository.saveAndFlush(Assignment.builder()
                .classScheduleId(schedule1.getId()).teacherId(teacher.getId()).title("Lắp robot đơn giản").build());
        assignmentRepository.saveAndFlush(Assignment.builder()
                .classScheduleId(schedule2.getId()).teacherId(teacher.getId()).title("Vẽ sơ đồ mạch").build());
        assignmentRepository.saveAndFlush(Assignment.builder()
                .classScheduleId(scheduleBefore.getId()).teacherId(teacher.getId()).title("Bài NGOÀI kỳ").build());
        assignmentSubmissionRepository.saveAndFlush(AssignmentSubmission.builder()
                .assignmentId(a1.getId()).studentId(student.getId()).isLate(false)
                .grade("Tốt").feedback("Làm cẩn thận.").build());

        // ── Lesson: dạy ở schedule2 (TRONG kỳ, đúng lớp) → phải xuất hiện; KHÔNG gắn ở
        //    scheduleBefore/scheduleOtherClass → không cần assert âm tính riêng (không gắn = không có).
        classScheduleLessonRepository.saveAndFlush(
                ClassScheduleLesson.builder().classScheduleId(schedule2.getId()).lessonId(lesson.getId()).build());

        // ── Mock ai-service: trả JSON tối thiểu hợp lệ, KHÔNG quan tâm nội dung — test này chỉ
        //    kiểm `body` BE gửi ĐI, không kiểm output AI. ──
        ObjectMapper mapper = new ObjectMapper();
        ObjectNode response = mapper.createObjectNode();
        response.put("comment", "{{child}} đã có một kỳ học tích cực.");
        response.putArray("strengths").add("Chăm chỉ");
        response.putArray("improvements").add("Cần cải thiện kỹ năng viết code");
        response.putArray("next_steps").add("Ôn lại vòng lặp cơ bản");
        when(aiServiceClient.reportDraft(any())).thenReturn(response);

        // ── Gọi thẳng generateAiDraft — HS đang chấm điểm 4/5 (0.8) ở đúng section cũ. ──
        AiDraftRequest request = new AiDraftRequest(
                student.getId(), clazz.getId(), template.getId(), null, "TERM", null, null, null,
                List.of(new ReportDetailInfo(null, null, criterionId, sectionId, "Tạo block lệnh", "4")),
                null, null);
        reportService.generateAiDraft(request, rootId, null);

        // ── Bắt lấy `body` THẬT đã gửi cho ai-service — đây là thứ cần kiểm. ──
        ArgumentCaptor<Map<String, Object>> bodyCaptor = ArgumentCaptor.forClass(Map.class);
        org.mockito.Mockito.verify(aiServiceClient).reportDraft(bodyCaptor.capture());
        Map<String, Object> body = bodyCaptor.getValue();

        // 1) Điểm danh ĐÚNG lớp + kỳ: present=1 (schedule1), absent KHÔNG PHÉP=1 (schedule2);
        //    scheduleBefore (ngoài kỳ) và scheduleOtherClass (lớp khác) PHẢI bị loại.
        var attendance = (Map<String, Object>) body.get("attendance");
        assertThat(attendance).containsEntry("present", 1L).containsEntry("absent", 1L)
                .containsEntry("late", 0L).containsEntry("excused", 0L).containsEntry("total", 2L);

        // 2) Bài tập ĐÚNG lớp + kỳ: assigned=2 (schedule1+schedule2, KHÔNG tính bài ở scheduleBefore),
        //    submitted=1 (chỉ a1 có submission).
        var homework = (Map<String, Object>) body.get("homework");
        assertThat(homework).isNotNull();
        assertThat(homework.get("assigned")).isEqualTo(2);
        assertThat(homework.get("submitted")).isEqualTo(1L);
        assertThat(homework.get("late")).isEqualTo(0L);

        // 3) Lesson đã dạy: đúng 1 lesson trong kỳ+lớp, không lẫn lesson ngoài kỳ/lớp khác
        //    (test không gắn lesson nào khác nên đủ để khẳng định không có N thừa).
        var lessons = (List<String>) body.get("lessons_covered");
        assertThat(lessons).containsExactly("Vòng lặp cơ bản");

        // 4) Micro-note: CHỈ note trong kỳ+lớp (schedule1) — 2 note "KHÔNG được xuất hiện" phải
        //    bị loại (1 do ngoài kỳ, 1 do khác lớp).
        var sessionNotes = (List<String>) body.get("session_notes");
        assertThat(sessionNotes).containsExactly("giúp bạn dọn đồ chơi");

        // 5) section_scores_previous: report trước có "Kỹ năng viết code" = 2/5 = 0.4.
        var prevScores = (List<Map<String, Object>>) body.get("section_scores_previous");
        assertThat(prevScores).hasSize(1);
        assertThat(prevScores.get(0)).containsEntry("section", "Kỹ năng viết code").containsEntry("score", 0.4);

        // 6) section_scores hiện tại (đang chấm 4/5 = 0.8) — sanity check không lẫn với previous.
        var curScores = (List<Map<String, Object>>) body.get("section_scores");
        assertThat(curScores.get(0)).containsEntry("score", 0.8);
    }
}
