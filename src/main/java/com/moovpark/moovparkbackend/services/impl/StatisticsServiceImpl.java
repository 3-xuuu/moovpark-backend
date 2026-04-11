package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.StatisticsResponses;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.StudentRegistrationStats;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.StudentStatsResult;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.TeacherMonthlyStats;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.TeacherStatsResult;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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

        // ──── System Admin Dashboard v2 ────

        /** Platform fee per key — 5% of assumed average price 100,000đ = 5,000đ. */
        private static final long PLATFORM_FEE_PER_KEY = 5_000L;

        @Override
        @Transactional(readOnly = true)
        public StatisticsResponses.AdminDashboardResponse getAdminDashboard(
                        LocalDate fromDate, LocalDate toDate) {

                LocalDateTime from = fromDate.atStartOfDay();
                LocalDateTime to = toDate.atTime(23, 59, 59);

                // 1. Summary KPIs (reuse existing logic)
                StatisticsResponses.SystemOverviewStats summary = getSystemOverviewStats();

                // 2. Daily trend — area chart data
                // WHY: JPQL GROUP BY date → trả về List<Object[]> {date, count}
                List<StatisticsResponses.DailyKeyStats> dailyTrend = keyRepository.countByDateRange(from, to)
                                .stream()
                                .map(row -> new StatisticsResponses.DailyKeyStats(
                                                row[0].toString(),
                                                (Long) row[1],
                                                (Long) row[1] * PLATFORM_FEE_PER_KEY))
                                .toList();

                // 3. Category breakdown — donut chart
                List<StatisticsResponses.CategoryStats> categoryBreakdown = keyRepository
                                .countByCategoryAndDateRange(from, to)
                                .stream()
                                .map(row -> {
                                        // WHY: passCategory lưu int trong DB (1=Entry, 2=Class)
                                        int code = (Integer) row[0];
                                        String label = code == 1 ? "Entry Pass" : "Class Pass";
                                        return new StatisticsResponses.CategoryStats(label, (Long) row[1]);
                                })
                                .toList();

                // 4. Top centers — horizontal bar chart
                // WHY: Query trả về partnerId + count, cần resolve tên center.
                // Dùng batch lookup thay vì N+1.
                List<Object[]> rawTopCenters = keyRepository.countGroupByPartnerAndDateRange(from, to);
                List<Integer> partnerIds = rawTopCenters.stream()
                                .map(row -> (Integer) row[0])
                                .toList();

                // WHY: Batch fetch tên partner — tránh N+1 query khi map partnerId → name
                Map<Integer, String> partnerNameMap = partnerRepository.findAllById(partnerIds)
                                .stream()
                                .collect(java.util.stream.Collectors.toMap(
                                                p -> p.getId(),
                                                p -> p.getName() != null ? p.getName() : "Unknown"));

                List<StatisticsResponses.TopCenterStats> topCenters = rawTopCenters.stream()
                                .limit(10) // top 10
                                .map(row -> {
                                        Integer pid = (Integer) row[0];
                                        long count = (Long) row[1];
                                        return new StatisticsResponses.TopCenterStats(
                                                        pid,
                                                        partnerNameMap.getOrDefault(pid, "Unknown"),
                                                        count,
                                                        count * PLATFORM_FEE_PER_KEY);
                                })
                                .toList();

                // 5. Aggregated totals for the selected date range
                long keysInRange = keyRepository.countByGeneratedAtBetween(from, to);
                long revenueInRange = keysInRange * PLATFORM_FEE_PER_KEY;

                return new StatisticsResponses.AdminDashboardResponse(
                                summary, dailyTrend, categoryBreakdown, topCenters,
                                keysInRange, revenueInRange);
        }

        @Override
        @Transactional(readOnly = true)
        public StatisticsResponses.CenterDashboardResponse getCenterDashboard(
                        Integer centerId, LocalDate fromDate, LocalDate toDate) {

                LocalDateTime from = fromDate.atStartOfDay();
                LocalDateTime to = toDate.atTime(23, 59, 59);

                // Lấy danh sách sub-partners
                List<com.moovpark.moovparkbackend.models.Partner> subPartners = partnerRepository
                                .findByParentId(centerId);
                List<Integer> partnerIds = subPartners.stream().map(com.moovpark.moovparkbackend.models.Partner::getId)
                                .toList();

                long totalPartners = subPartners.size();
                long activePartners = subPartners.stream().filter(p -> p.getStatus() == PartnerStatus.ACTIVATE).count();

                // Lấy các metrics
                long totalTeachers = partnerIds.isEmpty() ? 0 : teacherRepository.findByPartnerIdIn(partnerIds).size();

                // Học viên
                long totalStudents = partnerIds.isEmpty() ? 0 : studentRepository.findByPartnerIdIn(partnerIds).size();

                // Doanh thu và top partners
                List<StatisticsResponses.TopPartnerStats> topPartners = new java.util.ArrayList<>();
                long totalRevenue = 0;

                if (!partnerIds.isEmpty()) {
                        List<Object[]> rawCounts = keyRepository.countGroupByPartnerIdsAndDateRange(partnerIds, from,
                                        to);

                        // Map id -> name (batch lookup avoids N+1)
                        List<Integer> foundIds = rawCounts.stream().map(row -> (Integer) row[0]).toList();
                        Map<Integer, String> partnerNames = partnerRepository.findAllById(foundIds).stream()
                                        .collect(Collectors.toMap(Partner::getId,
                                                        Partner::getName));

                        for (Object[] row : rawCounts) {
                                Integer pId = (Integer) row[0];
                                long keysGenerated = (Long) row[1];
                                long revenue = keysGenerated * 100_000L; // Giả sử 1 key mang lại 100k doanh thu

                                totalRevenue += revenue;
                                String name = partnerNames.getOrDefault(pId, "Unknown Partner");
                                topPartners.add(new StatisticsResponses.TopPartnerStats(pId, name, revenue));
                        }
                }

                return new StatisticsResponses.CenterDashboardResponse(
                                totalPartners, activePartners, totalTeachers, totalStudents, totalRevenue, topPartners);
        }

        @Override
        @Transactional(readOnly = true)
        public StatisticsResponses.CenterRevenueReport getCenterRevenueReport(
                        Integer centerId, LocalDate fromDate, LocalDate toDate) {

                LocalDateTime from = fromDate.atStartOfDay();
                LocalDateTime to = toDate.atTime(23, 59, 59);

                List<Partner> subPartners = partnerRepository.findByParentId(centerId);
                List<Integer> partnerIds = subPartners.stream().map(Partner::getId).toList();

                long totalKeys = 0;
                long totalRevenue = 0;
                List<StatisticsResponses.DailyKeyStats> dailyTrend = new ArrayList<>();
                List<StatisticsResponses.PartnerRevenueItem> partnerBreakdown = new ArrayList<>();

                if (!partnerIds.isEmpty()) {
                        // 1. Daily trend
                        // Note: MoovPassKeyRepository countByDateRange is system-wide. We need one for
                        // partnerIds!
                        // But wait! We don't have countByPartnerIdsAndDateRange grouped by DATE.
                        // I will fetch all keys and aggregate in memory to save creating a new query.
                        List<MoovPassKey> keys = keyRepository.findWithDetailsByPartnerIds(partnerIds).stream()
                                        .filter(k -> !k.getGeneratedAt().isBefore(from)
                                                        && !k.getGeneratedAt().isAfter(to))
                                        .toList();

                        totalKeys = keys.size();
                        totalRevenue = totalKeys * 100_000L;

                        // Aggregate Daily Trend
                        Map<String, Long> dailyCounts = keys.stream()
                                        .collect(Collectors.groupingBy(
                                                        k -> k.getGeneratedAt().toLocalDate().toString(),
                                                        Collectors.counting()));

                        // Sort by date string
                        dailyTrend = dailyCounts.entrySet().stream()
                                        .sorted(Map.Entry.comparingByKey())
                                        .map(e -> new StatisticsResponses.DailyKeyStats(
                                                        e.getKey(), e.getValue(), e.getValue() * 100_000L))
                                        .toList();

                        // 2. Partner Breakdown
                        Map<Integer, Long> partnerCounts = keys.stream()
                                        .collect(Collectors.groupingBy(MoovPassKey::getPartnerId,
                                                        Collectors.counting()));

                        Map<Integer, String> partnerNames = subPartners.stream()
                                        .collect(Collectors.toMap(Partner::getId, Partner::getName));

                        for (Map.Entry<Integer, Long> entry : partnerCounts.entrySet()) {
                                Integer pId = entry.getKey();
                                long count = entry.getValue();
                                long rev = count * 100_000L;
                                double pct = totalRevenue == 0 ? 0 : (double) rev / totalRevenue * 100.0;
                                partnerBreakdown.add(new StatisticsResponses.PartnerRevenueItem(
                                                pId, partnerNames.getOrDefault(pId, "Unknown"), count, rev,
                                                Math.round(pct * 100.0) / 100.0));
                        }

                        partnerBreakdown.sort((a, b) -> Long.compare(b.revenue(), a.revenue()));
                }

                return new StatisticsResponses.CenterRevenueReport(
                                totalRevenue, totalKeys, dailyTrend, partnerBreakdown);
        }
}
