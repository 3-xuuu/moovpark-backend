package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.StatisticsResponses;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.StudentRegistrationStats;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.StudentStatsResult;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.TeacherMonthlyStats;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.TeacherStatsResult;
import com.moovpark.moovparkbackend.models.CenterKeyConfig;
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

import java.math.BigDecimal;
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
        private final CenterKeyConfigRepository keyConfigRepository;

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

        // ──── Partner Admin ────
        @Override
        @Transactional(readOnly = true)
        public StatisticsResponses.PartnerDashboardData getPartnerDashboardKpi(Integer partnerId) {
                long totalKeysGenerated = keyRepository.countByPartnerId(partnerId);

                long pendingRegistrations = registrationRepository.findAll().stream()
                                .filter(r -> r.getPartner() != null && r.getPartner().getId().equals(partnerId))
                                .filter(r -> r.getStatus() != null
                                                && r.getStatus().toString().equalsIgnoreCase("PENDING"))
                                .count();

                long activeStudents = studentRepository.findWithDetailsByPartnerId(partnerId).stream()
                                .filter(s -> s.getStatus() != null
                                                && (s.getStatus().equalsIgnoreCase("Currently studying") ||
                                                                s.getStatus().equalsIgnoreCase("CURRENTLY_STUDYING") ||
                                                                s.getStatus().equalsIgnoreCase("STUDYING") ||
                                                                s.getStatus().equalsIgnoreCase("active")))
                                .count();

                long activeTeachers = teacherRepository.findByPartnerId(partnerId).stream()
                                .filter(com.moovpark.moovparkbackend.models.Teacher::isActive)
                                .count();

                // Mocking scan logs metrics for now as they focus on general partner stats
                return new StatisticsResponses.PartnerDashboardData(
                                partnerId, totalKeysGenerated, 0L,
                                100.0, pendingRegistrations, activeStudents, activeTeachers);
        }

        @Override
        @Transactional(readOnly = true)
        public StatisticsResponses.StudentDistributionStats getStudentDistribution(Integer partnerId) {
                List<Student> students = studentRepository.findByPartnerId(partnerId);

                long totalStudents = students.size();
                long studying = students.stream()
                                .filter(s -> s.getStatus() != null
                                                && (s.getStatus().equalsIgnoreCase("Currently studying") ||
                                                                s.getStatus().equalsIgnoreCase("CURRENTLY_STUDYING") ||
                                                                s.getStatus().equalsIgnoreCase("STUDYING") ||
                                                                s.getStatus().equalsIgnoreCase("active")))
                                .count();

                long reserved = students.stream()
                                .filter(s -> s.getStatus() != null
                                                && s.getStatus().equalsIgnoreCase("Temporarily suspended")
                                                || (s.getStatus() != null && s.getStatus()
                                                                .equalsIgnoreCase("TEMPORARILY_SUSPENDED")))
                                .count();

                long leaved = students.stream()
                                .filter(s -> s.getStatus() != null && s.getStatus().equalsIgnoreCase("Dropped out")
                                                || (s.getStatus() != null
                                                                && s.getStatus().equalsIgnoreCase("DROPPED_OUT")))
                                .count();

                // Fake graduated and leave requests for now
                long graduated = students.stream()
                                .filter(s -> s.getStatus() != null && s.getStatus().equalsIgnoreCase("Finish")
                                                || (s.getStatus() != null && s.getStatus().equalsIgnoreCase("FINISH")))
                                .count();
                long totalLeaveRequests = leaveRequestRepository.findAll().stream()
                                .filter(l -> l.getStudent() != null && l.getStudent().getPartnerId().equals(partnerId))
                                .count();

                return new StatisticsResponses.StudentDistributionStats(
                                totalStudents, studying, reserved, leaved, graduated, totalLeaveRequests);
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
                
                // WHY: Phí nền tảng là 5% tổng doanh thu thực tế, không dùng $0.15 fixed nữa.
                BigDecimal totalSales = BigDecimal.ZERO;
                Map<String, CenterKeyConfig> activeConfigMap = keyConfigRepository.findByEffectiveToIsNull()
                        .stream()
                        .collect(Collectors.toMap(
                                c -> c.getCenterId() + "_" + c.getPassType(),
                                c -> c,
                                (existing, replacement) -> existing));

                List<MoovPassKey> allKeys = keyRepository.findAll();
                for (MoovPassKey k : allKeys) {
                    // Resolve centerId (Complex) to get correct pricing config
                    Integer centerId = (k.getPartner() != null) ? k.getPartner().resolveCenterId() : null;
                    if (centerId != null) {
                        CenterKeyConfig config = activeConfigMap.get(centerId + "_" + k.getPassType());
                        BigDecimal price = calculateKeyRevenue(config, k);
                        totalSales = totalSales.add(price);
                    }
                }

                BigDecimal systemRevenue = totalSales.multiply(BigDecimal.valueOf(0.05));

                return new StatisticsResponses.SystemOverviewStats(
                                totalCenters, activeCenters, totalPartners, totalTeachers, totalStudents, totalStaff,
                                totalKeys, systemRevenue);
        }

        // ──── System Admin Dashboard v2 ────

        /** Platform fee per key — assume $0.15 platform fee (5% of $3.00). */
        private static final double PLATFORM_FEE_PER_KEY = 0.15;

        @Override
        @Transactional(readOnly = true)
        public StatisticsResponses.AdminDashboardResponse getAdminDashboard(
                        LocalDate fromDate, LocalDate toDate) {

                LocalDateTime from = fromDate.atStartOfDay();
                LocalDateTime to = toDate.atTime(23, 59, 59);

                // 1. Summary KPIs
                StatisticsResponses.SystemOverviewStats summary = getSystemOverviewStats();

                // 2. Fetch all keys in range to calculate real 5% fee
                List<MoovPassKey> keysInRange = keyRepository.findAll().stream()
                        .filter(k -> !k.getGeneratedAt().isBefore(from) && !k.getGeneratedAt().isAfter(to))
                        .toList();

                Map<String, CenterKeyConfig> activeConfigMap = keyConfigRepository.findByEffectiveToIsNull()
                        .stream()
                        .collect(Collectors.toMap(
                                c -> c.getCenterId() + "_" + c.getPassType(),
                                c -> c,
                                (existing, replacement) -> existing));

                // Helper to get 5% fee of a key
                java.util.function.Function<MoovPassKey, BigDecimal> getFee = (k) -> {
                    Integer cId = (k.getPartner() != null) ? k.getPartner().resolveCenterId() : null;
                    if (cId == null) return BigDecimal.ZERO;
                    CenterKeyConfig config = activeConfigMap.get(cId + "_" + k.getPassType());
                    return calculateKeyRevenue(config, k).multiply(BigDecimal.valueOf(0.05));
                };

                // 2. Daily trend
                Map<String, StatisticsResponses.DailyKeyStats> dailyMap = new java.util.HashMap<>();
                for (MoovPassKey k : keysInRange) {
                    String d = k.getGeneratedAt().toLocalDate().toString();
                    BigDecimal fee = getFee.apply(k);
                    StatisticsResponses.DailyKeyStats existing = dailyMap.getOrDefault(d, new StatisticsResponses.DailyKeyStats(d, 0L, BigDecimal.ZERO));
                    dailyMap.put(d, new StatisticsResponses.DailyKeyStats(d, existing.keysGenerated() + 1, existing.revenue().add(fee)));
                }
                List<StatisticsResponses.DailyKeyStats> dailyTrend = new ArrayList<>(dailyMap.values());
                dailyTrend.sort((a,b) -> a.date().compareTo(b.date()));

                // 3. Category breakdown
                Map<String, Long> catMap = keysInRange.stream()
                        .collect(Collectors.groupingBy(k -> k.getPassCategory() == 1 ? "Entry Pass" : "Class Pass", Collectors.counting()));
                List<StatisticsResponses.CategoryStats> categoryBreakdown = catMap.entrySet().stream()
                        .map(e -> new StatisticsResponses.CategoryStats(e.getKey(), e.getValue()))
                        .toList();

                // 4. Top centers
                Map<Integer, BigDecimal> centerFeeMap = new java.util.HashMap<>();
                Map<Integer, Long> centerCountMap = new java.util.HashMap<>();
                for (MoovPassKey k : keysInRange) {
                    Integer pid = k.getPartnerId();
                    BigDecimal fee = getFee.apply(k);
                    centerFeeMap.put(pid, centerFeeMap.getOrDefault(pid, BigDecimal.ZERO).add(fee));
                    centerCountMap.put(pid, centerCountMap.getOrDefault(pid, 0L) + 1);
                }

                List<Integer> topIds = centerFeeMap.keySet().stream().toList();
                Map<Integer, String> pNames = partnerRepository.findAllById(topIds).stream()
                        .collect(Collectors.toMap(Partner::getId, p -> p.getName() != null ? p.getName() : "Unknown"));

                List<StatisticsResponses.TopCenterStats> topCenters = centerFeeMap.entrySet().stream()
                        .map(e -> new StatisticsResponses.TopCenterStats(e.getKey(), pNames.getOrDefault(e.getKey(), "Unknown"), centerCountMap.get(e.getKey()), e.getValue()))
                        .sorted((a,b) -> b.revenue().compareTo(a.revenue()))
                        .limit(10)
                        .toList();

                BigDecimal revenueInRange = keysInRange.stream().map(getFee).reduce(BigDecimal.ZERO, BigDecimal::add);

                return new StatisticsResponses.AdminDashboardResponse(
                                summary, dailyTrend, categoryBreakdown, topCenters,
                                (long)keysInRange.size(), revenueInRange, "SGD");
        }

        @Override
        @Transactional(readOnly = true)
        public StatisticsResponses.CenterDashboardResponse getCenterDashboard(
                        Integer centerId, LocalDate fromDate, LocalDate toDate) {

                LocalDateTime from = fromDate.atStartOfDay();
                LocalDateTime to = toDate.atTime(23, 59, 59);

                Partner currentAdmin = partnerRepository.findById(centerId)
                                .orElseThrow(() -> new RuntimeException("Partner not found"));

                List<Partner> relevantPartners;
                if (currentAdmin.getType() == PartnerType.CENTER) {
                        relevantPartners = new ArrayList<>(partnerRepository.findByParentId(centerId));
                        // Include center itself to track its own key generation revenue
                        relevantPartners.add(currentAdmin);
                } else {
                        relevantPartners = List.of(currentAdmin);
                }

                List<Integer> partnerIds = relevantPartners.stream().map(Partner::getId).toList();

                long totalPartners = currentAdmin.getType() == PartnerType.CENTER ? relevantPartners.size() - 1 : 0;
                long activePartners = currentAdmin.getType() == PartnerType.CENTER
                                ? relevantPartners.stream()
                                                .filter(p -> p.getStatus() == PartnerStatus.ACTIVATE
                                                                && p.getType() != PartnerType.CENTER)
                                                .count()
                                : 0;

                long totalTeachers = partnerIds.isEmpty() ? 0 : teacherRepository.findByPartnerIdIn(partnerIds).size();
                long totalStudents = partnerIds.isEmpty() ? 0 : studentRepository.findByPartnerIdIn(partnerIds).size();

                List<StatisticsResponses.TopPartnerStats> topPartners = new java.util.ArrayList<>();
                BigDecimal totalRevenue = BigDecimal.ZERO;

                if (!partnerIds.isEmpty()) {

                        Map<String, CenterKeyConfig> activeConfigMap = keyConfigRepository.findByEffectiveToIsNull()
                                        .stream()
                                        .collect(Collectors.toMap(
                                                        c -> c.getCenterId() + "_" + c.getPassType(),
                                                        c -> c,
                                                        (existing, replacement) -> existing));

                        List<MoovPassKey> keys = keyRepository.findWithDetailsByPartnerIds(partnerIds).stream()
                                        .filter(k -> !k.getGeneratedAt().isBefore(from)
                                                        && !k.getGeneratedAt().isAfter(to))
                                        .toList();

                        Map<Integer, List<MoovPassKey>> keysByPartner = keys.stream()
                                        .collect(Collectors.groupingBy(MoovPassKey::getPartnerId));

                        Map<Integer, String> partnerNames = relevantPartners.stream()
                                        .collect(Collectors.toMap(Partner::getId, Partner::getName));

                        for (Map.Entry<Integer, List<MoovPassKey>> entry : keysByPartner.entrySet()) {
                                Integer pId = entry.getKey();
                                List<MoovPassKey> partnerKeys = entry.getValue();

                                Partner p = relevantPartners.stream().filter(sp -> sp.getId().equals(pId)).findFirst()
                                                .orElse(currentAdmin);
                                Integer cId = p.getType() == PartnerType.CENTER ? p.getId()
                                                : (p.getParentId() != null ? p.getParentId() : p.getId());

                                BigDecimal partnerRevenue = BigDecimal.ZERO;
                                for (MoovPassKey k : partnerKeys) {
                                        CenterKeyConfig config = activeConfigMap.get(cId + "_" + k.getPassType());
                                        BigDecimal price = calculateKeyRevenue(config, k);
                                        partnerRevenue = partnerRevenue.add(price);
                                }

                                totalRevenue = totalRevenue.add(partnerRevenue);
                                String name = partnerNames.getOrDefault(pId, "Unknown Partner");
                                topPartners.add(new StatisticsResponses.TopPartnerStats(pId, name, partnerRevenue));
                        }

                        topPartners.sort((a, b) -> b.revenue().compareTo(a.revenue()));
                        if (topPartners.size() > 10)
                                topPartners = topPartners.subList(0, 10);
                }

                return new StatisticsResponses.CenterDashboardResponse(
                                totalPartners, activePartners, totalTeachers, totalStudents, totalRevenue, topPartners,
                                com.moovpark.moovparkbackend.utils.CurrencyResolver.fromCountry(currentAdmin.getCountry()));
        }

        @Override
        @Transactional(readOnly = true)
        public StatisticsResponses.CenterRevenueReport getCenterRevenueReport(
                        Integer centerId, LocalDate fromDate, LocalDate toDate) {

                LocalDateTime from = fromDate.atStartOfDay();
                LocalDateTime to = toDate.atTime(23, 59, 59);

                Partner currentAdmin = partnerRepository.findById(centerId)
                                .orElseThrow(() -> new RuntimeException("Partner not found"));

                List<Partner> relevantPartners;
                if (currentAdmin.getType() == PartnerType.CENTER) {
                        relevantPartners = new ArrayList<>(partnerRepository.findByParentId(centerId));
                        relevantPartners.add(currentAdmin);
                } else {
                        relevantPartners = List.of(currentAdmin);
                }

                List<Integer> partnerIds = relevantPartners.stream().map(Partner::getId).toList();

                long totalKeys = 0;
                BigDecimal totalRevenue = BigDecimal.ZERO;
                List<StatisticsResponses.DailyKeyStats> dailyTrend = new ArrayList<>();
                List<StatisticsResponses.PartnerRevenueItem> partnerBreakdown = new ArrayList<>();

                if (!partnerIds.isEmpty()) {

                        Map<String, CenterKeyConfig> activeConfigMap = keyConfigRepository.findByEffectiveToIsNull()
                                        .stream()
                                        .collect(Collectors.toMap(
                                                        c -> c.getCenterId() + "_" + c.getPassType(),
                                                        c -> c,
                                                        (existing, replacement) -> existing));

                        List<MoovPassKey> keys = keyRepository.findWithDetailsByPartnerIds(partnerIds).stream()
                                        .filter(k -> !k.getGeneratedAt().isBefore(from)
                                                        && !k.getGeneratedAt().isAfter(to))
                                        .toList();

                        totalKeys = keys.size();

                        // Create lookup maps
                        Map<Integer, String> partnerNames = relevantPartners.stream()
                                        .collect(Collectors.toMap(Partner::getId, Partner::getName));

                        // Compute revenue for each key to populate trend and breakdown accurate
                        Map<String, BigDecimal> dailyRevenueMap = new java.util.HashMap<>();
                        Map<String, Long> dailyKeysMap = new java.util.HashMap<>();
                        Map<Integer, BigDecimal> partnerRevenueMap = new java.util.HashMap<>();
                        Map<Integer, Long> partnerKeysMap = new java.util.HashMap<>();

                        for (MoovPassKey k : keys) {
                                Partner p = relevantPartners.stream().filter(sp -> sp.getId().equals(k.getPartnerId()))
                                                .findFirst().orElse(currentAdmin);
                                Integer cId = p.getType() == PartnerType.CENTER ? p.getId()
                                                : (p.getParentId() != null ? p.getParentId() : p.getId());
                                CenterKeyConfig config = activeConfigMap.get(cId + "_" + k.getPassType());
                                BigDecimal price = calculateKeyRevenue(config, k);

                                totalRevenue = totalRevenue.add(price);

                                String dateStr = k.getGeneratedAt().toLocalDate().toString();
                                dailyKeysMap.put(dateStr, dailyKeysMap.getOrDefault(dateStr, 0L) + 1);
                                dailyRevenueMap.put(dateStr,
                                                dailyRevenueMap.getOrDefault(dateStr, BigDecimal.ZERO).add(price));

                                partnerKeysMap.put(k.getPartnerId(),
                                                partnerKeysMap.getOrDefault(k.getPartnerId(), 0L) + 1);
                                partnerRevenueMap.put(k.getPartnerId(), partnerRevenueMap
                                                .getOrDefault(k.getPartnerId(), BigDecimal.ZERO).add(price));
                        }

                        // Daily Trend
                        for (String dateStr : dailyKeysMap.keySet()) {
                                dailyTrend.add(new StatisticsResponses.DailyKeyStats(
                                                dateStr, dailyKeysMap.get(dateStr), dailyRevenueMap.get(dateStr)));
                        }
                        dailyTrend.sort((a, b) -> a.date().compareTo(b.date()));

                        // Partner Breakdown
                        for (Integer pId : partnerKeysMap.keySet()) {
                                long count = partnerKeysMap.get(pId);
                                BigDecimal rev = partnerRevenueMap.get(pId);

                                double pct = 0;
                                if (totalRevenue.compareTo(BigDecimal.ZERO) > 0) {
                                        pct = rev.doubleValue() / totalRevenue.doubleValue() * 100.0;
                                }

                                partnerBreakdown.add(new StatisticsResponses.PartnerRevenueItem(
                                                pId, partnerNames.getOrDefault(pId, "Unknown"), count, rev,
                                                Math.round(pct * 100.0) / 100.0));
                        }

                        partnerBreakdown.sort((a, b) -> b.revenue().compareTo(a.revenue()));
                }

                return new StatisticsResponses.CenterRevenueReport(
                                totalRevenue, totalKeys, dailyTrend, partnerBreakdown,
                                com.moovpark.moovparkbackend.utils.CurrencyResolver.fromCountry(currentAdmin.getCountry()));
        }

        private BigDecimal calculateKeyRevenue(CenterKeyConfig config, MoovPassKey key) {
                if (config == null)
                        return BigDecimal.ZERO;
                
                int type = key.getPassType();
                
                // WHY: Entry Pass và Day Pass thường là giá cố định theo gói (template).
                // Ưu tiên dùng config.getPrice() đã tính toán sẵn để tránh lỗi nhân sai duration/usage.
                if (type == 1 || type == 2) {
                    if (config.getPrice() != null && config.getPrice().compareTo(BigDecimal.ZERO) > 0) {
                        return config.getPrice();
                    }
                }

                switch (type) {
                        case 1: // Entry Pass
                                return config.getPricePerEntry() != null && key.getTotalSessions() > 0
                                                ? config.getPricePerEntry()
                                                                .multiply(BigDecimal.valueOf(key.getTotalSessions()))
                                                : (config.getPrice() != null ? config.getPrice() : BigDecimal.ZERO);
                        case 2: // Day Pass
                                return config.getPricePerDay() != null && key.getDurationDays() > 0
                                                ? config.getPricePerDay()
                                                                .multiply(BigDecimal.valueOf(key.getDurationDays()))
                                                : (config.getPrice() != null ? config.getPrice() : BigDecimal.ZERO);
                        case 3: // Session Pass
                                // WHY: Session Pass cho phép bán số lượng linh hoạt (e.g. gói 10 buổi, 20 buổi).
                                // Nên tính theo pricePerSession * actualSessions.
                                return config.getPricePerSession() != null && key.getTotalSessions() > 0
                                                ? config.getPricePerSession()
                                                                .multiply(BigDecimal.valueOf(key.getTotalSessions()))
                                                : (config.getPrice() != null ? config.getPrice() : BigDecimal.ZERO);
                        default:
                                return config.getPrice() != null ? config.getPrice() : BigDecimal.ZERO;
                }
        }
}
