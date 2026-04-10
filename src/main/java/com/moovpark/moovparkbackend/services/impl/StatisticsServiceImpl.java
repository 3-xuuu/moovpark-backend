package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.StatisticsResponses;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.StudentRegistrationStats;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.StudentStatsResult;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.TeacherMonthlyStats;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.TeacherStatsResult;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.StatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StatisticsServiceImpl implements StatisticsService {

        private final StudentRepository studentRepository;
        private final AttendanceRepository attendanceRepository;
        private final LeaveRequestRepository leaveRequestRepository;
        private final RegistrationRequestRepository registrationRepository;
        private final InvoiceRepository invoiceRepository;
        private final TeacherRepository teacherRepository;
        private final ClassScheduleRepository scheduleRepository;
        private final CheckInRepository checkInRepository;
        private final PartnerRepository partnerRepository;
        private final StaffRepository staffRepository;
        private final MoovPassKeyRepository keyRepository;

        @Override
        @Transactional(readOnly = true)
        public StudentStatsResult getStudentRegistrationStats(Integer partnerId) {
                List<Student> students = studentRepository.findWithDetailsByPartnerId(partnerId);

                List<StudentRegistrationStats> stats = students.stream().map(student -> {
                        Integer sid = student.getId();

                        // Attendance counts by status
                        Map<AttendanceStatus, Long> attendanceCounts = new EnumMap<>(AttendanceStatus.class);
                        attendanceRepository.countByStudentIdGroupByStatus(sid).forEach(row -> {
                                AttendanceStatus status = (AttendanceStatus) row[0];
                                Long count = (Long) row[1];
                                attendanceCounts.put(status, count);
                        });

                        long totalRegistrations = registrationRepository.findByStudentId(sid).size();
                        long totalLeave = leaveRequestRepository.findByStudentId(sid).size();

                        // WHY: Invoice is linked via RegistrationRequest → studentId, not directly.
                        // Count invoices through registration requests for this student.
                        long totalInvoices = registrationRepository.findByStudentId(sid).stream()
                                        .mapToLong(reg -> invoiceRepository.findByRegistrationRequestId(reg.getId())
                                                        .size())
                                        .sum();

                        // Class name from first StudentClass association
                        String className = student.getStudentClasses().stream()
                                        .findFirst()
                                        .map(sc -> sc.getClassEntity() != null ? sc.getClassEntity().getClassName()
                                                        : null)
                                        .orElse(null);

                        return new StudentRegistrationStats(
                                        sid,
                                        student.getFullName(),
                                        student.getParent() != null ? student.getParent().getFullName() : null,
                                        className,
                                        totalRegistrations,
                                        attendanceCounts.getOrDefault(AttendanceStatus.PRESENT, 0L),
                                        attendanceCounts.getOrDefault(AttendanceStatus.ABSENT, 0L),
                                        attendanceCounts.getOrDefault(AttendanceStatus.LATE, 0L),
                                        totalLeave,
                                        totalInvoices);
                }).toList();

                return new StudentStatsResult(stats, stats.size());
        }

        @Override
        @Transactional(readOnly = true)
        public TeacherStatsResult getTeacherMonthlyStats(Integer partnerId, LocalDate fromDate, LocalDate toDate) {
                List<Teacher> teachers = teacherRepository.findByPartnerId(partnerId);

                List<TeacherMonthlyStats> stats = teachers.stream().map(teacher -> {
                        Integer tid = teacher.getId();

                        // WHY: Scheduled sessions = all ClassSchedules in date range for this teacher
                        long scheduledSessions = scheduleRepository
                                        .findByTeacherIdAndDateBetween(tid, fromDate, toDate).size();

                        // WHY: Check-ins = teacher physically checked in for their sessions
                        List<ClassSchedule> schedules = scheduleRepository.findByTeacherIdAndDateBetween(tid, fromDate,
                                        toDate);
                        long checkedIn = schedules.stream()
                                        .filter(s -> checkInRepository.existsByScheduleId(s.getId()))
                                        .count();

                        double rate = scheduledSessions > 0
                                        ? (double) checkedIn / scheduledSessions * 100.0
                                        : 0.0;

                        return new TeacherMonthlyStats(
                                        tid, teacher.getFullName(),
                                        scheduledSessions, checkedIn,
                                        Math.round(rate * 100.0) / 100.0);
                }).toList();

                return new TeacherStatsResult(stats, stats.size());
        }

        // ──── System Admin ────

        @Override
        @Transactional(readOnly = true)
        public StatisticsResponses.SystemOverviewStats getSystemOverviewStats() {
                // Warning: This requires partnerRepository and staffRepository to be injected
                long totalCenters = partnerRepository.findAll().stream()
                                .filter(p -> p.getType() == PartnerType.CENTER)
                                .count();
                long totalPartners = partnerRepository.findAll().stream()
                                .filter(p -> p.getType() == PartnerType.PARTNER)
                                .count();
                long totalTeachers = teacherRepository.count();
                long totalStudents = studentRepository.count();
                long totalStaff = staffRepository.count();

                long activeCenters = partnerRepository.findAll().stream()
                                .filter(p -> p.getType() == PartnerType.CENTER
                                                &&
                                                p.getStatus() == PartnerStatus.ACTIVATE)
                                .count();

                long totalKeys = keyRepository.count();
                // Giả sử giá trung bình mỗi key là 100,000đ, phí nền tảng 5% -> 5,000đ/key
                long systemRevenue = totalKeys * 5000L;

                return new StatisticsResponses.SystemOverviewStats(
                                totalCenters, activeCenters, totalPartners, totalTeachers, totalStudents, totalStaff,
                                totalKeys, systemRevenue);
        }
}
