package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.ChurnRiskResponses.Dashboard;
import com.moovpark.moovparkbackend.dto.response.ChurnRiskResponses.RiskSignal;
import com.moovpark.moovparkbackend.dto.response.ChurnRiskResponses.StudentRisk;
import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.Report;
import com.moovpark.moovparkbackend.models.Review;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.LeaveRequestRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassScanLogRepository;
import com.moovpark.moovparkbackend.repositories.ReportRepository;
import com.moovpark.moovparkbackend.repositories.ReviewRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.services.ChurnRiskService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChurnRiskServiceImpl implements ChurnRiskService {

    static final int FLAG_THRESHOLD = 30;
    static final int HIGH_THRESHOLD = 60;
    static final int ATTENDANCE_WINDOW_DAYS = 28;
    static final int MIN_ATTENDANCE_SESSIONS = 3;

    private final StudentRepository studentRepository;
    private final AttendanceRepository attendanceRepository;
    private final TuitionChargeRepository tuitionChargeRepository;
    private final ReviewRepository reviewRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final MoovPassScanLogRepository moovPassScanLogRepository;
    private final ClassScheduleRepository classScheduleRepository;
    private final ReportRepository reportRepository;

    @Override
    @Transactional(readOnly = true)
    public Dashboard assess(Integer rootTenantId, Integer branchId, List<Integer> partnerIds, LocalDate asOf) {
        Objects.requireNonNull(rootTenantId, "rootTenantId");
        Objects.requireNonNull(asOf, "asOf");
        if (partnerIds == null || partnerIds.isEmpty()) {
            return new Dashboard(asOf, 0, 0, List.of());
        }

        List<Student> students = (branchId == null
                ? studentRepository.findByRootTenantIdAndStatus(rootTenantId, StudentStatus.CURRENTLY_STUDYING)
                : studentRepository.findInZoneScope(branchId).stream()
                        .filter(student -> StudentStatus.CURRENTLY_STUDYING.equals(student.getStatus()))
                        .toList());
        if (students.isEmpty()) {
            return new Dashboard(asOf, 0, 0, List.of());
        }

        List<Integer> studentIds = students.stream().map(Student::getId).toList();
        LocalDate evidenceFrom = asOf.minusDays(ATTENDANCE_WINDOW_DAYS * 2L - 1);
        LocalDate recentFrom = asOf.minusDays(ATTENDANCE_WINDOW_DAYS - 1L);

        var attendanceByStudent = group(attendanceRepository.findChurnRiskEvidence(
                studentIds, partnerIds, evidenceFrom, asOf), Attendance::getStudentId);
        var chargesByStudent = group(tuitionChargeRepository
                .findByStudentIdInAndPartnerIdInAndStatusAndDueDateBefore(
                        studentIds, partnerIds, TuitionChargeStatus.DUE, asOf), TuitionCharge::getStudentId);
        List<Review> reviews = branchId == null
                ? reviewRepository.findChurnRiskEvidenceInRoot(
                        studentIds, rootTenantId, asOf.minusDays(90).atStartOfDay())
                : reviewRepository.findChurnRiskEvidenceInBranch(
                        studentIds, rootTenantId, branchId, asOf.minusDays(90).atStartOfDay());
        var reviewsByStudent = group(reviews, Review::getStudentId);
        var leavesByStudent = group(leaveRequestRepository.findChurnRiskEvidence(
                studentIds, partnerIds, evidenceFrom, asOf), leave -> leave.getStudentId());
        var scansByStudent = group(moovPassScanLogRepository.findChurnRiskEvidence(
                studentIds, partnerIds, evidenceFrom, asOf), scan -> scan.getMoovPassKey().getStudentId());
        var classEndsByStudent = group(classScheduleRepository.findChurnRiskClassEnds(
                studentIds, partnerIds), ClassScheduleRepository.StudentClassEnd::getStudentId);
        var reportsByStudent = group(reportRepository.findChurnRiskEvidence(
                studentIds, rootTenantId, partnerIds), Report::getStudentId);

        List<StudentRisk> flagged = new ArrayList<>();
        for (Student student : students) {
            Integer studentId = student.getId();
            List<RiskSignal> signals = new ArrayList<>();
            addAttendanceSignals(signals, attendanceByStudent.getOrDefault(studentId, List.of()), recentFrom, asOf);
            addTuitionSignal(signals, chargesByStudent.getOrDefault(studentId, List.of()), asOf);
            addReviewSignal(signals, reviewsByStudent.getOrDefault(studentId, List.of()));
            addLeaveSignal(signals, leavesByStudent.getOrDefault(studentId, List.of()), asOf);
            addScanSignal(signals, scansByStudent.getOrDefault(studentId, List.of()), recentFrom, asOf);
            addClassEndingSignal(signals, classEndsByStudent.getOrDefault(studentId, List.of()), asOf);
            addReportSignal(signals, reportsByStudent.getOrDefault(studentId, List.of()));

            int score = Math.min(100, signals.stream().mapToInt(RiskSignal::points).sum());
            if (score >= FLAG_THRESHOLD) {
                flagged.add(new StudentRisk(studentId, student.getFullName(), score,
                        score >= HIGH_THRESHOLD ? "HIGH" : "MEDIUM", List.copyOf(signals)));
            }
        }
        flagged.sort(Comparator.comparingInt(StudentRisk::score).reversed()
                .thenComparing(StudentRisk::studentName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                .thenComparing(StudentRisk::studentId));
        return new Dashboard(asOf, students.size(), flagged.size(), List.copyOf(flagged));
    }

    private void addAttendanceSignals(List<RiskSignal> signals, List<Attendance> rows,
                                      LocalDate recentFrom, LocalDate asOf) {
        List<Attendance> eligible = rows.stream()
                .filter(row -> row.getSessionDate() != null)
                .filter(row -> row.getStatus() == AttendanceStatus.PRESENT
                        || row.getStatus() == AttendanceStatus.LATE
                        || row.getStatus() == AttendanceStatus.ABSENT)
                .toList();
        List<Attendance> recent = eligible.stream()
                .filter(row -> !row.getSessionDate().isBefore(recentFrom))
                .toList();
        List<Attendance> previous = eligible.stream()
                .filter(row -> row.getSessionDate().isBefore(recentFrom))
                .toList();
        if (recent.size() >= MIN_ATTENDANCE_SESSIONS && previous.size() >= MIN_ATTENDANCE_SESSIONS) {
            double currentRate = attendanceRate(recent);
            double baselineRate = attendanceRate(previous);
            if (baselineRate - currentRate >= 0.25d) {
                signals.add(new RiskSignal("ATTENDANCE_DROP", 25, currentRate, baselineRate,
                        recent.size(), asOf));
            }
        }

        int consecutive = 0;
        LocalDate latestAbsence = null;
        List<Attendance> newestFirst = recent.stream()
                .sorted(Comparator.comparing(Attendance::getSessionDate).reversed()
                        .thenComparing(Attendance::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        for (Attendance row : newestFirst) {
            if (row.getStatus() != AttendanceStatus.ABSENT) break;
            consecutive++;
            if (latestAbsence == null) latestAbsence = row.getSessionDate();
        }
        if (consecutive >= 2) {
            signals.add(new RiskSignal("CONSECUTIVE_UNEXCUSED_ABSENCE", consecutive >= 3 ? 40 : 30,
                    consecutive, null, consecutive, latestAbsence));
        }
    }

    private double attendanceRate(List<Attendance> rows) {
        long attended = rows.stream().filter(row -> row.getStatus() == AttendanceStatus.PRESENT
                || row.getStatus() == AttendanceStatus.LATE).count();
        return attended / (double) rows.size();
    }

    private void addTuitionSignal(List<RiskSignal> signals, List<TuitionCharge> charges, LocalDate asOf) {
        if (charges.isEmpty()) return;
        long maxDays = charges.stream().map(TuitionCharge::getDueDate).filter(Objects::nonNull)
                .mapToLong(date -> ChronoUnit.DAYS.between(date, asOf)).max().orElse(0);
        LocalDate oldest = charges.stream().map(TuitionCharge::getDueDate).filter(Objects::nonNull)
                .min(LocalDate::compareTo).orElse(null);
        signals.add(new RiskSignal("OVERDUE_TUITION", maxDays >= 14 ? 30 : 20,
                maxDays, null, charges.size(), oldest));
    }

    private void addReviewSignal(List<RiskSignal> signals, List<Review> reviews) {
        Review low = reviews.stream().filter(review -> review.getRating() <= 2)
                .max(Comparator.comparing(Review::getCreatedAt, Comparator.nullsFirst(Comparator.naturalOrder())))
                .orElse(null);
        if (low != null) {
            signals.add(new RiskSignal("LOW_REVIEW", 15, low.getRating(), 3d, 1,
                    toDate(low.getCreatedAt())));
        }
    }

    private void addLeaveSignal(List<RiskSignal> signals, List<?> leaves, LocalDate asOf) {
        if (leaves.size() >= 2) {
            signals.add(new RiskSignal("FREQUENT_LEAVE_REQUESTS", leaves.size() >= 4 ? 20 : 15,
                    leaves.size(), 1d, leaves.size(), asOf));
        }
    }

    private void addScanSignal(List<RiskSignal> signals,
                               List<com.moovpark.moovparkbackend.models.MoovPassScanLog> scans,
                               LocalDate recentFrom, LocalDate asOf) {
        long current = scans.stream().filter(scan -> !scan.getScannedDate().isBefore(recentFrom)).count();
        long baseline = scans.size() - current;
        if (baseline >= 2 && current * 2 <= baseline) {
            signals.add(new RiskSignal("MOOVPASS_SCAN_DROP", 10, current, (double) baseline, current, asOf));
        }
    }

    private void addClassEndingSignal(List<RiskSignal> signals,
                                      List<ClassScheduleRepository.StudentClassEnd> classEnds,
                                      LocalDate asOf) {
        LocalDate lastEnrollmentEnd = classEnds.stream()
                .map(ClassScheduleRepository.StudentClassEnd::getEndDate)
                .filter(Objects::nonNull)
                .max(LocalDate::compareTo)
                .orElse(null);
        if (lastEnrollmentEnd == null || lastEnrollmentEnd.isBefore(asOf)
                || lastEnrollmentEnd.isAfter(asOf.plusDays(21))) return;
        long days = ChronoUnit.DAYS.between(asOf, lastEnrollmentEnd);
        signals.add(new RiskSignal("CLASS_ENDING_NO_NEXT_ENROLLMENT", 20,
                days, null, classEnds.size(), lastEnrollmentEnd));
    }

    private void addReportSignal(List<RiskSignal> signals, List<Report> reports) {
        Map<LocalDate, Map<String, List<Double>>> byDate = new LinkedHashMap<>();
        reports.stream().filter(report -> reportDate(report) != null)
                .sorted(Comparator.comparing(this::reportDate))
                .forEach(report -> safeResults(report).forEach(result -> parseNumber(result.getValue()).ifPresent(value ->
                        byDate.computeIfAbsent(reportDate(report), ignored -> new LinkedHashMap<>())
                                .computeIfAbsent(resultKey(result), ignored -> new ArrayList<>()).add(value))));
        if (byDate.size() < 2) return;
        List<LocalDate> dates = new ArrayList<>(byDate.keySet());
        LocalDate currentDate = dates.get(dates.size() - 1);
        LocalDate baselineDate = dates.get(dates.size() - 2);
        Map<String, Double> current = averages(byDate.get(currentDate));
        Map<String, Double> baseline = averages(byDate.get(baselineDate));
        List<String> comparable = current.keySet().stream().filter(baseline::containsKey).toList();
        if (comparable.isEmpty()) return;
        long declines = comparable.stream().filter(key -> baseline.get(key) - current.get(key) >= 0.5d).count();
        long improvements = comparable.stream().filter(key -> current.get(key) - baseline.get(key) >= 0.5d).count();
        if (declines == 0 || declines <= improvements) return;
        double currentAverage = comparable.stream().mapToDouble(current::get).average().orElse(0);
        double baselineAverage = comparable.stream().mapToDouble(baseline::get).average().orElse(0);
        signals.add(new RiskSignal("REPORT_SCORE_DECLINE", 15, currentAverage, baselineAverage,
                declines, currentDate));
    }

    private Map<String, Double> averages(Map<String, List<Double>> values) {
        return values.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                entry -> entry.getValue().stream().mapToDouble(Double::doubleValue).average().orElse(0),
                (left, right) -> left, LinkedHashMap::new));
    }

    private String resultKey(Report.ReportDetailInfo result) {
        if (result.getCriterionId() != null) return "criterion:" + result.getCriterionId();
        if (result.getTemplateId() != null) return "template:" + result.getTemplateId();
        if (result.getSectionId() != null) return "section:" + result.getSectionId() + ":" + result.getLabel();
        return "label:" + Objects.toString(result.getLabel(), "");
    }

    private OptionalDouble parseNumber(String value) {
        if (value == null || value.isBlank()) return OptionalDouble.empty();
        try {
            return OptionalDouble.of(Double.parseDouble(value.trim()));
        } catch (NumberFormatException ignored) {
            return OptionalDouble.empty();
        }
    }

    private LocalDate reportDate(Report report) {
        return report.getSessionDate() != null ? report.getSessionDate() : toDate(report.getCreatedAt());
    }

    private List<Report.ReportDetailInfo> safeResults(Report report) {
        return report.getResults() == null ? List.of() : report.getResults();
    }

    private LocalDate toDate(LocalDateTime value) {
        return value == null ? null : value.toLocalDate();
    }

    private <T> Map<Integer, List<T>> group(List<T> rows, Function<T, Integer> key) {
        return rows.stream().filter(row -> key.apply(row) != null)
                .collect(Collectors.groupingBy(key, HashMap::new, Collectors.toList()));
    }
}
