package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.MoovPassResponses;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.MoovPassScanLog;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.MoovPassService;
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
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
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
    private final MoovPassScanLogRepository scanLogRepository;
    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;
    private final ClassRepository classRepository;
    private final DelegationGuard delegationGuard;

    private static final int PASS_TYPE_ENTRY = 1;
    private static final int PASS_TYPE_CLASS = 2;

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

        return switch (key.getPassCategory()) {
            case PASS_TYPE_ENTRY -> handleEntryPassCheckIn(key, effectivePartnerId, staffId);
            // WHY truyen classId truc tiep (khong convert null -> 0):
            //   classId == null co nghia "All Classes" — staff khong restrict class.
            //   Truoc day convert null -> 0 lam check `pass.classId.equals(0)` reject
            //   tat ca pass thuc -> Session Pass khong scan duoc voi "All Classes".
            //   Giu null va xu ly ben trong handleClassPassCheckIn (null = skip check).
            case PASS_TYPE_CLASS -> handleClassPassCheckIn(key, effectivePartnerId, classId, staffId);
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
        String studentName = student != null ? student.getFullName() : null;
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
        String parentName = parent != null ? parent.getFullName() : null;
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

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).plusHours(7);
        LocalDateTime today = now.truncatedTo(ChronoUnit.DAYS); 
        LocalDateTime tomorrow = today.plusDays(1);

        List<MoovPassScanLog> logs = scanLogRepository.findTodayLogsByStaffId(staffId, today, tomorrow);

        long todayCount = scanLogRepository.countByStaffIdAndCreatedAtBetween(staffId, today, tomorrow.minusNanos(1));
        long totalCount = scanLogRepository.countByStaffId(staffId);

        List<MoovPassResponses.ScanLogDetailDto> logDtos = logs.stream().map(log -> 
            new MoovPassResponses.ScanLogDetailDto(
                    log.getMoovPassKeyId(),
                    log.getCreatedAt(),
                    log.getPartnerId(),
                    log.getStaffId(),
                    log.getPartner() != null ? log.getPartner().getName() : "Unknown Partner",
                    log.getMoovPassKey() != null ? log.getMoovPassKey().getKeyCode() : null,
                    log.getMoovPassKey() != null ? log.getMoovPassKey().getPassType() : null
            )
        ).collect(Collectors.toList());

        return new MoovPassResponses.TodayHistoryResponse(todayCount, totalCount, logDtos);
    }

    @Override
    @Transactional(readOnly = true)
    public MoovPassResponses.TodayHistoryResponse getRecentCheckInHistory(Integer staffId, int days) {
        // Auth check tái dùng pattern từ getTodayCheckInHistory — staff phải active.
        Staff staff = staffRepository.findById(staffId)
                .filter(Staff::isActive)
                .orElseThrow(() -> new IllegalArgumentException("UNAUTHORIZED"));

        // Why +7 (giờ Việt Nam) thay vì dùng ZoneId.systemDefault():
        //   Đồng nhất với cách tính trong getTodayCheckInHistory → "hôm nay" theo
        //   timezone VN dù server chạy UTC. Tránh lệch ngày khi staff ở VN scan
        //   lúc 23:30 — query với server UTC sẽ rơi vào ngày khác.
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).plusHours(7);
        LocalDateTime endOfToday = now.truncatedTo(ChronoUnit.DAYS).plusDays(1);
        // Bao gồm `days` ngày — ví dụ days=7 lấy hôm nay + 6 ngày trước.
        LocalDateTime windowStart = endOfToday.minusDays(days);
        LocalDateTime startOfToday = endOfToday.minusDays(1);

        // Repo method tên `findTodayLogsByStaffId` thực chất là date-range query
        // generic (xem MoovPassScanLogRepository.java:73-82) — chỉ cần truyền
        // 2 mốc khác nhau là dùng được cho range bất kỳ. Đổi tên là việc khác.
        List<MoovPassScanLog> logs = scanLogRepository.findTodayLogsByStaffId(staffId, windowStart, endOfToday);

        // `todayCount` vẫn đếm riêng cho hôm nay để FE badge dashboard chính xác.
        long todayCount = scanLogRepository.countByStaffIdAndCreatedAtBetween(
                staffId, startOfToday, endOfToday.minusNanos(1));
        long totalCount = scanLogRepository.countByStaffId(staffId);

        List<MoovPassResponses.ScanLogDetailDto> logDtos = logs.stream().map(log ->
                new MoovPassResponses.ScanLogDetailDto(
                        log.getMoovPassKeyId(),
                        log.getCreatedAt(),
                        log.getPartnerId(),
                        log.getStaffId(),
                        log.getPartner() != null ? log.getPartner().getName() : "Unknown Partner",
                        log.getMoovPassKey() != null ? log.getMoovPassKey().getKeyCode() : null,
                        log.getMoovPassKey() != null ? log.getMoovPassKey().getPassType() : null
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
        if (toDate == null) toDate = LocalDate.now();
        if (fromDate == null) fromDate = toDate.minusDays(30);

        LocalDateTime from = fromDate.atStartOfDay();
        LocalDateTime to = toDate.atTime(LocalTime.MAX);

        // ─── 1. Scanned tickets list (limit 50 mới nhất) ───
        List<MoovPassScanLog> rawLogs = (staffId != null)
                ? scanLogRepository.findByPartnerAndStaffAndDateRange(partnerId, staffId, from, to)
                : scanLogRepository.findByPartnerIdAndDateRange(partnerId, from, to);

        List<MoovPassResponses.ScannedTicketDto> ticketDtos = rawLogs.stream()
                .limit(50)
                .map(log -> new MoovPassResponses.ScannedTicketDto(
                        log.getMoovPassKey() != null ? log.getMoovPassKey().getKeyCode() : "",
                        log.getMoovPassKey() != null && log.getMoovPassKey().getStudent() != null
                                ? log.getMoovPassKey().getStudent().getFullName() : "Common Pass",
                        log.getStaff() != null ? log.getStaff().getFullName() : "Unknown",
                        log.getCreatedAt() != null ? log.getCreatedAt().toString() : ""))
                .collect(Collectors.toList());

        // ─── 2. Aggregate counts ───
        long totalScanned = (staffId != null)
                ? scanLogRepository.countByPartnerAndStaffAndDateRange(partnerId, staffId, from, to)
                : scanLogRepository.countByPartnerAndDateRange(partnerId, from, to);

        long totalTickets = moovPassKeyRepository.countByPartnerAndDateRange(partnerId, from, to);

        // WHY: usageRate = scans / tickets — guard divide-by-zero.
        double usageRate = totalTickets > 0
                ? (double) totalScanned / (double) totalTickets * 100.0
                : 0.0;

        // ─── 3. Daily series (fill 0 cho ngày trống để biểu đồ liên tục) ───
        List<Object[]> grouped = (staffId != null)
                ? scanLogRepository.countDistinctKeysGroupedByDayForStaff(
                        List.of(partnerId), staffId, from, to)
                : scanLogRepository.countDistinctKeysGroupedByDay(partnerId, from, to);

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
            Integer partnerId, LocalDate fromDate, LocalDate toDate,
            Integer staffId, Integer passType, Pageable pageable) {

        // Delegation gate (Phase 3): WEB admin scan-history — zone con phai duoc
        //   uy quyen MANAGE_MOOVPASS. Root no-op. (Scan dashboard [APP] cho staff
        //   KHONG gate — luong van hanh khac, staff da scoped theo partnerId.)
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_MOOVPASS);

        // WHY default 7 ngày: scan log nhiều, mặc định ngắn để response gọn;
        // admin có thể widen filter chủ động.
        if (toDate == null) toDate = LocalDate.now();
        if (fromDate == null) fromDate = toDate.minusDays(7);

        LocalDateTime from = fromDate.atStartOfDay();
        LocalDateTime to = toDate.atTime(LocalTime.MAX);

        return scanLogRepository
                .findScanHistory(partnerId, from, to, staffId, passType, pageable)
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

    private MoovPassResponses.CheckInResult handleEntryPassCheckIn(MoovPassKey key, int effectivePartnerId, int staffId) {
        if (!isAuthorized(key.getPartnerId(), effectivePartnerId)) {
            return failure("This pass does not belong to this partner or its parent.");
        }

        if (key.isTimeExpired()) {
            return failure("This entry pass has expired (30-day shelf-life reached).");
        }

        if (key.isUsageExpired()) {
            return failure("This entry pass has already been used.");
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).plusHours(7);
        LocalDate today = now.toLocalDate();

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
                                                    Integer classId, int staffId) {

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

        if (key.isUsageExpired()) {
            return failure("No remaining sessions for this class pass.");
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).plusHours(7);
        LocalDate today = now.toLocalDate();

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
        if (key.getPassType() == 3) {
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

        return success("Check-in successful.", key);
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
                passTypeName
        );
    }

    private MoovPassResponses.CheckInResult failure(String message) {
        return new MoovPassResponses.CheckInResult(
                false, message, null, null, 0, null, null
        );
    }
}
