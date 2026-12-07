package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.MoovPassResponses;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.MoovPassScanLog;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.enums.AttendanceSource;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.models.enums.MoovPassSource;
import com.moovpark.moovparkbackend.models.enums.TrialBookingStatus;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.SendNotificationRequest;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.MoovPassService;
import com.moovpark.moovparkbackend.utils.TimeZoneResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class MoovPassServiceImpl implements MoovPassService {

    private final MoovPassKeyRepository moovPassKeyRepository;
    private final StudentRepository studentRepository;
    private final MoovPassScanLogRepository scanLogRepository;
    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;
    private final ClassRepository classRepository;
    private final ClassScheduleRepository classScheduleRepository;
    private final AttendanceRepository attendanceRepository;
    private final NotificationService notificationService;
    private final DelegationGuard delegationGuard;
    private final CallerContextService callerContextService;
    private final com.moovpark.moovparkbackend.services.SessionLedgerService sessionLedgerService;
    private final TrialBookingRepository trialBookingRepository;

    private static final int PASS_TYPE_ENTRY = 1;
    private static final int PASS_TYPE_CLASS = 2;

    /**
     * UAT 8.1.7: hết lượt phải bị chặn ở cổng. Cơ chế ghi nợ (debt allowance) chỉ bật khi
     * trung tâm chủ động cấu hình; mặc định tắt để "remaining = 0" luôn bị từ chối.
     */
    @org.springframework.beans.factory.annotation.Value("${app.moovpass.debt-allowance-enabled:false}")
    private boolean debtAllowanceEnabled;

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public MoovPassResponses.CheckInResult checkIn(String keyCode, Integer staffId, Integer classId) {

        Staff staff = staffRepository.findById(staffId)
                .filter(Staff::isActive)
                .orElseThrow(() -> new IllegalArgumentException("UNAUTHORIZED"));

        // WHY: Triệt tiêu CenterId, quy về PartnerId làm Aggregate Root duy nhất.
        Integer effectivePartnerId = staff.getPartnerId();
        if (effectivePartnerId == null) {
            return failure("Staff is not assigned to any partner.");
        }

        MoovPassKey key = moovPassKeyRepository.findByKeyCode(keyCode.trim())
                .orElse(null);
        if (key == null) {
            return failure("Pass not found.");
        }

        // WHY chặn ở đây (trước switch) mà không ở từng handler: revoke là trạng thái
        // terminal do trung tâm chủ động (huỷ đơn / học viên nghỉ). Trước đây không handler
        // nào kiểm revokedAt nên thẻ đã thu hồi vẫn quét vào được và vẫn trừ buổi + điểm danh.
        if (key.isRevoked()) {
            return failure("This pass has been cancelled.");
        }

        // WHY resolve zone tu partner cua staff: "ngay quet" (scannedDate) phai
        // theo mui gio noi quet — VN/TH (+7), SG/MY/CN (+8)... Tinh sai zone se
        // ghi scannedDate lech ngay → count check-in khong nhay + unique-constraint
        // "1 quet/ngay" sai bien gioi ngay.
        ZoneId zone = resolveZoneForPartner(effectivePartnerId);

        return switch (key.getPassCategory()) {
            case PASS_TYPE_ENTRY -> handleEntryPassCheckIn(key, effectivePartnerId, staffId, zone);
            // WHY truyen classId truc tiep (khong convert null -> 0):
            //   classId == null co nghia "All Classes" — staff khong restrict class.
            //   Truoc day convert null -> 0 lam check `pass.classId.equals(0)` reject
            //   tat ca pass thuc -> Session Pass khong scan duoc voi "All Classes".
            //   Giu null va xu ly ben trong handleClassPassCheckIn (null = skip check).
            case PASS_TYPE_CLASS -> handleClassPassCheckIn(key, effectivePartnerId, classId, staffId, zone);
            default -> failure("Unsupported pass category.");
        };
    }

    /**
     * Lookup pass info — read-only, KHONG side effect.
     * <p>
     * <b>WHY readOnly transaction:</b> Hint Hibernate skip dirty-check/flush
     * -> dam bao tuyet doi khong sua state du co bug do gan setter ngam.
     * <p>
     * <b>WHY tach hoan toan khoi checkIn():</b>
     *   - checkIn la write operation (giam session, set firstScanAt, ghi scanLog)
     *     -> @Transactional khong readOnly.
     *   - lookup la read-only — neu nhap chung thi staff goi nham lookup ma sua
     *     state (vd vo tinh decrement session) -> data corruption.
     *   - Tach 2 method 2 transaction = invariant ro rang.
     */
    @Override
    @Transactional(readOnly = true)
    public MoovPassResponses.MoovPassLookupResponse lookupByKeyCode(String keyCode, Integer staffId) {
        if (keyCode == null || keyCode.isBlank()) {
            return lookupFailure("Key code is required.");
        }

        Staff staff = staffRepository.findById(staffId)
                .filter(Staff::isActive)
                .orElse(null);
        if (staff == null || staff.getPartnerId() == null) {
            return lookupFailure("Staff not authorized.");
        }

        MoovPassKey key = moovPassKeyRepository.findByKeyCode(keyCode.trim()).orElse(null);
        if (key == null) {
            return lookupFailure("Pass not found.");
        }

        // Tenant scope check — re-use authorization logic cua check-in.
        if (!isAuthorized(key.getPartnerId(), staff.getPartnerId())) {
            return lookupFailure("This pass does not belong to your tenant.");
        }

        // Lan scan gan nhat — co the null neu pass chua tung quet.
        var lastScan = scanLogRepository
                .findFirstByMoovPassKeyIdOrderByCreatedAtDesc(key.getId())
                .map(MoovPassScanLog::getCreatedAt)
                .orElse(null);

        // ─── Student info ──────────────────────────────────────────
        // WHY null-safe map: pass co the thuoc Guest (walk-in), khong gan student.
        var student = key.getStudent();
        Integer studentId = student != null ? student.getId() : null;
        String studentName = student != null ? student.getFullName()
                : key.getChildName(); // fallback free-text (Entry/Day walk-in)
        String studentGender = student != null && student.getGender() != null
                ? student.getGender().name() : null;
        String studentDob = student != null && student.getDateOfBirth() != null
                ? student.getDateOfBirth().toString() : null;

        // ─── Parent info ──────────────────────────────────────────
        // WHY uu tien parent qua relationship student.parent (eager-load qua getter):
        //   Pass standalone co the chi co studentId ma khong co parentId truc tiep.
        //   Theo chuoi student -> parent dam bao lay duoc info ke ca khi pass.parentId null.
        var parent = key.getParent() != null
                ? key.getParent()
                : (student != null ? student.getParent() : null);
        Integer parentId = parent != null ? parent.getId() : null;
        String parentName = parent != null ? parent.getFullName()
                : key.getParentNameSnapshot(); // fallback free-text (Entry/Day walk-in)
        String parentPhone = parent != null ? parent.getPhone() : null;
        String parentEmail = parent != null ? parent.getEmail() : null;

        // ─── Class info ──────────────────────────────────────────
        var clazz = key.getClassEntity();
        Integer classId = clazz != null ? clazz.getId() : null;
        String className = clazz != null ? clazz.getClassName() : null;

        // WHY: passType la primitive int (khong nullable) — switch truc tiep.
        String passTypeName = switch (key.getPassType()) {
            case 1 -> "Entry Pass";
            case 2 -> "Day Pass";
            case 3 -> "Session Pass";
            default -> "Unknown";
        };

        return new MoovPassResponses.MoovPassLookupResponse(
                true,
                "OK",
                key.getKeyCode(),
                key.computeStatus(),
                passTypeName,
                key.getTotalSessions(),
                key.getRemainingSessions(),
                key.getFirstScanAt(),
                lastScan,
                studentId, studentName, studentGender, studentDob,
                parentId, parentName, parentPhone, parentEmail,
                classId, className
        );
    }

    private MoovPassResponses.MoovPassLookupResponse lookupFailure(String message) {
        return new MoovPassResponses.MoovPassLookupResponse(
                false, message,
                null, null, null, null, null, null, null,
                null, null, null, null,
                null, null, null, null,
                null, null
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<MoovPassResponses.ClassDto> getClassesForStaff(Integer staffId) {
        Staff staff = staffRepository.findById(staffId).orElse(null);

        if (staff == null || staff.getPartnerId() == null) {
            return List.of();
        }

        // WHY: Business logic nay chi filter theo PartnerId.
        List<ClassEntity> classes = classRepository.findByPartnerId(staff.getPartnerId());

        return classes.stream()
                .map(c -> new MoovPassResponses.ClassDto(
                        c.getId(),
                        c.getClassName(),
                        c.getPartnerId()
                ))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public MoovPassResponses.TodayHistoryResponse getTodayCheckInHistory(Integer staffId) {
        Staff staff = staffRepository.findById(staffId)
                .filter(Staff::isActive)
                .orElseThrow(() -> new IllegalArgumentException("UNAUTHORIZED"));

        // WHY dem theo scannedDate (ngay LOCAL) thay vi window createdAt (UTC):
        //   createdAt luu UTC, window cu cong +7 cung → so lech 7-8h voi gio thuc
        //   tai SG/CN (+8) lan VN (+7) o ranh gioi ngay → scan dau ngay bi rot khoi
        //   "hom nay". scannedDate da la ngay local snapshot luc quet (theo zone
        //   partner) → today = LocalDate.now(zone) la chuan, robust moi market.
        ZoneId zone = resolveZoneForPartner(staff.getPartnerId());
        LocalDate today = LocalDate.now(zone);

        List<MoovPassScanLog> logs = scanLogRepository.findByStaffIdAndScannedDateRange(staffId, today, today);

        long todayCount = scanLogRepository.countByStaffIdAndScannedDate(staffId, today);
        long totalCount = scanLogRepository.countByStaffId(staffId);

        java.util.Map<Integer, String> studentNames = studentNamesOf(logs);
        List<MoovPassResponses.ScanLogDetailDto> logDtos = logs.stream().map(log -> 
            new MoovPassResponses.ScanLogDetailDto(
                    log.getMoovPassKeyId(),
                    log.getCreatedAt(),
                    log.getPartnerId(),
                    log.getStaffId(),
                    log.getPartner() != null ? log.getPartner().getName() : "Unknown Partner",
                    log.getMoovPassKey() != null ? log.getMoovPassKey().getKeyCode() : null,
                    log.getMoovPassKey() != null ? log.getMoovPassKey().getPassType() : null,
                    studentNames.get(log.getMoovPassKey() != null ? log.getMoovPassKey().getStudentId() : null)
            )
        ).collect(Collectors.toList());

        return new MoovPassResponses.TodayHistoryResponse(todayCount, totalCount, logDtos);
    }

    /** Tên học viên theo thẻ, tra một lần cho cả danh sách (TC-H-09). */
    private java.util.Map<Integer, String> studentNamesOf(List<MoovPassScanLog> logs) {
        java.util.Set<Integer> ids = logs.stream().map(l -> l.getMoovPassKey() == null ? null : l.getMoovPassKey().getStudentId())
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return java.util.Map.of();
        java.util.Map<Integer, String> names = new java.util.HashMap<>();
        studentRepository.findAllById(ids).forEach(st -> names.put(st.getId(), st.getFullName()));
        return names;
    }

    @Override
    @Transactional(readOnly = true)
    public MoovPassResponses.TodayHistoryResponse getRecentCheckInHistory(Integer staffId, int days) {
        // Auth check tái dùng pattern từ getTodayCheckInHistory — staff phải active.
        Staff staff = staffRepository.findById(staffId)
                .filter(Staff::isActive)
                .orElseThrow(() -> new IllegalArgumentException("UNAUTHORIZED"));

        // "Hôm nay" theo MÚI GIỜ của partner (SG/CN +8, VN/TH +7...) — đếm/lọc
        // theo scannedDate (ngày local snapshot) thay vì window createdAt (UTC)
        // để robust timezone. Xem getTodayCheckInHistory để biết lý do chi tiết.
        ZoneId zone = resolveZoneForPartner(staff.getPartnerId());
        LocalDate today = LocalDate.now(zone);
        // Bao gồm `days` ngày — ví dụ days=7 lấy hôm nay + 6 ngày trước.
        LocalDate fromDate = today.minusDays(days - 1L);

        List<MoovPassScanLog> logs = scanLogRepository.findByStaffIdAndScannedDateRange(staffId, fromDate, today);

        // `todayCount` vẫn đếm riêng cho hôm nay để FE badge dashboard chính xác.
        long todayCount = scanLogRepository.countByStaffIdAndScannedDate(staffId, today);
        long totalCount = scanLogRepository.countByStaffId(staffId);

        java.util.Map<Integer, String> studentNames = studentNamesOf(logs);
        List<MoovPassResponses.ScanLogDetailDto> logDtos = logs.stream().map(log ->
                new MoovPassResponses.ScanLogDetailDto(
                        log.getMoovPassKeyId(),
                        log.getCreatedAt(),
                        log.getPartnerId(),
                        log.getStaffId(),
                        log.getPartner() != null ? log.getPartner().getName() : "Unknown Partner",
                        log.getMoovPassKey() != null ? log.getMoovPassKey().getKeyCode() : null,
                        log.getMoovPassKey() != null ? log.getMoovPassKey().getPassType() : null,
                        studentNames.get(log.getMoovPassKey() != null ? log.getMoovPassKey().getStudentId() : null)
                )
        ).collect(Collectors.toList());

        return new MoovPassResponses.TodayHistoryResponse(todayCount, totalCount, logDtos);
    }

    // ──────────────── [APP] Scan Dashboard ────────────────

    @Override
    @Transactional(readOnly = true)
    public MoovPassResponses.ScanDashboardResponse getScanDashboard(
            Integer partnerId, LocalDate fromDate, LocalDate toDate, Integer staffId) {

        // WHY: Default range = 30 ngày gần nhất (đồng nhất với /api/statistics/admin/dashboard).
        // "Hôm nay" theo MÚI GIỜ partner (SG/CN +8, VN/TH +7) — không phải giờ server (UTC).
        ZoneId zone = resolveZoneForPartner(partnerId);
        if (toDate == null) toDate = LocalDate.now(zone);
        if (fromDate == null) fromDate = toDate.minusDays(30);

        // ─── 1. Scanned tickets list (limit 50 mới nhất) ───
        // LIMIT 50 ngay trong SQL (trước: nạp mọi lượt quét của khoảng rồi limit bằng Java).
        var latest50 = org.springframework.data.domain.PageRequest.of(0, 50);
        List<MoovPassScanLog> rawLogs = (staffId != null)
                ? scanLogRepository.findLatestByPartnerAndStaffAndDateRange(partnerId, staffId, fromDate, toDate, latest50)
                : scanLogRepository.findLatestByPartnerIdAndDateRange(partnerId, fromDate, toDate, latest50);

        List<MoovPassResponses.ScannedTicketDto> ticketDtos = rawLogs.stream()
                .map(log -> new MoovPassResponses.ScannedTicketDto(
                        log.getMoovPassKey() != null ? log.getMoovPassKey().getKeyCode() : "",
                        log.getMoovPassKey() != null && log.getMoovPassKey().getStudent() != null
                                ? log.getMoovPassKey().getStudent().getFullName() : "Common Pass",
                        log.getStaff() != null ? log.getStaff().getFullName() : "Unknown",
                        log.getCreatedAt() != null ? log.getCreatedAt().toString() : ""))
                .collect(Collectors.toList());

        // ─── 2. Aggregate counts ───
        long totalScanned = (staffId != null)
                ? scanLogRepository.countByPartnerAndStaffAndDateRange(partnerId, staffId, fromDate, toDate)
                : scanLogRepository.countByPartnerAndDateRange(partnerId, fromDate, toDate);

        // WHY totalTickets KHÔNG lọc theo fromDate/toDate (khác totalScanned):
        //   Vé Session/Day thường phát hành từ lâu rồi mới quét dần nhiều tuần
        //   sau. Đếm "vé phát hành trong window" (countByPartnerAndDateRange)
        //   làm totalTickets = 0 trong đa số tuần → usageRate luôn 0% dù có scan
        //   thật. Đổi sang tổng vé phát hành TOÀN THỜI GIAN của partner để tỉ lệ
        //   phản ánh đúng "bao nhiêu % kho vé đã được dùng trong kỳ này".
        long totalTickets = moovPassKeyRepository.countByPartnerId(partnerId);

        // WHY: usageRate = scans (trong window) / tổng vé (toàn thời gian) — guard divide-by-zero.
        double usageRate = totalTickets > 0
                ? (double) totalScanned / (double) totalTickets * 100.0
                : 0.0;

        // ─── 3. Daily series (fill 0 cho ngày trống để biểu đồ liên tục) ───
        List<Object[]> grouped = (staffId != null)
                ? scanLogRepository.countDistinctKeysGroupedByDayForStaff(
                        List.of(partnerId), staffId, fromDate, toDate)
                : scanLogRepository.countDistinctKeysGroupedByDay(partnerId, fromDate, toDate);

        Map<LocalDate, Long> countByDay = new HashMap<>();
        for (Object[] row : grouped) {
            countByDay.put((LocalDate) row[0], ((Number) row[1]).longValue());
        }

        DateTimeFormatter ymd = DateTimeFormatter.ISO_LOCAL_DATE;
        List<MoovPassResponses.DailyCountDto> dailyData = new ArrayList<>();
        for (LocalDate d = fromDate; !d.isAfter(toDate); d = d.plusDays(1)) {
            dailyData.add(new MoovPassResponses.DailyCountDto(
                    d.format(ymd), countByDay.getOrDefault(d, 0L)));
        }

        // ─── 4. Staff list của partner (active) ───
        List<MoovPassResponses.StaffSummaryDto> staffList = staffRepository
                .findActiveWithUserByPartnerId(partnerId).stream()
                .map(s -> new MoovPassResponses.StaffSummaryDto(
                        s.getId(), s.getFullName(), s.getPartnerId()))
                .collect(Collectors.toList());

        return new MoovPassResponses.ScanDashboardResponse(
                ticketDtos, totalScanned, totalTickets, usageRate, dailyData, staffList);
    }

    // ──────────────── [WEB ADMIN] Scan History ────────────────

    @Override
    @Transactional(readOnly = true)
    public Page<MoovPassResponses.ScanHistoryRow> getScanHistory(
            User caller, Integer partnerId, LocalDate fromDate, LocalDate toDate,
            Integer staffId, Integer passType, Pageable pageable) {

        var callerContext = callerContextService.resolve(caller);
        if (!callerContextService.ownsNode(callerContext, partnerId)) {
            throw new ForbiddenException("You do not have permission to view this tenant's scan history.");
        }

        // Delegation gate (Phase 3): WEB admin scan-history — zone con phai duoc
        //   uy quyen MANAGE_MOOVPASS. Root no-op. (Scan dashboard [APP] cho staff
        //   KHONG gate — luong van hanh khac, staff da scoped theo partnerId.)
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_MOOVPASS);

        // WHY default 7 ngày: scan log nhiều, mặc định ngắn để response gọn;
        // admin có thể widen filter chủ động. "Hôm nay" theo múi giờ partner.
        ZoneId zone = resolveZoneForPartner(partnerId);
        if (toDate == null) toDate = LocalDate.now(zone);
        if (fromDate == null) fromDate = toDate.minusDays(7);

        // Lọc theo scannedDate (ngày local) — robust timezone, đồng nhất với count.
        return scanLogRepository
                .findScanHistory(partnerId, fromDate, toDate, staffId, passType, pageable)
                .map(log -> new MoovPassResponses.ScanHistoryRow(
                        log.getId(),
                        log.getMoovPassKey() != null ? log.getMoovPassKey().getKeyCode() : null,
                        log.getMoovPassKey() != null ? log.getMoovPassKey().getPassType() : null,
                        log.getMoovPassKey() != null ? log.getMoovPassKey().getPassCategory() : null,
                        log.getMoovPassKey() != null && log.getMoovPassKey().getStudent() != null
                                ? log.getMoovPassKey().getStudent().getFullName()
                                : "Common Pass",
                        log.getMoovPassKey() != null && log.getMoovPassKey().getClassEntity() != null
                                ? log.getMoovPassKey().getClassEntity().getClassName()
                                : null,
                        log.getStaffId(),
                        log.getStaff() != null ? log.getStaff().getFullName() : "Unknown",
                        log.getPartnerId(),
                        log.getPartner() != null ? log.getPartner().getName() : null,
                        log.getCreatedAt()));
    }

    private boolean isAuthorized(Integer cardPartnerId, Integer staffPartnerId) {
        if (cardPartnerId == null || cardPartnerId.equals(staffPartnerId)) {
            return true;
        }
        // WHY: Staff chỉ tồn tại ở Complex (tenant root). Thẻ có thể thuộc Complex (entry/standalone)
        //   hoặc Zone con (bundled pass từ registration học phí — Zone giữ revenue học phí).
        //   → Complex được phép quét thẻ của các Zone con trực thuộc: card.parentId == staff.partnerId.
        return partnerRepository.findById(cardPartnerId)
                .map(c -> staffPartnerId.equals(c.getParentId()))
                .orElse(false);
    }

    /**
     * Resolve mui gio business cua 1 partner tu country code.
     *
     * <p>WHY tach helper: dung o ca write (scannedDate) lan read (today-history,
     * recent-history). Child zone ke thua country tu parent luc tao (PartnerServiceImpl)
     * → partner.country thuong da set; null → TimeZoneResolver fallback Asia/Singapore.</p>
     */
    private ZoneId resolveZoneForPartner(Integer partnerId) {
        String country = partnerId == null ? null
                : partnerRepository.findById(partnerId).map(Partner::getCountry).orElse(null);
        return TimeZoneResolver.fromCountry(country);
    }

    private MoovPassResponses.CheckInResult handleEntryPassCheckIn(MoovPassKey key, int effectivePartnerId, int staffId, ZoneId zone) {
        if (!isAuthorized(key.getPartnerId(), effectivePartnerId)) {
            return failure("This pass does not belong to this partner or its parent.");
        }

        if (key.getSource() == MoovPassSource.TRIAL_BOOKING) {
            var trial = key.getTrialBookingId() == null ? null
                    : trialBookingRepository.findByIdForUpdate(key.getTrialBookingId()).orElse(null);
            if (trial == null || trial.getStatus() != TrialBookingStatus.BOOKED) {
                return failure("This trial pass is no longer active.");
            }
            ClassSchedule schedule = classScheduleRepository.findById(trial.getClassScheduleId()).orElse(null);
            LocalDate today = LocalDate.now(zone);
            if (schedule == null || !today.equals(schedule.getDate())) {
                return failure("This trial pass is valid only on the scheduled trial date.");
            }
        }

        if (key.isTimeExpired()) {
            return failure("This entry pass has expired (30-day shelf-life reached).");
        }

        if (key.isUsageExpired()) {
            return failure("This entry pass has already been used.");
        }

        // WHY tach 2 dong ho:
        //   - `now` (+7) chi de set firstScanAt — giu nguyen de KHONG dung cham
        //     logic time-expiry (MoovPassKey.isTimeExpired cung dung +7, so theo
        //     duration 24h nen consistent).
        //   - `today` = ngay LOCAL theo zone partner → quyet dinh scannedDate +
        //     unique-constraint "1 quet/ngay". Day la cho fix timezone global.
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).plusHours(7);
        LocalDate today = LocalDate.now(zone);

        // WHY defensive check trước save (cùng pattern voi handleClassPassCheckIn):
        //   tranh DataIntegrityViolationException -> transaction rollback-only ->
        //   mobile nhan generic "Network or server error" thay vi message dung.
        if (scanLogRepository.existsByMoovPassKeyIdAndPartnerIdAndScannedDate(
                key.getId(), effectivePartnerId, today)) {
            return failure("This pass has already been scanned today.");
        }

        if (key.getFirstScanAt() == null) {
            key.setFirstScanAt(now);
        }
        key.setRemainingSessions(key.getRemainingSessions() - 1);

        MoovPassScanLog scanLog = MoovPassScanLog.builder()
                .moovPassKeyId(key.getId())
                .partnerId(effectivePartnerId)
                .staffId(staffId)
                .scannedDate(today)
                .build();

        moovPassKeyRepository.save(key);
        scanLogRepository.save(scanLog);

        if (key.getSource() == MoovPassSource.TRIAL_BOOKING && key.getTrialBookingId() != null) {
            trialBookingRepository.findByIdForUpdate(key.getTrialBookingId()).ifPresent(trial -> {
                if (trial.getStatus() == TrialBookingStatus.BOOKED) {
                    trial.setStatus(TrialBookingStatus.ATTENDED);
                    trialBookingRepository.save(trial);
                }
            });
        }

        return success("Check-in successful.", key);
    }

    /**
     * Class Pass check-in — Day Pass (type 2) + Session Pass (type 3).
     *
     * <p><b>classId nullable:</b>
     *   null = staff scan voi "All Classes" mode -> bo qua class restriction.
     *   non-null = staff chi dinh class cu the -> pass phai khop classId moi pass.
     *
     * <p><b>WHY check existsByMoovPassKeyId... TRUOC khi save (defensive check)
     *   thay vi catch DataIntegrityViolationException:</b>
     *   Spring @Transactional co quirk: khi ANY RuntimeException nem ra trong
     *   transaction, TransactionManager danh dau transaction la rollback-only.
     *   Du catch lai va return success/failure binh thuong, khi method return
     *   Spring commit thay flag rollback-only -> nem UnexpectedRollbackException
     *   -> controller catch -> response 500 -> mobile show "Network or server
     *   error" thay vi message dung.
     *
     *   Day la nguyen nhan goc cua bug "Day Pass quet lan 2 bao network error"
     *   va "Session Pass cung ngay quet lai khong show message dung". Fix bang
     *   cach check truoc khi save -> KHONG bao gio cham toi DB constraint
     *   violation -> transaction sach se -> commit OK -> mobile nhan dung message.
     *
     * <p><b>Alternative khong dung:</b> @Transactional(noRollbackFor=...) — ban
     *   bo qua marker rollback-only nhung lam ngu nghia transaction kho hieu
     *   (success voi dirty state). Defensive check rõ rang hon.
     */
    private MoovPassResponses.CheckInResult handleClassPassCheckIn(MoovPassKey key, int effectivePartnerId,
                                                    Integer classId, int staffId, ZoneId zone) {

        if (!isAuthorized(key.getPartnerId(), effectivePartnerId)) {
            return failure("This pass does not belong to this partner or its parent.");
        }

        // WHY classId == null -> skip check: staff chon "All Classes" thi khong
        // restrict pass theo class. Truoc day so sanh voi 0 lam bug Issue #1+#4.
        if (classId != null && key.getClassId() != null && !key.getClassId().equals(classId)) {
            return failure("This pass is not valid for this class.");
        }

        if (key.isTimeExpired()) {
            // WHY: Session Pass (type 3) không có time-expiry theo rule mới → chỉ Day Pass (type 2)
            //      mới có thể rơi vào nhánh này (24h window sau firstScan, hoặc shelf-life 30 ngày trước scan).
            String msg = key.getPassType() == 2
                    ? "This day pass has expired (24-hour usage window ended or 30-day shelf-life reached)."
                    : "This pass has expired.";
            return failure(msg);
        }

        if (key.isUsageExpired() && !withinDebtAllowance(key)) {
            return failure("No remaining sessions for this class pass.");
        }

        // `now` (+7) chi set firstScanAt (giu nguyen, khong dung cham time-expiry).
        // `today` = ngay LOCAL theo zone partner → scannedDate + unique-constraint.
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).plusHours(7);
        LocalDate today = LocalDate.now(zone);

        // Fetch class schedules for today to verify existence and use for auto attendance
        Integer targetClassId = classId != null ? classId : key.getClassId();
        List<ClassSchedule> schedules = targetClassId != null
                ? classScheduleRepository.findByClassIdAndDate(targetClassId, today)
                : List.of();

        // Một lần quét cổng = MỘT buổi học. Lớp có thể có nhiều buổi trong ngày (sáng/chiều/tối); trước đây mọi buổi
        // cùng ngày đều bị điểm danh và trừ session cho một lần quét (TC-C-12/TC-H-08: 1 quét trừ 5 session, kể cả buổi
        // chưa diễn ra). Chọn đúng buổi đang/sắp diễn ra; buổi đã huỷ không tính.
        // Buổi mà học viên đã được ghi nhận đến (có mặt/đi muộn) không phải đích của lượt quét này: học sinh học buổi
        // sáng rồi quét lại cho buổi chiều thì buổi chiều mới được tính.
        java.util.Set<Integer> attendedScheduleIds = key.getStudentId() == null ? java.util.Set.of()
                : schedules.stream()
                        .filter(sch -> attendanceRepository.findByClassScheduleIdAndStudentId(sch.getId(), key.getStudentId())
                                .map(a -> a.getStatus() == AttendanceStatus.PRESENT || a.getStatus() == AttendanceStatus.LATE)
                                .orElse(false))
                        .map(ClassSchedule::getId)
                        .collect(Collectors.toSet());
        ClassSchedule scannedSchedule = pickScheduleForScan(schedules, LocalTime.now(zone), attendedScheduleIds);

        // Guard: Enforce class schedule existence for Session Pass (Type 3)
        if (key.getPassType() == 3) {
            if (targetClassId == null) {
                return failure("This session pass is not associated with any class.");
            }
            if (scannedSchedule == null) {
                return failure("No class session scheduled for today.");
            }
        }

        // ─── Defensive check: pass da quet hom nay chua? ──────────────────
        // Thay vi catch DataIntegrityViolationException (gay rollback-only),
        // check truoc khi save -> transaction clean, mobile nhan dung message.
        boolean scannedToday = scanLogRepository
                .existsByMoovPassKeyIdAndPartnerIdAndScannedDate(
                        key.getId(), effectivePartnerId, today);

        if (scannedToday) {
            // WHY: Day Pass (Type 2) cho phep re-entry trong cung ngay (vi
            // logic la "khong gioi han so lan quet trong 24h"). Session Pass
            // (Type 3) chan — 1 buoi = 1 quet/ngay.
            if (key.getPassType() == 2) {
                // WHY return success: Day Pass re-entry hop le, KHONG save
                // scanLog nua (tranh duplicate), chi tra "successful" de gate
                // mo cua. firstScanAt va remainingSessions giu nguyen.
                return success("Day Pass re-entry successful (already scanned today).", key);
            }
            return failure("This pass has already been used today.");
        }

        // ─── First scan in this day -> persist ────────────────────────────
        if (key.getFirstScanAt() == null) {
            key.setFirstScanAt(now);
        }

        // WHY chi Session Pass (Type 3) tru lui session:
        //   Day Pass (Type 2) — usage unlimited trong 24h, totalSessions giu lam display.
        //   Session Pass (Type 3) — moi buoi hoc tru 1, vai tro chinh cua remaining.
        //   Số buổi đi qua sổ buổi học (SessionLedgerService) để quét cổng và giáo viên điểm danh không trừ hai lần cho cùng
        //   một buổi. Thẻ không gắn học viên + lớp (không thuộc sổ) giữ cách trừ trực tiếp như cũ.
        if (key.getPassType() == 3 && key.getStudentId() != null && targetClassId != null && scannedSchedule != null) {
            sessionLedgerService.applyAttendance(key.getStudentId(), targetClassId, scannedSchedule.getId(),
                    AttendanceStatus.PRESENT, null, staffId, "MoovPass scan");
        } else if (key.getPassType() == 3) {
            key.setRemainingSessions(key.getRemainingSessions() - 1);
        }

        MoovPassScanLog scanLog = MoovPassScanLog.builder()
                .moovPassKeyId(key.getId())
                .partnerId(effectivePartnerId)
                .staffId(staffId)
                .scannedDate(today)
                .build();

        moovPassKeyRepository.save(key);
        scanLogRepository.save(scanLog);

        // --- Auto Attendance & Notification ---
        Student student = key.getStudent();
        if (student != null && targetClassId != null && scannedSchedule != null) {
            try {
                ClassEntity classEntity = key.getClassEntity();
                if (classEntity == null) {
                    classEntity = classRepository.findById(targetClassId).orElse(null);
                }
                ClassSchedule schedule = scannedSchedule;
                Attendance attendance = attendanceRepository
                        .findByClassScheduleIdAndStudentId(schedule.getId(), student.getId())
                        .orElse(null);
                boolean shouldNotify = false;
                if (attendance == null) {
                    attendance = Attendance.builder()
                            .classScheduleId(schedule.getId())
                            .studentId(student.getId())
                            .partnerId(schedule.getPartnerId())
                            .status(AttendanceStatus.PRESENT)
                            .note("Automatically checked in via MoovPass scan by staff ID " + staffId)
                            .build();
                    stampScanSource(attendance, schedule);
                    attendanceRepository.save(attendance);
                    shouldNotify = true;
                } else if (attendance.getStatus() != AttendanceStatus.PRESENT) {
                    attendance.setStatus(AttendanceStatus.PRESENT);
                    attendance.setNote("Automatically updated to PRESENT via MoovPass scan by staff ID " + staffId);
                    stampScanSource(attendance, schedule);
                    attendanceRepository.save(attendance);
                    shouldNotify = true;
                }

                if (shouldNotify) {
                    sendAutoAttendanceNotification(student, classEntity, effectivePartnerId);
                }
            } catch (Exception e) {
                log.error("Failed to auto record attendance or notify for studentId={} classId={}: {}",
                        student.getId(), targetClassId, e.getMessage());
            }
        }

        return success("Check-in successful.", key);
    }

    /**
     * Chọn buổi học mà một lần quét cổng thuộc về. Bỏ buổi đã huỷ; còn lại ưu tiên buổi đang diễn ra
     * ({@code start <= now <= end}), rồi buổi sắp tới gần nhất, rồi buổi đã kết thúc muộn nhất, và ưu tiên buổi học viên chưa có mặt.
     * Không có buổi hợp lệ → null.
     * Buổi thiếu giờ bắt đầu/kết thúc được coi là cả ngày (đang diễn ra) để không làm mất lượt quét của dữ liệu cũ.
     */
    static ClassSchedule pickScheduleForScan(List<ClassSchedule> schedules, LocalTime now,
                                             java.util.Set<Integer> attendedScheduleIds) {
        List<ClassSchedule> notCancelled = schedules.stream()
                .filter(s -> s.getStatus() != ScheduleStatus.CANCELLED)
                .toList();
        if (notCancelled.isEmpty()) return null;
        // Ưu tiên buổi chưa có mặt; nếu mọi buổi đều đã điểm danh thì chọn trong cả nhóm (ghi lại có mặt là thao tác lặp, không trừ thêm).
        List<ClassSchedule> unattended = notCancelled.stream()
                .filter(s -> !attendedScheduleIds.contains(s.getId()))
                .toList();
        List<ClassSchedule> open = unattended.isEmpty() ? notCancelled : unattended;
        for (ClassSchedule s : open) {
            LocalTime start = s.getStartTime();
            LocalTime end = s.getEndTime();
            if (start == null || end == null || (!now.isBefore(start) && !now.isAfter(end))) return s;
        }
        return open.stream().filter(s -> s.getStartTime().isAfter(now))
                .min(java.util.Comparator.comparing(ClassSchedule::getStartTime))
                .orElseGet(() -> open.stream().max(java.util.Comparator.comparing(ClassSchedule::getStartTime)).orElse(null));
    }

    /**
     * Đóng dấu nguồn cho bản ghi điểm danh sinh ra bởi quét cổng.
     *
     * <p>WHY tách helper: dùng ở cả 2 nhánh (tạo mới / cập nhật bản ghi cũ sang
     * PRESENT), và để chỗ này là điểm duy nhất biết "attendance này do máy quét
     * tạo".</p>
     *
     * <p>WHY {@code recordedByTeacherId} để null: quét cổng do nhân viên
     * (staffId) thực hiện, không phải giáo viên. Gán staffId vào cột teacher sẽ
     * làm báo cáo "tỉ lệ giáo viên tuân thủ điểm danh" đếm sai người.</p>
     */
    private void stampScanSource(Attendance attendance, ClassSchedule schedule) {
        attendance.setSessionDate(schedule.getDate());
        attendance.setSource(AttendanceSource.MOOVPASS_SCAN);
        attendance.setRecordedAt(java.time.LocalDateTime.now());
    }

    private MoovPassResponses.CheckInResult success(String message, MoovPassKey key) {
        String passTypeName = switch (key.getPassType()) {
            case 1 -> "Entry Pass (single-use)";
            case 2 -> "Day Pass (24h unlimited)";
            case 3 -> "Session Pass";
            default -> "N/A";
        };

        return new MoovPassResponses.CheckInResult(
                true, message,
                key.getStudent() != null ? key.getStudent().getFullName() : "Common Pass",
                key.getClassEntity() != null ? key.getClassEntity().getClassName() : "General",
                key.getRemainingSessions(),
                key.getPassCategory() == 1 ? "MoovPass (Play)" : "ClassPass (Study)",
                passTypeName,
                key.getId(),
                key.getKeyCode(),
                key.getPassType(),
                key.getTotalSessions() - key.getRemainingSessions(),
                key.getTotalSessions(),
                key.getPartner() != null ? key.getPartner().getName() : null,
                LocalDateTime.now(ZoneOffset.UTC).plusHours(7),
                key.getFirstScanAt(),
                key.getExpirationAtByTime()
        );
    }

    /**
     * A3-01/Q2: thẻ buổi học hết buổi vẫn quét được khi số nợ chưa quá {@code attendance.maxDebtSessions} — cùng giới hạn
     * với điểm danh của giáo viên, để cổng và lớp không lệch nhau (trước đây giáo viên cho vào còn cổng chặn).
     */
    private boolean withinDebtAllowance(MoovPassKey key) {
        return debtAllowanceEnabled
                && key.getPassType() == 3 && key.getStudentId() != null && key.getClassId() != null
                && key.getRemainingSessions() > -sessionLedgerService.maxDebtSessions(key.getClassId());
    }

    private MoovPassResponses.CheckInResult failure(String message) {
        return new MoovPassResponses.CheckInResult(
                false, message, null, null, 0, null, null,
                null, null, null, null, null, null, null, null, null
        );
    }

    private void sendAutoAttendanceNotification(Student student, ClassEntity classEntity, int effectivePartnerId) {
        try {
            String className = classEntity != null ? classEntity.getClassName() : "Class";
            
            // Resolve language based on partner settings
            String lang = partnerRepository.findById(effectivePartnerId)
                    .map(Partner::getSourceLang)
                    .filter(s -> s != null && !s.isBlank())
                    .orElse(com.moovpark.moovparkbackend.utils.LanguageResolver.DEFAULT_LANG);
                    
            String title = getAutoAttendanceTitle(lang);
            String message = getAutoAttendanceMessage(lang, student.getFullName(), className);
            
            SendNotificationRequest notifRequest =
                    new SendNotificationRequest(
                            title,
                            message,
                            "", // empty URL
                            "parent",
                            null, // courseId
                            classEntity != null ? classEntity.getId() : null,
                            null // branchId — nhắm theo lớp là đủ
                    );
            
            notificationService.send(notifRequest, effectivePartnerId, null);
            log.info("Sent auto attendance notification to family for studentId={} in classId={}",
                    student.getId(), classEntity != null ? classEntity.getId() : null);
        } catch (Exception e) {
            log.error("Failed to send auto attendance notification: {}", e.getMessage());
        }
    }

    private String getAutoAttendanceTitle(String lang) {
        // Ngôn ngữ lạ/null → tiếng Anh, khớp LanguageResolver.DEFAULT_LANG.
        return switch (lang == null ? "" : lang) {
            case "vi" -> "Điểm danh thành công";
            case "th" -> "บันทึกการเข้าเรียนแล้ว";
            case "id", "ms" -> "Kehadiran Telah Dicatat";
            case "zh" -> "已签到";
            case "fr" -> "Présence enregistrée";
            case "es" -> "Asistencia registrada";
            default -> "Attendance Checked In";
        };
    }

    private String getAutoAttendanceMessage(String lang, String studentName, String className) {
        return switch (lang == null ? "" : lang) {
            case "vi" -> studentName + " đã được điểm danh vào lớp " + className + ".";
            case "th" -> studentName + " ได้รับการเช็คชื่อเข้าเรียนสำหรับชั้นเรียน " + className + " แล้ว";
            case "id", "ms" -> studentName + " telah dicatat hadir untuk kelas " + className + ".";
            case "zh" -> studentName + " 已签到进入 " + className + " 班级。";
            case "fr" -> studentName + " a été enregistré(e) présent(e) au cours " + className + ".";
            case "es" -> studentName + " ha registrado su asistencia en la clase " + className + ".";
            default -> studentName + " has been checked in for class " + className + ".";
        };
    }
}
