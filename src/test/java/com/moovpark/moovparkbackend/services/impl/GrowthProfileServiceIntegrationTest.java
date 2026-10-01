package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Report;
import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;
import com.moovpark.moovparkbackend.models.ReportTemplate;
import com.moovpark.moovparkbackend.models.ReportTemplateCriterion;
import com.moovpark.moovparkbackend.models.ReportTemplateSection;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.ReportRepository;
import com.moovpark.moovparkbackend.repositories.ReportTemplateRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.services.GrowthProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class GrowthProfileServiceIntegrationTest {

    @Autowired GrowthProfileService growthProfileService;
    @Autowired PartnerRepository partnerRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired ClassRepository classRepository;
    @Autowired ClassScheduleRepository classScheduleRepository;
    @Autowired AttendanceRepository attendanceRepository;
    @Autowired ReportTemplateRepository reportTemplateRepository;
    @Autowired ReportRepository reportRepository;

    @Test
    void context_usesApprovedReportsAcrossDatesAndComputesSkillTrend() {
        Fixture fixture = fixture("Growth Root A");
        addReport(fixture, LocalDate.of(2026, 1, 10), "2", "APPROVED");
        addReport(fixture, LocalDate.of(2026, 5, 10), "4", "APPROVED");
        addReport(fixture, LocalDate.of(2026, 6, 10), "5", "PENDING");
        addNotes(fixture.student().getId(), fixture.classEntity(), fixture.root().getId(), 7);

        var context = growthProfileService.getContext(
                fixture.student().getId(), fixture.root().getId(), null);

        assertThat(context.readiness().ready()).isTrue();
        assertThat(context.readiness().reportPathReady()).isTrue();
        assertThat(context.readiness().sessionNotePathReady()).isFalse();
        assertThat(context.readiness().approvedReportCount()).isEqualTo(2);
        assertThat(context.readiness().distinctReportDates()).isEqualTo(2);
        assertThat(context.readiness().sessionNoteCount()).isEqualTo(7);
        assertThat(context.readiness().missingEvidence()).isEmpty();
        assertThat(context.skillSeries()).singleElement().satisfies(series -> {
            assertThat(series.skillKey()).isEqualTo("logic");
            assertThat(series.trend()).isEqualTo("UP");
            assertThat(series.points()).extracting(point -> point.score()).containsExactly(0.4, 0.8);
        });
    }

    @Test
    void context_allowsEightSessionNotesWithoutReports() {
        Fixture fixture = fixture("Growth Root B");
        addNotes(fixture.student().getId(), fixture.classEntity(), fixture.root().getId(), 8);

        var context = growthProfileService.getContext(
                fixture.student().getId(), fixture.root().getId(), null);

        assertThat(context.readiness().ready()).isTrue();
        assertThat(context.readiness().reportPathReady()).isFalse();
        assertThat(context.readiness().sessionNotePathReady()).isTrue();
        assertThat(context.readiness().missingEvidence()).isEmpty();
        assertThat(context.skillSeries()).isEmpty();
    }

    @Test
    void twoApprovedReportsOnSameDateRemainNotReadyAndMergeIntoOnePoint() {
        Fixture fixture = fixture("Growth Root Same Date");
        LocalDate date = LocalDate.of(2026, 4, 10);
        addReport(fixture, date, "2", "APPROVED");
        addReport(fixture, date, "4", "APPROVED");

        var context = growthProfileService.getContext(
                fixture.student().getId(), fixture.root().getId(), null);

        assertThat(context.readiness().approvedReportCount()).isEqualTo(2);
        assertThat(context.readiness().distinctReportDates()).isEqualTo(1);
        assertThat(context.readiness().ready()).isFalse();
        assertThat(context.readiness().missingEvidence())
                .extracting(missing -> missing.code())
                .containsExactly("REPORT_DATES", "SESSION_NOTES");
        assertThat(context.skillSeries()).singleElement().satisfies(series ->
                assertThat(series.points()).singleElement().satisfies(point -> {
                    assertThat(point.date()).isEqualTo(date);
                    assertThat(point.score()).isEqualTo(0.6);
                    assertThat(point.reportCount()).isEqualTo(2);
                }));
    }

    @Test
    void branchContext_neverIncludesSiblingReportsOrNotes() {
        Partner root = saveRoot("Growth Root C");
        Partner branchA = saveBranch(root, "Growth Branch A");
        Partner branchB = saveBranch(root, "Growth Branch B");
        Student student = studentRepository.saveAndFlush(Student.builder()
                .rootTenantId(root.getId())
                .fullName("Scoped Student")
                .build());
        ClassEntity classA = saveClass(branchA, "Class A");
        ClassEntity classB = saveClass(branchB, "Class B");
        ReportTemplate template = saveTemplate(root);
        Fixture fixtureA = new Fixture(root, student, classA, template);
        Fixture fixtureB = new Fixture(root, student, classB, template);
        addReport(fixtureA, LocalDate.of(2026, 1, 1), "3", "APPROVED");
        addReport(fixtureB, LocalDate.of(2026, 2, 1), "5", "APPROVED");
        addNotes(student.getId(), classA, branchA.getId(), 3);
        addNotes(student.getId(), classB, branchB.getId(), 6);

        var context = growthProfileService.getContext(student.getId(), root.getId(), branchA.getId());

        assertThat(context.readiness().approvedReportCount()).isEqualTo(1);
        assertThat(context.readiness().sessionNoteCount()).isEqualTo(3);
        assertThat(context.readiness().ready()).isFalse();
        assertThat(context.skillSeries()).singleElement().satisfies(series ->
                assertThat(series.points()).singleElement().satisfies(point ->
                        assertThat(point.score()).isEqualTo(0.6)));
    }

    private Fixture fixture(String rootName) {
        Partner root = saveRoot(rootName);
        Student student = studentRepository.saveAndFlush(Student.builder()
                .rootTenantId(root.getId())
                .fullName("Growth Student")
                .build());
        return new Fixture(root, student, saveClass(root, "Growth Class"), saveTemplate(root));
    }

    private Partner saveRoot(String name) {
        return partnerRepository.saveAndFlush(Partner.builder()
                .name(name)
                .type(PartnerType.CENTER)
                .build());
    }

    private Partner saveBranch(Partner root, String name) {
        return partnerRepository.saveAndFlush(Partner.builder()
                .name(name)
                .type(PartnerType.PARTNER)
                .parentId(root.getId())
                .build());
    }

    private ClassEntity saveClass(Partner partner, String name) {
        return classRepository.saveAndFlush(ClassEntity.builder()
                .partnerId(partner.getId())
                .className(name)
                .build());
    }

    private ReportTemplate saveTemplate(Partner root) {
        return reportTemplateRepository.saveAndFlush(ReportTemplate.builder()
                .rootTenantId(root.getId())
                .title("Growth Template")
                .status("PUBLISHED")
                .sections(List.of(ReportTemplateSection.builder()
                        .heading("Logical thinking")
                        .skillKey("logic")
                        .criteria(List.of(ReportTemplateCriterion.builder()
                                .label("Solves problems")
                                .ratingType("STARS")
                                .build()))
                        .build()))
                .build());
    }

    private void addReport(Fixture fixture, LocalDate date, String value, String status) {
        var section = fixture.template().getSections().get(0);
        var criterion = section.getCriteria().get(0);
        reportRepository.saveAndFlush(Report.builder()
                .rootTenantId(fixture.root().getId())
                .studentId(fixture.student().getId())
                .classId(fixture.classEntity().getId())
                .reportTemplateId(fixture.template().getId())
                .sessionDate(date)
                .status(status)
                .results(List.of(new ReportDetailInfo(
                        null, null, criterion.getId(), section.getId(), criterion.getLabel(), value)))
                .build());
    }

    private void addNotes(Integer studentId, ClassEntity clazz, Integer partnerId, int count) {
        for (int i = 0; i < count; i++) {
            LocalDate date = LocalDate.of(2026, 3, 1).plusDays(i);
            ClassSchedule schedule = classScheduleRepository.saveAndFlush(ClassSchedule.builder()
                    .classId(clazz.getId())
                    .partnerId(partnerId)
                    .date(date)
                    .build());
            attendanceRepository.saveAndFlush(Attendance.builder()
                    .studentId(studentId)
                    .classScheduleId(schedule.getId())
                    .partnerId(partnerId)
                    .sessionDate(date)
                    .status(AttendanceStatus.PRESENT)
                    .note("Observed note " + i)
                    .build());
        }
    }

    private record Fixture(
            Partner root,
            Student student,
            ClassEntity classEntity,
            ReportTemplate template
    ) {}
}
