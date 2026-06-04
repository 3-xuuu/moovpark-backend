package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.StatisticsResponses;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.StudentRegistrationStats;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.StudentStatsResult;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.TeacherMonthlyStats;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.TeacherStatsResult;
import com.moovpark.moovparkbackend.models.CenterKeyConfig;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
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
        private final TeacherZoneAssignmentRepository teacherZoneAssignmentRepository;
        private final EventRegistrationRepository eventRegistrationRepository;

        @Override
        @Transactional(readOnly = true)
        public StudentStatsResult getStudentRegistrationStats(Integer partnerId) {
                List<Student> students = studentRepository.findWithDetailsByRootTenantId(partnerId);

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
                List<Teacher> teachers = teacherRepository.findByRootTenantId(partnerId);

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
                // WHY scope-aware queries: Sau migration V20260514, teacher/student
                //   thuoc ROOT (Complex/Center) qua root_tenant_id. Zone access pool
                //   qua junction (TeacherZoneAssignment) hoac enrollment (StudentClass).
                //
                //   - Caller la ROOT (CENTER/COMPLEX) -> pool view qua findByRootTenantIdIn
                //       voi poolIds = [root, ...zones con]. WHY IN thay vi single-id:
                //       Student/Teacher.rootTenantId co the bi denormalize ve zone.id qua
                //       cac path tao khac nhau (Reception staff create qua zone, legacy
                //       data pre-V20260514, ...). IN clause "[root + children]" la safety
                //       net — chap nhan moi value valid trong group, khong mat data.
                //       Cung pattern voi getCenterDashboard.
                //   - Caller la PARTNER (zone/sub-partner)  -> dung scope API:
                //       * students: findEnrolledInZone (via class.partner_id = zone)
                //       * teachers: TeacherZoneAssignment count theo zone_id + ACTIVE
                Partner partner = partnerRepository.findById(partnerId).orElse(null);
                boolean isRoot = partner != null
                                && (partner.getType() == PartnerType.CENTER
                                                || partner.getType() == PartnerType.COMPLEX);

                // WHY tinh poolIds som: dung chung cho 4 metric (students, teachers,
                //   pendingRegistrations, monthlyRevenue). Tranh duplicate findByParentId.
                List<Integer> poolIds;
                if (isRoot) {
                        poolIds = new ArrayList<>();
                        poolIds.add(partnerId);
                        partnerRepository.findByParentId(partnerId).forEach(c -> poolIds.add(c.getId()));
                } else {
                        poolIds = List.of(partnerId);
                }

                // WHY pendingRegistrations dung poolIds: ACADEMIC/RECEPTION staff o root
                //   can thay PENDING tu CA root + zones con (zone admin tao registration
                //   gan partnerId=zone.id). Filter single complex.id se miss het pending
                //   cua zone.
                long pendingRegistrations = registrationRepository.findAll().stream()
                                .filter(r -> r.getPartner() != null && poolIds.contains(r.getPartner().getId()))
                                .filter(r -> r.getStatus() != null
                                                && r.getStatus().toString().equalsIgnoreCase("PENDING"))
                                .count();

                long activeStudents;
                long activeTeachers;
                if (isRoot) {
                        activeStudents = studentRepository.findByRootTenantIdIn(poolIds).stream()
                                        .filter(this::isActiveStudent)
                                        .count();
                        activeTeachers = teacherRepository.findByRootTenantIdIn(poolIds).stream()
                                        .filter(com.moovpark.moovparkbackend.models.Teacher::isActive)
                                        .count();
                } else {
                        // Zone/partner-of-center: scope qua enrollment + junction.
                        activeStudents = studentRepository.findEnrolledInZone(partnerId).stream()
                                        .filter(this::isActiveStudent)
                                        .count();
                        activeTeachers = teacherZoneAssignmentRepository
                                        .countByZoneIdAndStatus(partnerId,
                                                        com.moovpark.moovparkbackend.models.enums.AssignmentStatus.ACTIVE);
                }

                // WHY thay MoovPass metrics bang monthly revenue (Invoice CONFIRMED):
                //   Partner khong tao MoovPass → cac so MoovPass-related luon 0 → misleading.
                //   Revenue thuc su cua partner den tu Invoice xac nhan (hoc phi).
                //
                // WHY monthly* dung poolIds: invoice/event tao boi zone luu partnerId=zone.id.
                //   Root staff (academic) can thay tong doanh thu thang cua toan complex
                //   (root + zones), khong chi rieng phan root truc tiep.
                LocalDateTime monthStart = LocalDate.now().withDayOfMonth(1).atStartOfDay();
                LocalDateTime monthEnd = LocalDateTime.now();
                List<Invoice> monthlyInvoices = invoiceRepository.findConfirmedInRange(
                                poolIds, InvoiceStatus.CONFIRMED, monthStart, monthEnd);
                List<com.moovpark.moovparkbackend.models.EventRegistration> monthlyEvents =
                                eventRegistrationRepository.findConfirmedRevenueInRange(
                                                poolIds, monthStart, monthEnd);

                // WHY gop ca invoice + event: doanh thu thang phan anh tong tien zone thu duoc,
                //   khong tach source o KPI overview (FE muon tach co the dung /revenue page).
                BigDecimal invoiceRevenue = monthlyInvoices.stream()
                                .map(i -> i.getAmount() != null ? i.getAmount() : BigDecimal.ZERO)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal eventRevenue = monthlyEvents.stream()
                                .map(com.moovpark.moovparkbackend.models.EventRegistration::getAmount)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal monthlyRevenue = invoiceRevenue.add(eventRevenue);
                long confirmedInvoicesThisMonth = monthlyInvoices.size() + monthlyEvents.size();

                // WHY currency tu root: partner duoi Complex/Center khong tu set currency,
                //   lay tu root de hien thi nhat quan voi revenue page.
                Partner currencyRoot = resolveCurrencyRoot(partner);
                String currencyCode = currencyRoot != null
                                ? com.moovpark.moovparkbackend.utils.CurrencyResolver
                                                .fromCountry(currencyRoot.getCountry())
                                : "SGD";

                return new StatisticsResponses.PartnerDashboardData(
                                partnerId, pendingRegistrations, activeStudents, activeTeachers,
                                monthlyRevenue, confirmedInvoicesThisMonth, currencyCode);
        }

        @Override
        @Transactional(readOnly = true)
        public StatisticsResponses.StudentDistributionStats getStudentDistribution(Integer partnerId) {
                // WHY scope-aware: cung lyna voi getPartnerDashboardKpi — zone/partner-of-center
                //   khong own student pool, phai lay qua enrollment (class.partner_id = zone).
                Partner partner = partnerRepository.findById(partnerId).orElse(null);
                boolean isRoot = partner != null
                                && (partner.getType() == PartnerType.CENTER
                                                || partner.getType() == PartnerType.COMPLEX);

                List<Student> students = isRoot
                                ? studentRepository.findByRootTenantId(partnerId)
                                : studentRepository.findEnrolledInZone(partnerId);

                long totalStudents = students.size();
                long studying = students.stream().filter(this::isActiveStudent).count();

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
                // WHY filter qua set student ID da resolve o tren:
                //   Voi root → students = pool toan bo (root_tenant_id).
                //   Voi zone → students = enrolled trong zone.
                //   Filter leave request theo set HS day = scope dung cho ca 2 case,
                //   khong can re-check rootTenantId (vi se sai cho zone).
                java.util.Set<Integer> studentIds = students.stream()
                                .map(Student::getId)
                                .collect(java.util.stream.Collectors.toSet());
                long totalLeaveRequests = leaveRequestRepository.findAll().stream()
                                .filter(l -> l.getStudent() != null
                                                && studentIds.contains(l.getStudent().getId()))
                                .count();

                return new StatisticsResponses.StudentDistributionStats(
                                totalStudents, studying, reserved, leaved, graduated, totalLeaveRequests);
        }

        // ──── System Admin ────

        // ──── System Admin Dashboard v2 ────

        /**
         * Platform fee rate = 5% — single source of truth cho ca 2 method
         * getSystemOverviewStats() va getAdminDashboard().
         *
         * WHY xoa PLATFORM_FEE_PER_KEY = 0.15 cu: gia tri fixed $0.15 chi dung khi MoovPass
         *   ban $3 ($0.15 = 5%). Khi multi-currency (VND ~25k/key, SGD $3/key) thi gia tri
         *   fixed sai → phai tinh percent tu price thuc te trong CenterKeyConfig.
         *
         * WHY BigDecimal literal thay vi BigDecimal.valueOf(0.05): 0.05 (double) khong bieu
         *   dien chinh xac binary → precision loss khi nhan voi gia VND lon. new BigDecimal("0.05")
         *   exact decimal.
         */
        private static final BigDecimal PLATFORM_FEE_RATE = new BigDecimal("0.05");

        @Override
        @Transactional(readOnly = true)
        public StatisticsResponses.SystemOverviewStats getSystemOverviewStats() {
                // 1. Counts theo 3 tier domain: COMPLEX > CENTER > PARTNER
                //   WHY: SYSTEM_ADMIN dashboard phai phan anh ca 3 tier — truoc V20260519
                //   chi co Centers + Partners, an mat tier Complex.
                List<Partner> allPartners = partnerRepository.findAll();
                long totalComplexes = allPartners.stream().filter(p -> p.getType() == PartnerType.COMPLEX).count();
                long activeComplexes = allPartners.stream()
                                .filter(p -> p.getType() == PartnerType.COMPLEX && p.getStatus() == PartnerStatus.ACTIVATE)
                                .count();
                long totalCenters = allPartners.stream().filter(p -> p.getType() == PartnerType.CENTER).count();
                long activeCenters = allPartners.stream()
                                .filter(p -> p.getType() == PartnerType.CENTER && p.getStatus() == PartnerStatus.ACTIVATE)
                                .count();
                long totalPartners = allPartners.stream().filter(p -> p.getType() == PartnerType.PARTNER).count();

                long totalTeachers = teacherRepository.count();
                long totalStudents = studentRepository.count();
                long totalStaff = staffRepository.count();
                long totalKeys = keyRepository.count();

                // 2. Doanh thu nen tang all-time = tong phi 5% MoovPark thu cua cac COMPLEX,
                //    gom theo currency.
                //   WHY doi tu "5% × MoovPass keys" sang per-complex full base (V20260530):
                //     - Phi nen tang cua 1 Complex = 5% × (MoovPass + hoc phi zone + event),
                //       KHONG chi MoovPass. Truoc day chi tinh MoovPass → so per-complex o
                //       Center Revenue page (đu 3 nguon) lech han voi System Admin.
                //     - CENTER bi LOAI khoi tong phi: center mua goi subscription, khong chiu
                //       phi nen tang. Doanh thu goi cua center la stream khac, khong nam o day.
                //   WHY: VND + SGD khong duoc cong dot 1 con so → tach List<RevenueBucket>.
                List<FeeAccrual> allTimeAccruals = computeComplexFeeAccruals(
                                LocalDateTime.of(1970, 1, 1, 0, 0), LocalDateTime.now());
                Map<String, BigDecimal> revenueByCurrency = new java.util.HashMap<>();
                Map<String, Long> txCountByCurrency = new java.util.HashMap<>();
                for (FeeAccrual a : allTimeAccruals) {
                        revenueByCurrency.merge(a.currency(), a.fee(), BigDecimal::add);
                        txCountByCurrency.merge(a.currency(), 1L, Long::sum);
                }

                List<StatisticsResponses.RevenueBucket> systemRevenue = revenueByCurrency.entrySet().stream()
                                .map(e -> new StatisticsResponses.RevenueBucket(
                                                e.getKey(),
                                                e.getValue(),
                                                txCountByCurrency.getOrDefault(e.getKey(), 0L)))
                                .sorted((a, b) -> a.currencyCode().compareTo(b.currencyCode()))
                                .toList();

                return new StatisticsResponses.SystemOverviewStats(
                                totalComplexes, activeComplexes,
                                totalCenters, activeCenters, totalPartners,
                                totalTeachers, totalStudents, totalStaff,
                                totalKeys, systemRevenue);
        }

        /**
         * Build cache key (centerId + passType) -> active config.
         * WHY extract: 2 method getSystemOverviewStats + getAdminDashboard cung can.
         */
        private Map<String, CenterKeyConfig> buildActiveConfigMap() {
                return keyConfigRepository.findByEffectiveToIsNull().stream()
                                .collect(Collectors.toMap(
                                                c -> c.getCenterId() + "_" + c.getPassType(),
                                                c -> c,
                                                (existing, replacement) -> existing));
        }

        /**
         * 1 dong phi nen tang da tinh san: phi 5% MoovPark thu cua 1 COMPLEX tu 1 giao dich.
         * Dung chung cho getSystemOverviewStats (all-time) + getAdminDashboard (ranged):
         * group theo currency / complex / date tuy caller.
         *
         * @param date       ngay phat sinh (generatedAt cho key, confirmedAt cho invoice/event)
         * @param currency   currency cua Complex (resolve tu country)
         * @param complexId  id Complex chiu phi (de rank per-complex)
         * @param complexName ten Complex (cache san, tranh query lai)
         * @param fee        phan phi nen tang = base * 5%
         * @param isKey      true neu nguon la MoovPass key (de dem volume key rieng neu can)
         */
        private record FeeAccrual(
                        java.time.LocalDate date, String currency, Integer complexId,
                        String complexName, BigDecimal fee, boolean isKey) {
        }

        /**
         * Tinh phi nen tang 5% cho TUNG COMPLEX trong khoang [from, to], gop 3 nguon doanh thu:
         * MoovPass keys (cua chinh complex) + Invoice CONFIRMED (zones con) + Event CONFIRMED
         * (complex + zones). CENTER bi loai hoan toan (mua goi subscription → khong chiu phi).
         *
         * WHY tach helper (V20260530): la single source of truth cho "platform fee base" — dam bao
         *   con so per-complex o System Admin KHOP TUYET DOI voi Center Revenue page cua chinh
         *   complex do (cung 3 nguon, cung rate). Tranh drift logic giua 2 endpoint.
         *
         * WHY chi MoovPass cua chinh complex (List.of(rootId)): chi root (COMPLEX/CENTER) sinh key;
         *   key.partnerId = root.id. Zone khong tao key nen khong can quet.
         */
        private List<FeeAccrual> computeComplexFeeAccruals(LocalDateTime from, LocalDateTime to) {
                List<Partner> all = partnerRepository.findAll();
                // Map complexId -> danh sach zoneId con. Chi can cho COMPLEX nhung build chung 1 lan.
                Map<Integer, List<Integer>> zonesByParent = all.stream()
                                .filter(p -> p.getParentId() != null)
                                .collect(Collectors.groupingBy(Partner::getParentId,
                                                Collectors.mapping(Partner::getId, Collectors.toList())));
                Map<String, CenterKeyConfig> cfgMap = buildActiveConfigMap();

                List<FeeAccrual> out = new ArrayList<>();
                for (Partner complex : all) {
                        if (complex.getType() != PartnerType.COMPLEX) continue; // CENTER → mien phi
                        Integer rootId = complex.getId();
                        String cur = com.moovpark.moovparkbackend.utils.CurrencyResolver
                                        .fromCountry(complex.getCountry());
                        String name = complex.getName() != null ? complex.getName() : "Unknown";
                        List<Integer> zoneIds = zonesByParent.getOrDefault(rootId, List.of());

                        // SOURCE 1: MoovPass keys cua chinh complex
                        for (MoovPassKey k : keyRepository.findWithDetailsByPartnerIds(List.of(rootId))) {
                                if (k.getGeneratedAt().isBefore(from) || k.getGeneratedAt().isAfter(to)) continue;
                                CenterKeyConfig cfg = cfgMap.get(rootId + "_" + k.getPassType());
                                BigDecimal fee = calculateKeyRevenue(cfg, k).multiply(PLATFORM_FEE_RATE);
                                out.add(new FeeAccrual(k.getGeneratedAt().toLocalDate(), cur, rootId, name, fee, true));
                        }

                        // SOURCE 2: Invoice CONFIRMED cua cac zone con (hoc phi)
                        if (!zoneIds.isEmpty()) {
                                for (Invoice inv : invoiceRepository.findConfirmedInRange(
                                                zoneIds, InvoiceStatus.CONFIRMED, from, to)) {
                                        BigDecimal amt = inv.getAmount() != null ? inv.getAmount() : BigDecimal.ZERO;
                                        out.add(new FeeAccrual(inv.getConfirmedAt().toLocalDate(), cur, rootId, name,
                                                        amt.multiply(PLATFORM_FEE_RATE), false));
                                }
                        }

                        // SOURCE 3: Event CONFIRMED (complex co the to chuc truc tiep + zones)
                        List<Integer> poolIds = new ArrayList<>(zoneIds);
                        poolIds.add(rootId);
                        for (var reg : eventRegistrationRepository.findConfirmedRevenueInRange(poolIds, from, to)) {
                                out.add(new FeeAccrual(reg.getConfirmedAt().toLocalDate(), cur, rootId, name,
                                                reg.getAmount().multiply(PLATFORM_FEE_RATE), false));
                        }
                }
                return out;
        }

        @Override
        @Transactional(readOnly = true)
        public StatisticsResponses.AdminDashboardResponse getAdminDashboard(
                        LocalDate fromDate, LocalDate toDate) {

                LocalDateTime from = fromDate.atStartOfDay();
                LocalDateTime to = toDate.atTime(23, 59, 59);

                StatisticsResponses.SystemOverviewStats summary = getSystemOverviewStats();

                // ─────────── Platform-fee accruals (5% per COMPLEX, 3 nguon) ───────────
                // WHY dung helper chung (V20260530): daily / top / total deu lay tu cung 1
                //   tap accrual → so System Admin KHOP voi Center Revenue page cua complex.
                //   CENTER da bi loai trong helper (mua goi, khong chiu phi nen tang).
                List<FeeAccrual> accruals = computeComplexFeeAccruals(from, to);

                // keysInRange: volume MoovPass keys (all roots) — chi dung cho category chart
                //   va count tong key, KHONG dung tinh fee. Tach khoi accrual de category van
                //   phan anh full key volume (ke ca center) cho muc dich thong ke san pham.
                List<MoovPassKey> keysInRange = keyRepository.findAll().stream()
                                .filter(k -> !k.getGeneratedAt().isBefore(from) && !k.getGeneratedAt().isAfter(to))
                                .toList();

                // 1. Daily trend — group by (date, currency).
                //   WHY: 1 chart line / currency. VND + SGD khong gop chung 1 diem.
                Map<String, Map<String, long[]>> dailyCountByCur = new java.util.HashMap<>();
                Map<String, Map<String, BigDecimal>> dailyRevByCur = new java.util.HashMap<>();
                for (FeeAccrual a : accruals) {
                        String date = a.date().toString();
                        String cur = a.currency();
                        dailyCountByCur.computeIfAbsent(date, d -> new java.util.HashMap<>())
                                        .computeIfAbsent(cur, c -> new long[]{0})[0]++;
                        dailyRevByCur.computeIfAbsent(date, d -> new java.util.HashMap<>())
                                        .merge(cur, a.fee(), BigDecimal::add);
                }
                List<StatisticsResponses.DailyKeyStats> dailyTrend = new ArrayList<>();
                for (var dateEntry : dailyCountByCur.entrySet()) {
                        String date = dateEntry.getKey();
                        for (var curEntry : dateEntry.getValue().entrySet()) {
                                String cur = curEntry.getKey();
                                dailyTrend.add(new StatisticsResponses.DailyKeyStats(
                                                date,
                                                curEntry.getValue()[0],
                                                dailyRevByCur.get(date).getOrDefault(cur, BigDecimal.ZERO),
                                                cur));
                        }
                }
                dailyTrend.sort((a, b) -> {
                        int c = a.date().compareTo(b.date());
                        return c != 0 ? c : a.currencyCode().compareTo(b.currencyCode());
                });

                // 2. Category breakdown — count theo passCategory (currency-agnostic).
                Map<String, Long> catMap = keysInRange.stream()
                                .collect(Collectors.groupingBy(
                                                k -> k.getPassCategory() == 1 ? "Entry Pass" : "Class Pass",
                                                Collectors.counting()));
                List<StatisticsResponses.CategoryStats> categoryBreakdown = catMap.entrySet().stream()
                                .map(e -> new StatisticsResponses.CategoryStats(e.getKey(), e.getValue()))
                                .toList();

                // 3. Top complexes — rank theo phi nen tang per-complex (full 3 nguon).
                //   WHY group theo complexId (khong phai key.partnerId): 1 hang = 1 Complex,
                //   so KHOP voi Center Revenue page. currencyCode tach VND/SGD cho FE.
                Map<Integer, BigDecimal> complexFeeMap = new java.util.HashMap<>();
                Map<Integer, Long> complexCountMap = new java.util.HashMap<>();
                Map<Integer, String> complexCurMap = new java.util.HashMap<>();
                Map<Integer, String> complexNameMap = new java.util.HashMap<>();
                for (FeeAccrual a : accruals) {
                        complexFeeMap.merge(a.complexId(), a.fee(), BigDecimal::add);
                        complexCountMap.merge(a.complexId(), 1L, Long::sum);
                        complexCurMap.putIfAbsent(a.complexId(), a.currency());
                        complexNameMap.putIfAbsent(a.complexId(), a.complexName());
                }

                List<StatisticsResponses.TopCenterStats> topCenters = complexFeeMap.entrySet().stream()
                                .map(e -> new StatisticsResponses.TopCenterStats(
                                                e.getKey(),
                                                complexNameMap.getOrDefault(e.getKey(), "Unknown"),
                                                complexCountMap.get(e.getKey()),
                                                e.getValue(),
                                                complexCurMap.getOrDefault(e.getKey(), "SGD")))
                                .sorted((a, b) -> b.revenue().compareTo(a.revenue()))
                                .limit(10)
                                .toList();

                // 4. Total revenue in-range, bucket theo currency.
                Map<String, BigDecimal> revByCur = new java.util.HashMap<>();
                Map<String, Long> cntByCur = new java.util.HashMap<>();
                for (FeeAccrual a : accruals) {
                        revByCur.merge(a.currency(), a.fee(), BigDecimal::add);
                        cntByCur.merge(a.currency(), 1L, Long::sum);
                }
                List<StatisticsResponses.RevenueBucket> revenueInRange = revByCur.entrySet().stream()
                                .map(e -> new StatisticsResponses.RevenueBucket(
                                                e.getKey(),
                                                e.getValue(),
                                                cntByCur.getOrDefault(e.getKey(), 0L)))
                                .sorted((a, b) -> a.currencyCode().compareTo(b.currencyCode()))
                                .toList();

                return new StatisticsResponses.AdminDashboardResponse(
                                summary, dailyTrend, categoryBreakdown, topCenters,
                                (long) keysInRange.size(), revenueInRange);
        }

        @Override
        @Transactional(readOnly = true)
        public StatisticsResponses.CenterDashboardResponse getCenterDashboard(
                        Integer centerId, LocalDate fromDate, LocalDate toDate) {

                LocalDateTime from = fromDate.atStartOfDay();
                LocalDateTime to = toDate.atTime(23, 59, 59);

                Partner currentAdmin = partnerRepository.findById(centerId)
                                .orElseThrow(() -> new RuntimeException("Partner not found"));

                // WHY: see getCenterRevenueReport — currency luôn lấy từ root (Complex/Center).
                Partner currencyRoot = resolveCurrencyRoot(currentAdmin);

                boolean isRoot = currentAdmin.getType() == PartnerType.CENTER
                                || currentAdmin.getType() == PartnerType.COMPLEX;

                List<Partner> relevantPartners;
                if (isRoot) {
                        relevantPartners = new ArrayList<>(partnerRepository.findByParentId(centerId));
                        // Include root itself to track its own key generation revenue
                        relevantPartners.add(currentAdmin);
                } else {
                        relevantPartners = List.of(currentAdmin);
                }

                List<Integer> partnerIds = relevantPartners.stream().map(Partner::getId).toList();

                long totalPartners = isRoot ? relevantPartners.size() - 1 : 0;
                long activePartners = isRoot
                                ? relevantPartners.stream()
                                                .filter(p -> p.getStatus() == PartnerStatus.ACTIVATE
                                                                && p.getType() != PartnerType.CENTER
                                                                && p.getType() != PartnerType.COMPLEX)
                                                .count()
                                : 0;

                // WHY countByRootTenantIdIn (KHONG findBy...().size()): teacher/student
                // denormalize rootTenantId, partnerIds la root IDs (CENTER + sub-partner
                // roots). Truoc day load HET entity (teacher con fetch collection
                // certificates qua @EntityGraph) chi de dem → tai ngan row thua, gop phan
                // gay timeout. COUNT o DB tra ve 1 so, khong hydrate entity nao.
                long totalTeachers = partnerIds.isEmpty() ? 0 : teacherRepository.countByRootTenantIdIn(partnerIds);
                long totalStudents = partnerIds.isEmpty() ? 0 : studentRepository.countByRootTenantIdIn(partnerIds);

                List<StatisticsResponses.TopPartnerStats> topPartners = new java.util.ArrayList<>();
                BigDecimal totalRevenue = BigDecimal.ZERO;

                if (!partnerIds.isEmpty()) {

                        // WHY aggregate qua map thay vi build TopPartnerStats inline:
                        //   Dashboard revenue = MoovPass (root) + Invoice CONFIRMED (zones) +
                        //   EventRegistration CONFIRMED (root + zones). Cung 1 partner co the
                        //   nhan revenue tu nhieu source → phai cong don vao map roi build
                        //   topPartners sau cung, neu khong se tao nhieu row trung partner.
                        //   Pattern dong nhat voi getCenterRevenueReport de tranh drift logic.
                        Map<Integer, BigDecimal> partnerRevenueMap = new java.util.HashMap<>();

                        Map<Integer, String> partnerNames = relevantPartners.stream()
                                        .collect(Collectors.toMap(Partner::getId, Partner::getName));

                        Integer rootId = currencyRoot.getId();

                        // ─────────────────── SOURCE 1: MoovPass keys ───────────────────
                        // WHY giu nguyen loop het partnerIds (khong gioi han rootId nhu
                        //   getCenterRevenueReport): getCenterDashboard chi goi boi role
                        //   isChainAdmin (Center/Complex) → currentAdmin luon la root, nen
                        //   keo het keys cua chuoi van an toan. Defensive cho legacy data
                        //   neu zone tinh co keys (vd: migration cu).
                        Map<String, CenterKeyConfig> activeConfigMap = keyConfigRepository.findByEffectiveToIsNull()
                                        .stream()
                                        .collect(Collectors.toMap(
                                                        c -> c.getCenterId() + "_" + c.getPassType(),
                                                        c -> c,
                                                        (existing, replacement) -> existing));

                        // WHY findForRevenueByPartnerIds (loc ngay o SQL, KHONG @EntityGraph):
                        //   - findWithDetailsByPartnerIds fetch student/parent/classEntity +
                        //     collection scanLogs roi loc ngay app-side → cartesian join +
                        //     tai het key chuoi = timeout. calculateKeyRevenue chi can field
                        //     scalar nen query nhe nay du.
                        List<MoovPassKey> keys = keyRepository.findForRevenueByPartnerIds(partnerIds, from, to);

                        // Map id->Partner: tra cuu O(1) trong loop thay vi stream().filter()
                        //   moi key (truoc day O(keys × partners)).
                        Map<Integer, Partner> partnerById = relevantPartners.stream()
                                        .collect(Collectors.toMap(Partner::getId, sp -> sp, (a, b) -> a));

                        for (MoovPassKey k : keys) {
                                Integer pId = k.getPartnerId();
                                Partner p = partnerById.getOrDefault(pId, currentAdmin);
                                Integer cId = p.getType() == PartnerType.CENTER ? p.getId()
                                                : (p.getParentId() != null ? p.getParentId() : p.getId());

                                CenterKeyConfig config = activeConfigMap.get(cId + "_" + k.getPassType());
                                BigDecimal price = calculateKeyRevenue(config, k);

                                totalRevenue = totalRevenue.add(price);
                                partnerRevenueMap.merge(pId, price, BigDecimal::add);
                        }

                        // ─────────────────── SOURCE 2: Invoice CONFIRMED (zone tuition) ───────────────────
                        // WHY: Zone khong tao MoovPass nhung tao lop/registration → revenue chinh
                        //   cua zone den tu Invoice.amount status=CONFIRMED. Truoc day Dashboard
                        //   bo qua source nay → Complex thay so 0 cho tat ca zones (chi co MoovPass
                        //   cua root) → mau thuan voi subtitle UI "MoovPass + Zone tuition".
                        //   Filter rootId de defensive double-count (root hiem khi co invoice).
                        List<Integer> zoneIds = partnerIds.stream()
                                        .filter(pid -> !pid.equals(rootId))
                                        .toList();

                        if (!zoneIds.isEmpty()) {
                                List<Invoice> invoices = invoiceRepository.findConfirmedInRange(
                                                zoneIds, InvoiceStatus.CONFIRMED, from, to);

                                for (Invoice inv : invoices) {
                                        BigDecimal amount = inv.getAmount() != null ? inv.getAmount() : BigDecimal.ZERO;
                                        Integer pid = inv.getPartnerId();
                                        totalRevenue = totalRevenue.add(amount);
                                        partnerRevenueMap.merge(pid, amount, BigDecimal::add);
                                }
                        }

                        // ─────────────────── SOURCE 3: EventRegistration CONFIRMED ───────────────────
                        // WHY: Event paid (price > 0) cung phat sinh revenue khi admin approve.
                        //   Scope partnerIds (root + zones) vi root co the to chuc event truc tiep
                        //   o cap Complex (vd: festival toan he thong). Khop scope voi
                        //   getCenterRevenueReport SOURCE 3 de Dashboard va Report breakdown khop nhau.
                        List<com.moovpark.moovparkbackend.models.EventRegistration> eventRegs =
                                        eventRegistrationRepository.findConfirmedRevenueInRange(
                                                        partnerIds, from, to);

                        for (var reg : eventRegs) {
                                BigDecimal amount = reg.getAmount();
                                Integer pid = reg.getPartnerId();
                                totalRevenue = totalRevenue.add(amount);
                                partnerRevenueMap.merge(pid, amount, BigDecimal::add);
                        }

                        // ─────────────────── Build topPartners tu map gop ───────────────────
                        // WHY skip rootId: UI label la "Top Zones by Revenue" — chi xep hang
                        //   cac zone con, KHONG phai root. Truoc day root co MoovPass revenue
                        //   se xuat hien trong list (vd: "1. Moov Park Flagship $900") khien
                        //   user confuse vi Complex root tu lot vao bang xep hang chinh no.
                        //   Total revenue van cong full (root MoovPass + zones) cho card KPI.
                        for (Map.Entry<Integer, BigDecimal> entry : partnerRevenueMap.entrySet()) {
                                Integer pId = entry.getKey();
                                if (pId.equals(rootId)) continue;
                                BigDecimal rev = entry.getValue();
                                String name = partnerNames.getOrDefault(pId, "Unknown Partner");
                                topPartners.add(new StatisticsResponses.TopPartnerStats(pId, name, rev));
                        }

                        topPartners.sort((a, b) -> b.revenue().compareTo(a.revenue()));
                        if (topPartners.size() > 10)
                                topPartners = topPartners.subList(0, 10);
                }

                return new StatisticsResponses.CenterDashboardResponse(
                                totalPartners, activePartners, totalTeachers, totalStudents, totalRevenue, topPartners,
                                com.moovpark.moovparkbackend.utils.CurrencyResolver.fromCountry(currencyRoot.getCountry()));
        }

        @Override
        @Transactional(readOnly = true)
        public StatisticsResponses.CenterRevenueReport getCenterRevenueReport(
                        Integer centerId, LocalDate fromDate, LocalDate toDate) {

                LocalDateTime from = fromDate.atStartOfDay();
                LocalDateTime to = toDate.atTime(23, 59, 59);

                Partner currentAdmin = partnerRepository.findById(centerId)
                                .orElseThrow(() -> new RuntimeException("Partner not found"));

                // WHY: Currency MUST resolve từ root tenant (COMPLEX/CENTER) chứ không phải
                // currentAdmin trực tiếp. Zone (PARTNER có parent=COMPLEX) thường để country=null,
                // nên dùng currency của Complex parent — tránh tình trạng Complex hiển thị VND
                // nhưng zone con hiển thị $ (do fallback SGD khi country null).
                Partner currencyRoot = resolveCurrencyRoot(currentAdmin);

                // WHY: COMPLEX cũng phải include children (zones) giống CENTER — khác biệt duy nhất
                // giữa CENTER và COMPLEX là model vận hành, còn revenue aggregation logic giống nhau.
                List<Partner> relevantPartners;
                if (currentAdmin.getType() == PartnerType.CENTER
                                || currentAdmin.getType() == PartnerType.COMPLEX) {
                        relevantPartners = new ArrayList<>(partnerRepository.findByParentId(centerId));
                        relevantPartners.add(currentAdmin);
                } else {
                        relevantPartners = List.of(currentAdmin);
                }

                List<Integer> partnerIds = relevantPartners.stream().map(Partner::getId).toList();
                Integer rootId = currencyRoot.getId();

                long totalKeys = 0;
                BigDecimal totalRevenue = BigDecimal.ZERO;
                List<StatisticsResponses.DailyKeyStats> dailyTrend = new ArrayList<>();
                List<StatisticsResponses.PartnerRevenueItem> partnerBreakdown = new ArrayList<>();

                // WHY: Center revenue report = single-currency (currency cua root tenant).
                //   DailyKeyStats can currencyCode → resolve 1 lan, dung lai cho moi entry.
                final String reportCurrency = com.moovpark.moovparkbackend.utils.CurrencyResolver
                                .fromCountry(currencyRoot.getCountry());

                if (!partnerIds.isEmpty()) {

                        // Aggregation maps — gop revenue tu nhieu source (MoovPass + Invoice) vao
                        // cung dailyTrend/partnerBreakdown de UI render thong nhat.
                        Map<String, BigDecimal> dailyRevenueMap = new java.util.HashMap<>();
                        Map<String, Long> dailyKeysMap = new java.util.HashMap<>();
                        Map<Integer, BigDecimal> partnerRevenueMap = new java.util.HashMap<>();
                        Map<Integer, Long> partnerKeysMap = new java.util.HashMap<>();

                        Map<Integer, String> partnerNames = relevantPartners.stream()
                                        .collect(Collectors.toMap(Partner::getId, Partner::getName));

                        // ─────────────────── SOURCE 1: MoovPass keys (chi ROOT) ───────────────────
                        // WHY chi count keys cua root: Zone khong duoc cap quyen tao MoovPass —
                        //   chi Complex/Center moi sinh key. Neu loop het partnerIds se nham
                        //   keys cua root duoc gan vao zone (boi partnerId trong MoovPassKey
                        //   tro ve owner sinh key, ma owner luon la root).
                        //
                        // WHY thêm guard `isCallerRoot`: truoc day query luon dung rootId nen
                        //   khi Zone admin (PARTNER) goi API → van keo MoovPass cua Complex cha
                        //   vao bao cao cua zone → zone "thay het doanh thu". Zone phai chi nhin
                        //   thay invoice/event cua chinh no, KHONG dinh moovpass cua root.
                        boolean isCallerRoot = currentAdmin.getId().equals(rootId);

                        if (isCallerRoot) {
                                Map<String, CenterKeyConfig> activeConfigMap = keyConfigRepository.findByEffectiveToIsNull()
                                                .stream()
                                                .collect(Collectors.toMap(
                                                                c -> c.getCenterId() + "_" + c.getPassType(),
                                                                c -> c,
                                                                (existing, replacement) -> existing));

                                List<MoovPassKey> keys = keyRepository.findWithDetailsByPartnerIds(List.of(rootId)).stream()
                                                .filter(k -> !k.getGeneratedAt().isBefore(from)
                                                                && !k.getGeneratedAt().isAfter(to))
                                                .toList();

                                totalKeys = keys.size();

                                for (MoovPassKey k : keys) {
                                        CenterKeyConfig config = activeConfigMap.get(rootId + "_" + k.getPassType());
                                        BigDecimal price = calculateKeyRevenue(config, k);
                                        totalRevenue = totalRevenue.add(price);

                                        String dateStr = k.getGeneratedAt().toLocalDate().toString();
                                        dailyKeysMap.merge(dateStr, 1L, Long::sum);
                                        dailyRevenueMap.merge(dateStr, price, BigDecimal::add);

                                        partnerKeysMap.merge(rootId, 1L, Long::sum);
                                        partnerRevenueMap.merge(rootId, price, BigDecimal::add);
                                }
                        }

                        // ─────────────────── SOURCE 2: Invoice CONFIRMED (zones) ───────────────────
                        // WHY: Zone khong tao MoovPass nhung tao lop/registration. Revenue cua zone
                        //   = sum Invoice.amount status=CONFIRMED, theo confirmedAt window. Filter
                        //   ra rootId de tranh double-count neu root tinh co invoice rieng (kich ban
                        //   hiem, nhung defensive).
                        List<Integer> zoneIds = partnerIds.stream()
                                        .filter(pid -> !pid.equals(rootId))
                                        .toList();

                        if (!zoneIds.isEmpty()) {
                                List<Invoice> invoices = invoiceRepository.findConfirmedInRange(
                                                zoneIds, InvoiceStatus.CONFIRMED, from, to);

                                for (Invoice inv : invoices) {
                                        BigDecimal amount = inv.getAmount() != null ? inv.getAmount() : BigDecimal.ZERO;
                                        Integer pid = inv.getPartnerId();
                                        totalRevenue = totalRevenue.add(amount);

                                        // WHY confirmedAt cho bucket date: phai khop voi window query.
                                        //   Neu dung createdAt thi keo theo invoice pending tu thang truoc
                                        //   moi confirm trong range → date bucket lech.
                                        String dateStr = inv.getConfirmedAt().toLocalDate().toString();
                                        dailyKeysMap.merge(dateStr, 1L, Long::sum); // count invoice nhu 1 "transaction"
                                        dailyRevenueMap.merge(dateStr, amount, BigDecimal::add);

                                        partnerKeysMap.merge(pid, 1L, Long::sum);
                                        partnerRevenueMap.merge(pid, amount, BigDecimal::add);
                                }
                        }

                        // ─────────────────── SOURCE 3: EventRegistration CONFIRMED ───────────────────
                        // WHY: Event paid (price > 0) tao revenue khi admin approve registration.
                        //   Scope = partnerIds (root co the to chuc event truc tiep + zones).
                        //   Aggregate cung partnerKeysMap/partnerRevenueMap → 1 zone gop ca invoice
                        //   + event vao 1 row breakdown (don gian UI, sourceType="INVOICE" generic
                        //   nghia "zone earnings" — chua tach rieng vi UX over-engineering).
                        if (!partnerIds.isEmpty()) {
                                List<com.moovpark.moovparkbackend.models.EventRegistration> eventRegs =
                                                eventRegistrationRepository.findConfirmedRevenueInRange(
                                                                partnerIds, from, to);

                                for (var reg : eventRegs) {
                                        BigDecimal amount = reg.getAmount();
                                        Integer pid = reg.getPartnerId();
                                        totalRevenue = totalRevenue.add(amount);

                                        String dateStr = reg.getConfirmedAt().toLocalDate().toString();
                                        dailyKeysMap.merge(dateStr, 1L, Long::sum);
                                        dailyRevenueMap.merge(dateStr, amount, BigDecimal::add);

                                        partnerKeysMap.merge(pid, 1L, Long::sum);
                                        partnerRevenueMap.merge(pid, amount, BigDecimal::add);
                                }
                        }

                        // ─────────────────── Build response ───────────────────
                        for (String dateStr : dailyKeysMap.keySet()) {
                                dailyTrend.add(new StatisticsResponses.DailyKeyStats(
                                                dateStr, dailyKeysMap.get(dateStr),
                                                dailyRevenueMap.get(dateStr), reportCurrency));
                        }
                        dailyTrend.sort((a, b) -> a.date().compareTo(b.date()));

                        for (Integer pId : partnerKeysMap.keySet()) {
                                long count = partnerKeysMap.get(pId);
                                BigDecimal rev = partnerRevenueMap.get(pId);

                                double pct = 0;
                                if (totalRevenue.compareTo(BigDecimal.ZERO) > 0) {
                                        pct = rev.doubleValue() / totalRevenue.doubleValue() * 100.0;
                                }

                                String sourceType = pId.equals(rootId) ? "MOOVPASS" : "INVOICE";
                                partnerBreakdown.add(new StatisticsResponses.PartnerRevenueItem(
                                                pId, partnerNames.getOrDefault(pId, "Unknown"), count, rev,
                                                Math.round(pct * 100.0) / 100.0, sourceType));
                        }

                        partnerBreakdown.sort((a, b) -> b.revenue().compareTo(a.revenue()));
                }

                // ─────────────────── Platform fee (5%) — CHI cho COMPLEX ───────────────────
                // WHY dua fee ve BE (truoc day FE hardcode 0.05): chi COMPLEX chiu phi nen
                //   tang voi MoovPark. CENTER mua goi subscription → mien phi nen tang. ZONE
                //   (caller = PARTNER con) giu 100% hoc phi → fee=0, phi do Complex cha gach
                //   o cap tong. Quyet dinh "ai chiu phi" la business rule → thuoc service layer,
                //   khong leak xuong UI. Rate doi sau nay chi sua 1 cho (PLATFORM_FEE_RATE).
                String scope = switch (currentAdmin.getType()) {
                        case COMPLEX -> "COMPLEX";
                        case CENTER -> "CENTER";
                        default -> "ZONE";
                };
                BigDecimal feeRate = currentAdmin.getType() == PartnerType.COMPLEX
                                ? PLATFORM_FEE_RATE
                                : BigDecimal.ZERO;
                BigDecimal platformFee = totalRevenue.multiply(feeRate)
                                .setScale(2, java.math.RoundingMode.HALF_UP);
                BigDecimal netRevenue = totalRevenue.subtract(platformFee);

                return new StatisticsResponses.CenterRevenueReport(
                                totalRevenue, totalKeys, dailyTrend, partnerBreakdown, reportCurrency,
                                scope, feeRate, platformFee, netRevenue);
        }

        /**
         * Check student status la "active/studying" (case-insensitive, ho tro nhieu format).
         *
         * WHY tach helper?
         *   → Student.status hien luu string thay vi enum, va he thong co legacy data
         *     voi nhieu pattern khac nhau ("Currently studying", "CURRENTLY_STUDYING",
         *     "STUDYING", "active"). Tap trung filter o 1 cho de:
         *     1. Tranh duplicate logic giua getPartnerDashboardKpi vs getStudentDistribution.
         *     2. Khi migrate status sang enum, chi sua 1 cho.
         */
        private boolean isActiveStudent(Student s) {
                String status = s.getStatus();
                if (status == null) return false;
                return status.equalsIgnoreCase("Currently studying")
                                || status.equalsIgnoreCase("CURRENTLY_STUDYING")
                                || status.equalsIgnoreCase("STUDYING")
                                || status.equalsIgnoreCase("active");
        }

        /**
         * Climb hierarchy lên root (COMPLEX/CENTER) để xác định owner thực sự của currency.
         *
         * WHY tách helper?
         *   → Zone (PARTNER có parent=COMPLEX) không tự sở hữu currency — currency là thuộc tính
         *     của brand/operation, tức là Complex/Center cha. Logic này dùng nhiều chỗ
         *     (getCenterDashboard, getCenterRevenueReport) nên extract để DRY.
         *
         * WHY không loop vô hạn?
         *   → Phân cấp Partner chỉ 2 level: Root (CENTER/COMPLEX) → Child (PARTNER/MOOVPASS).
         *     Chỉ cần 1 bước climb tối đa; guard bằng null check vẫn an toàn nếu DB orphan.
         */
        private Partner resolveCurrencyRoot(Partner who) {
                if (who == null) return null;
                if (who.getType() == PartnerType.CENTER || who.getType() == PartnerType.COMPLEX) {
                        return who;
                }
                if (who.getParentId() != null) {
                        return partnerRepository.findById(who.getParentId()).orElse(who);
                }
                return who;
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
