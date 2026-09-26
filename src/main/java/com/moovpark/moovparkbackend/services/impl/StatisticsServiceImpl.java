package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.RevenueResponses;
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
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.StatisticsService;
import com.moovpark.moovparkbackend.services.royalty.PlatformFeeCalculator;
import com.moovpark.moovparkbackend.services.royalty.PlatformFeeCalculator.FeeAccrual;
import com.moovpark.moovparkbackend.services.royalty.RoyaltyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
        private final RoyaltyService royaltyService;
        private final PlatformFeeCalculator platformFeeCalculator;
        private final StaffRepository staffRepository;
        private final MoovPassKeyRepository keyRepository;
        private final CenterKeyConfigRepository keyConfigRepository;
        private final TeacherZoneAssignmentRepository teacherZoneAssignmentRepository;
        private final EventRegistrationRepository eventRegistrationRepository;
        private final RevenueLedgerService revenueLedgerService;

        /**
         * Thống kê theo học sinh (điểm danh / đơn nghỉ / hoá đơn).
         *
         * <p>WHY viết lại 2026-07-30: bản cũ chạy trong {@code students.stream().map}
         * và gọi repository BÊN TRONG vòng lặp — mỗi học sinh 4 round-trip
         * ({@code countByStudentIdGroupByStatus}, {@code findByStudentId} hai lần,
         * cộng một {@code findByRegistrationRequestId} cho từng đơn). 500 học sinh
         * ≈ 2000+ query. Giờ là 4 query cố định bất kể bao nhiêu học sinh: gom id
         * trước, aggregate theo lô, rồi ghép trong bộ nhớ.</p>
         */
        @Override
        @Transactional(readOnly = true)
        public StudentStatsResult getStudentRegistrationStats(Integer partnerId) {
                List<Student> students = studentRepository.findWithDetailsByRootTenantId(partnerId);
                if (students.isEmpty()) {
                        return new StudentStatsResult(List.of(), 0);
                }

                List<Integer> studentIds = students.stream().map(Student::getId).toList();

                // ── Query 1: điểm danh theo (học sinh, trạng thái) ──
                Map<Integer, Map<AttendanceStatus, Long>> attendanceByStudent = new HashMap<>();
                attendanceRepository.aggregateByStudentIds(studentIds).forEach(row -> attendanceByStudent
                                .computeIfAbsent(row.getStudentId(), k -> new EnumMap<>(AttendanceStatus.class))
                                .put(row.getStatus(), row.getTotal()));

                // ── Query 2: đơn nghỉ theo học sinh ──
                Map<Integer, Long> leaveByStudent = leaveRequestRepository.countByStudentIdIn(studentIds)
                                .stream()
                                .collect(Collectors.toMap(
                                                LeaveRequestRepository.StudentCount::getStudentId,
                                                LeaveRequestRepository.StudentCount::getTotal));

                // ── Query 3: đơn đăng ký theo học sinh (chỉ 2 cột id) ──
                var registrations = registrationRepository.findIdsByStudentIdIn(studentIds);
                Map<Integer, Long> registrationCountByStudent = registrations.stream()
                                .collect(Collectors.groupingBy(
                                                RegistrationRequestRepository.RegistrationOfStudent::getStudentId,
                                                Collectors.counting()));
                // Map ngược đơn → học sinh, để quy hoá đơn về đúng học sinh ở Query 4.
                Map<Integer, Integer> studentByRegistration = registrations.stream()
                                .collect(Collectors.toMap(
                                                RegistrationRequestRepository.RegistrationOfStudent::getRegistrationId,
                                                RegistrationRequestRepository.RegistrationOfStudent::getStudentId,
                                                (a, b) -> a));

                // ── Query 4: hoá đơn ──
                // WHY qua registration: Invoice KHÔNG trỏ trực tiếp tới student, chỉ có
                //   registrationRequestId. Guard rỗng vì `IN ()` là SQL không hợp lệ.
                Map<Integer, Long> invoiceCountByStudent = new HashMap<>();
                if (!studentByRegistration.isEmpty()) {
                        invoiceRepository.findByRegistrationRequestIdIn(List.copyOf(studentByRegistration.keySet()))
                                        .forEach(inv -> {
                                                Integer sid = studentByRegistration.get(inv.getRegistrationRequestId());
                                                if (sid != null) {
                                                        invoiceCountByStudent.merge(sid, 1L, Long::sum);
                                                }
                                        });
                }

                List<StudentRegistrationStats> stats = students.stream().map(student -> {
                        Integer sid = student.getId();
                        Map<AttendanceStatus, Long> counts = attendanceByStudent
                                        .getOrDefault(sid, Map.of());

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
                                        registrationCountByStudent.getOrDefault(sid, 0L),
                                        counts.getOrDefault(AttendanceStatus.PRESENT, 0L),
                                        counts.getOrDefault(AttendanceStatus.ABSENT, 0L),
                                        counts.getOrDefault(AttendanceStatus.LATE, 0L),
                                        leaveByStudent.getOrDefault(sid, 0L),
                                        invoiceCountByStudent.getOrDefault(sid, 0L));
                }).toList();

                return new StudentStatsResult(stats, stats.size());
        }

        /**
         * Thống kê check-in giáo viên theo khoảng ngày.
         *
         * <p>WHY viết lại 2026-07-30: bản cũ gọi
         * {@code findByTeacherIdAndDateBetween} HAI LẦN cho mỗi giáo viên, rồi
         * {@code existsByScheduleId} cho TỪNG buổi → N×M query. Giờ là 2 query cố
         * định.</p>
         *
         * <p>Đồng thời trả thêm {@code avgMinutesLate}: trước đây chỉ biết giáo viên
         * CÓ check-in hay không, không biết muộn bao lâu — mà đúng giờ mới là thứ
         * trung tâm muốn quản.</p>
         */
        @Override
        @Transactional(readOnly = true)
        public TeacherStatsResult getTeacherMonthlyStats(Integer partnerId, LocalDate fromDate, LocalDate toDate) {
                List<Teacher> teachers = teacherRepository.findByRootTenantId(partnerId);
                if (teachers.isEmpty()) {
                        return new TeacherStatsResult(List.of(), 0);
                }

                List<Integer> teacherIds = teachers.stream().map(Teacher::getId).toList();

                // ── Query 1: số buổi được phân công ──
                Map<Integer, Long> scheduledByTeacher = scheduleRepository
                                .countByTeacherIdsInRange(teacherIds, fromDate, toDate)
                                .stream()
                                .collect(Collectors.toMap(
                                                ClassScheduleRepository.TeacherScheduleCount::getTeacherId,
                                                ClassScheduleRepository.TeacherScheduleCount::getTotal));

                // ── Query 2: các lần check-in ──
                // WHY distinct scheduleId: check_ins đáng lẽ 1 bản ghi / buổi
                //   (teacherCheckIn idempotent) nhưng không có unique constraint ở DB,
                //   nên đếm thô có thể vượt cả số buổi được phân công → tỉ lệ >100%.
                Map<Integer, Set<Integer>> checkedSchedulesByTeacher = new HashMap<>();
                Map<Integer, List<Long>> latenessByTeacher = new HashMap<>();

                for (var row : checkInRepository.findRowsByTeacherIdsInRange(teacherIds, fromDate, toDate)) {
                        checkedSchedulesByTeacher
                                        .computeIfAbsent(row.getTeacherId(), k -> new HashSet<>())
                                        .add(row.getScheduleId());

                        Long late = minutesLate(row);
                        if (late != null) {
                                latenessByTeacher
                                                .computeIfAbsent(row.getTeacherId(), k -> new ArrayList<>())
                                                .add(late);
                        }
                }

                List<TeacherMonthlyStats> stats = teachers.stream().map(teacher -> {
                        Integer tid = teacher.getId();
                        long scheduledSessions = scheduledByTeacher.getOrDefault(tid, 0L);
                        long checkedIn = checkedSchedulesByTeacher
                                        .getOrDefault(tid, Set.of()).size();

                        double rate = scheduledSessions > 0
                                        ? (double) checkedIn / scheduledSessions * 100.0
                                        : 0.0;

                        List<Long> lateness = latenessByTeacher.getOrDefault(tid, List.of());
                        double avgLate = lateness.isEmpty()
                                        ? 0.0
                                        : lateness.stream().mapToLong(Long::longValue).average().orElse(0.0);

                        return new TeacherMonthlyStats(
                                        tid, teacher.getFullName(),
                                        scheduledSessions, checkedIn,
                                        Math.round(rate * 100.0) / 100.0,
                                        Math.round(avgLate * 100.0) / 100.0);
                }).toList();

                return new TeacherStatsResult(stats, stats.size());
        }

        /**
         * Số phút check-in muộn so với giờ bắt đầu buổi học; null nếu thiếu dữ liệu.
         *
         * <p>WHY kẹp sàn 0: check-in sớm không phải "muộn âm" — gộp số âm vào trung
         * bình sẽ che mất người thường xuyên muộn.</p>
         */
        private Long minutesLate(com.moovpark.moovparkbackend.repositories.CheckInRepository.TeacherCheckInRow row) {
                if (row.getCheckInTime() == null || row.getSessionDate() == null || row.getStartTime() == null) {
                        return null;
                }
                LocalDateTime scheduledStart = LocalDateTime.of(row.getSessionDate(), row.getStartTime());
                long minutes = java.time.Duration.between(scheduledStart, row.getCheckInTime()).toMinutes();
                return Math.max(0L, minutes);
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
                        // Zone/partner-of-center: scope = HS "nhà" (branch_id=zone) + "khách"
                        //   (đang enroll lớp zone). WHY findInZoneScope thay vì findEnrolledInZone:
                        //   findEnrolledInZone CHỈ đếm HS đã ghi danh lớp → HS "nhà" zone tạo nhưng
                        //   CHƯA đăng ký lớp nào bị bỏ sót (KPI lệch, khớp /admin/students dùng
                        //   findInZoneScope). Branch delegation P5.
                        activeStudents = studentRepository.findInZoneScope(partnerId).stream()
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
                java.util.Set<Integer> invoicedEventRegistrationIds = monthlyInvoices.stream()
                                .map(Invoice::getEventRegistrationId).filter(java.util.Objects::nonNull)
                                .collect(Collectors.toSet());
                List<com.moovpark.moovparkbackend.models.EventRegistration> monthlyEvents =
                                eventRegistrationRepository.findConfirmedRevenueInRange(
                                                poolIds, monthStart, monthEnd).stream()
                                                .filter(reg -> !invoicedEventRegistrationIds.contains(reg.getId()))
                                                .toList();

                // WHY gop ca invoice + event: doanh thu thang phan anh tong tien zone thu duoc,
                //   khong tach source o KPI overview (FE muon tach co the dung /revenue page).
                //   Duyet dang ky su kien da tao Invoice → chi con dang ky cu (truoc khi co
                //   Invoice) moi cong tu EventRegistration, nhu trang /revenue.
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

                // Zone: HS "nhà" + "khách" (findInZoneScope) — KHÔNG chỉ HS đã enroll, để
                //   phân bố khớp tổng HS thực của zone (xem getPartnerDashboardKpi). P5.
                List<Student> students = isRoot
                                ? studentRepository.findByRootTenantId(partnerId)
                                : studentRepository.findInZoneScope(partnerId);

                long totalStudents = students.size();
                long studying = students.stream().filter(this::isActiveStudent).count();

                // WHY match qua StudentStatus constant (KHÔNG hardcode chuỗi):
                //   trạng thái thực trong DB là "No longer studying"/"Temporarily suspended"/
                //   "Finish" (xem StudentStatus). Bản cũ filter "Dropped out"/"DROPPED_OUT"
                //   → không status nào khớp → leaved luôn = 0 dù có HS đã nghỉ.
                //   equalsIgnoreCase(constant) + biến thể ENUM_STYLE để an toàn với data cũ.
                long reserved = students.stream()
                                .filter(s -> matchesStatus(s, StudentStatus.TEMPORARILY_SUSPENDED,
                                                "TEMPORARILY_SUSPENDED"))
                                .count();

                long leaved = students.stream()
                                .filter(s -> matchesStatus(s, StudentStatus.NO_LONGER_STUDYING,
                                                "NO_LONGER_STUDYING"))
                                .count();

                long graduated = students.stream()
                                .filter(s -> matchesStatus(s, StudentStatus.FINISH, "FINISH"))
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
         * Platform fee rate — doc tu RoyaltyService.resolveFeeRate (nguon chan ly duy
         * nhat, admin sua qua /admin/system/royalty), fallback 5% neu chua co rule nao.
         *
         * WHY doi tu hang so hardcode PLATFORM_FEE_RATE=0.05 sang goi RoyaltyService?
         * -> Truoc day day + RevenueLedgerServiceImpl hardcode DOC LAP cung 0.05, admin
         *    doi % o /admin/system/royalty se lam 2 dashboard lech nhau. Dung chung 1
         *    nguon voi RevenueLedgerServiceImpl.resolvePlatformFeeRate.
         *
         * @param partnerId COMPLEX/CENTER Hyper dang tinh fee — cho phep override rieng.
         * resolveFeeRate tra ve PERCENT (vd 5.00) — chia 100 ve FRACTION de nhan truc tiep.
         */
        private BigDecimal resolvePlatformFeeRate(Integer partnerId) {
                return royaltyService.resolveFeeRate(partnerId, LocalDateTime.now())
                                .divide(BigDecimal.valueOf(100), 6, java.math.RoundingMode.HALF_UP);
        }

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

        // FeeAccrual + logic tinh phi da chuyen sang PlatformFeeCalculator (nguon
        // chan ly duy nhat, dung chung voi AdminRevenueService). Xem import o dau file.

        /**
         * Delegate sang PlatformFeeCalculator — xem javadoc ben do de biet 3 nguon
         * doanh thu chiu phi va quy tac "ai chiu phi".
         *
         * WHY chuyen logic ra ngoai (2026-07-28): truoc day day + RevenueLedgerServiceImpl
         *   chep doc lap cung 1 cong thuc. Khi doi 5% hardcode sang % dong doc tu
         *   platform_fee_rules, chi 1 noi duoc sua → 2 dashboard bao 2 so khac nhau.
         *   Giu wrapper mong nay de than 2 method ben duoi khong phai doi.
         */
        private List<FeeAccrual> computeComplexFeeAccruals(LocalDateTime from, LocalDateTime to) {
                return platformFeeCalculator.computeAll(from, to);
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

                // ─────────────────── REVENUE: dùng REVENUE LEDGER (audit-grade) ───────────────────
                // WHY KHÔNG tự cộng Invoice + MoovPassKey + Event như trước:
                //   Registration có bundled MoovPass sinh CẢ Invoice (học phí đã gồm pass)
                //   LẪN MoovPassKey → cộng tay 2 nguồn này = ĐẾM PASS 2 LẦN → totalRevenue
                //   phồng ~2x (vd 8.48M → 16.93M). Ledger đã khử trùng: 1 registration =
                //   1 REGISTRATION_FEE entry, pass bundled KHÔNG tạo entry riêng. Đây cũng
                //   chính là nguồn trang /revenue + RevenueLedgerWidget dùng → 3 view khớp số.
                //   getSummaryForPartner(centerId) tự climb root → gộp doanh thu root + zones.
                var revSummary = revenueLedgerService.getSummaryForPartner(centerId, fromDate, toDate);
                BigDecimal totalRevenue = revSummary.grossTotal() != null
                                ? revSummary.grossTotal()
                                : BigDecimal.ZERO;

                // Top zones theo revenue — lọc bỏ root (UI: "Top Zones/Partners by Revenue").
                //   Ledger partnerBreakdown đã gồm cả root (isRoot=true) lẫn zones con.
                List<StatisticsResponses.TopPartnerStats> topPartners =
                                (revSummary.partnerBreakdown() == null ? List.<RevenueResponses.PartnerBreakdown>of()
                                                : revSummary.partnerBreakdown())
                                .stream()
                                .filter(b -> !b.isRoot())
                                .sorted((a, b) -> b.revenue().compareTo(a.revenue()))
                                .limit(10)
                                .map(b -> new StatisticsResponses.TopPartnerStats(
                                                b.partnerId(), b.partnerName(), b.revenue()))
                                .toList();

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

                        List<Invoice> confirmedInvoices = invoiceRepository.findConfirmedInRange(
                                        partnerIds, InvoiceStatus.CONFIRMED, from, to);
                        java.util.Set<Integer> invoicedGuestOrderIds = confirmedInvoices.stream()
                                        .map(Invoice::getGuestOrderId).filter(java.util.Objects::nonNull)
                                        .collect(java.util.stream.Collectors.toSet());
                        java.util.Set<Integer> invoicedEventRegistrationIds = confirmedInvoices.stream()
                                        .map(Invoice::getEventRegistrationId).filter(java.util.Objects::nonNull)
                                        .collect(java.util.stream.Collectors.toSet());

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
                                                .filter(k -> k.getGuestOrderId() == null
                                                                || !invoicedGuestOrderIds.contains(k.getGuestOrderId()))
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
                        if (!partnerIds.isEmpty()) {
                                List<Invoice> invoices = confirmedInvoices.stream()
                                                .filter(inv -> inv.getGuestOrderId() != null
                                                                || inv.getEventRegistrationId() != null
                                                                || !rootId.equals(inv.getPartnerId()))
                                                .toList();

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
                        // ─────────────────── Build response ───────────────────
                        // Legacy event confirmations predate sale invoices. Keep them as a
                        // fallback; new confirmations are already counted by invoice above.
                        if (!partnerIds.isEmpty()) {
                                List<com.moovpark.moovparkbackend.models.EventRegistration> eventRegs =
                                                eventRegistrationRepository.findConfirmedRevenueInRange(
                                                                partnerIds, from, to).stream()
                                                                .filter(reg -> !invoicedEventRegistrationIds.contains(reg.getId()))
                                                                .toList();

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

                // ─────────────── Platform fee (5%) — COMPLEX + CENTER Hyper License ───────────────
                // WHY dua fee ve BE (truoc day FE hardcode 0.05): COMPLEX chiu phi nen tang
                //   voi MoovPark. CENTER mua goi subscription thuong (Trial/Pro/Plus) → mien
                //   phi nen tang. NHUNG CENTER goi Hyper License = full quyen ngang COMPLEX →
                //   cung gach 5%. ZONE (caller = PARTNER con) giu 100% hoc phi → fee=0, phi do
                //   Complex cha gach o cap tong. Quyet dinh "ai chiu phi" la business rule →
                //   thuoc service layer, khong leak xuong UI. Rate doi sau chi sua 1 cho
                //   (PLATFORM_FEE_RATE). Khop RevenueLedgerServiceImpl.getSummary.
                String scope = switch (currentAdmin.getType()) {
                        case COMPLEX -> "COMPLEX";
                        case CENTER -> "CENTER";
                        default -> "ZONE";
                };
                boolean isHyperLicenseCenter = currentAdmin.getType() == PartnerType.CENTER
                                && PlanType.fromDisplayName(currentAdmin.getPlanName()) == PlanType.HYPER_LICENSE;
                BigDecimal feeRate = (currentAdmin.getType() == PartnerType.COMPLEX || isHyperLicenseCenter)
                                ? resolvePlatformFeeRate(currentAdmin.getId())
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
        /**
         * Khớp status HS với 1 canonical value ("No longer studying") + biến thể ENUM_STYLE
         * ("NO_LONGER_STUDYING") cho data cũ. Gom về 1 chỗ để 4 hàm phân bổ dùng chung,
         * tránh lặp lại pattern `!= null && (equalsIgnoreCase || equalsIgnoreCase)` dễ sai
         * độ ưu tiên toán tử như bản cũ.
         */
        private boolean matchesStatus(Student s, String canonical, String enumStyle) {
                String status = s.getStatus();
                return status != null
                                && (status.equalsIgnoreCase(canonical) || status.equalsIgnoreCase(enumStyle));
        }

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

        /**
         * Delegate — cong thuc gia key nam o PlatformFeeCalculator de trang
         * /admin/system/revenue va cac dashboard o day khong the tinh lech nhau.
         */
        private BigDecimal calculateKeyRevenue(CenterKeyConfig config, MoovPassKey key) {
                return platformFeeCalculator.calculateKeyRevenue(config, key);
        }
}
