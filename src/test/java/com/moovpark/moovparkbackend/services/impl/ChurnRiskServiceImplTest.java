package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.LeaveRequest;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.MoovPassScanLog;
import com.moovpark.moovparkbackend.models.Report;
import com.moovpark.moovparkbackend.models.Review;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.LeaveRequestRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassScanLogRepository;
import com.moovpark.moovparkbackend.repositories.ReportRepository;
import com.moovpark.moovparkbackend.repositories.ReviewRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChurnRiskServiceImplTest {

    private static final LocalDate AS_OF = LocalDate.of(2026, 10, 3);
    private static final List<Integer> PARTNERS = List.of(10, 11);

    @Mock StudentRepository studentRepository;
    @Mock AttendanceRepository attendanceRepository;
    @Mock TuitionChargeRepository tuitionChargeRepository;
    @Mock ReviewRepository reviewRepository;
    @Mock LeaveRequestRepository leaveRequestRepository;
    @Mock MoovPassScanLogRepository moovPassScanLogRepository;
    @Mock ClassScheduleRepository classScheduleRepository;
    @Mock ReportRepository reportRepository;

    @InjectMocks ChurnRiskServiceImpl service;

    private Student student;

    @BeforeEach
    void baseEvidence() {
        student = Student.builder().id(7).rootTenantId(10).fullName("Student A")
                .status(StudentStatus.CURRENTLY_STUDYING).build();
        when(studentRepository.findByRootTenantIdAndStatus(10, StudentStatus.CURRENTLY_STUDYING))
                .thenReturn(List.of(student));
    }

    @Test
    void attendanceDropAndThreeLatestUnexcusedAbsencesProduceHighRisk() {
        List<Attendance> rows = new ArrayList<>();
        for (int day : List.of(50, 43, 36, 29)) {
            rows.add(attendance(AS_OF.minusDays(day), AttendanceStatus.PRESENT));
        }
        rows.add(attendance(AS_OF.minusDays(14), AttendanceStatus.PRESENT));
        rows.add(attendance(AS_OF.minusDays(7), AttendanceStatus.ABSENT));
        rows.add(attendance(AS_OF.minusDays(3), AttendanceStatus.ABSENT));
        rows.add(attendance(AS_OF.minusDays(1), AttendanceStatus.ABSENT));
        when(attendanceRepository.findChurnRiskEvidence(anyList(), anyList(), any(), eq(AS_OF)))
                .thenReturn(rows);

        var dashboard = service.assess(10, null, PARTNERS, AS_OF);

        assertThat(dashboard.assessedStudents()).isEqualTo(1);
        assertThat(dashboard.students()).singleElement().satisfies(risk -> {
            assertThat(risk.score()).isEqualTo(65);
            assertThat(risk.level()).isEqualTo("HIGH");
            assertThat(risk.signals()).extracting(signal -> signal.code())
                    .containsExactly("ATTENDANCE_DROP", "CONSECUTIVE_UNEXCUSED_ABSENCE");
        });
    }

    @Test
    void operationalSignalsAreDeterministicAndScoreCapsAtOneHundred() {
        when(attendanceRepository.findChurnRiskEvidence(anyList(), anyList(), any(), any())).thenReturn(List.of());
        when(tuitionChargeRepository.findByStudentIdInAndPartnerIdInAndStatusAndDueDateBefore(
                anyList(), anyList(), any(), eq(AS_OF)))
                .thenReturn(List.of(TuitionCharge.builder().studentId(7).dueDate(AS_OF.minusDays(20)).build()));
        when(reviewRepository.findChurnRiskEvidenceInRoot(anyList(), eq(10), any()))
                .thenReturn(List.of(Review.builder().studentId(7).rating(1)
                        .createdAt(AS_OF.minusDays(2).atStartOfDay()).build()));
        when(leaveRequestRepository.findChurnRiskEvidence(anyList(), anyList(), any(), any()))
                .thenReturn(List.of(LeaveRequest.builder().studentId(7).build(),
                        LeaveRequest.builder().studentId(7).build()));
        when(moovPassScanLogRepository.findChurnRiskEvidence(anyList(), anyList(), any(), any()))
                .thenReturn(scans(7, AS_OF.minusDays(45), AS_OF.minusDays(35)));
        ClassScheduleRepository.StudentClassEnd ending = mock(ClassScheduleRepository.StudentClassEnd.class);
        when(ending.getStudentId()).thenReturn(7);
        when(ending.getEndDate()).thenReturn(AS_OF.plusDays(10));
        when(classScheduleRepository.findChurnRiskClassEnds(anyList(), anyList())).thenReturn(List.of(ending));
        when(reportRepository.findChurnRiskEvidence(anyList(), eq(10), anyList())).thenReturn(List.of(
                report(AS_OF.minusMonths(2), "5"), report(AS_OF.minusMonths(1), "3")));

        var dashboard = service.assess(10, null, PARTNERS, AS_OF);

        assertThat(dashboard.students()).singleElement().satisfies(risk -> {
            assertThat(risk.score()).isEqualTo(100);
            assertThat(risk.signals()).extracting(signal -> signal.code()).containsExactly(
                    "OVERDUE_TUITION", "LOW_REVIEW", "FREQUENT_LEAVE_REQUESTS",
                    "MOOVPASS_SCAN_DROP", "CLASS_ENDING_NO_NEXT_ENROLLMENT", "REPORT_SCORE_DECLINE");
        });
    }

    @Test
    void weakSingleSignalStaysBelowFlagThreshold() {
        when(attendanceRepository.findChurnRiskEvidence(anyList(), anyList(), any(), any())).thenReturn(List.of());
        when(reviewRepository.findChurnRiskEvidenceInRoot(anyList(), eq(10), any()))
                .thenReturn(List.of(Review.builder().studentId(7).rating(2)
                        .createdAt(LocalDateTime.now()).build()));

        var dashboard = service.assess(10, null, PARTNERS, AS_OF);

        assertThat(dashboard.assessedStudents()).isEqualTo(1);
        assertThat(dashboard.flaggedStudents()).isZero();
        assertThat(dashboard.students()).isEmpty();
    }

    private Attendance attendance(LocalDate date, AttendanceStatus status) {
        return Attendance.builder().id((int) date.toEpochDay()).studentId(7).partnerId(10)
                .classScheduleId(1).sessionDate(date).status(status).build();
    }

    private List<MoovPassScanLog> scans(int studentId, LocalDate... dates) {
        MoovPassKey key = MoovPassKey.builder().id(2).studentId(studentId).build();
        return java.util.Arrays.stream(dates)
                .map(date -> (MoovPassScanLog) MoovPassScanLog.builder().moovPassKey(key).moovPassKeyId(2)
                        .scannedDate(date).build())
                .toList();
    }

    private Report report(LocalDate date, String value) {
        return Report.builder().studentId(7).sessionDate(date).status("APPROVED")
                .results(List.of(new Report.ReportDetailInfo(null, null, 99, 3, "Focus", value)))
                .build();
    }
}
