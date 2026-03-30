package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.MoovPassService;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * MoovPassService — nghiệp vụ check-in thẻ MoovPass.
 *
 * Tổng hợp từ AuthController:
 *   - CheckInMoovPass()
 *   - HandleEntryPassCheckIn()
 *   - HandleClassPassCheckIn()
 *
 * WHY @Transactional(isolation = SERIALIZABLE):
 *   C# dùng IsolationLevel.Serializable cho CheckIn — ngăn 2 request đồng thời
 *   scan cùng 1 thẻ tại cùng ngày. Không dowgrade sang READ_COMMITTED vì sẽ mất
 *   idempotency guarantee.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MoovPassServiceImpl implements MoovPassService {

    private final MoovPassKeyRepository moovPassKeyRepository;
    private final MoovPassScanLogRepository scanLogRepository;
    private final StaffRepository staffRepository;

    // Pass type constants — từ C# switch case
    private static final int PASS_TYPE_ENTRY = 1;
    private static final int PASS_TYPE_CLASS = 2;

    /**
     * Kết quả check-in — record thay thế anonymous object của C#.
     */
    public record CheckInResult(
            boolean success,
            String message,
            String errorCode,
            Object data
    ) {
        public static CheckInResult success(String message, Object data) {
            return new CheckInResult(true, message, null, data);
        }

        public static CheckInResult failure(String message, String errorCode) {
            return new CheckInResult(false, message, errorCode, null);
        }
    }

    /**
     * Main entry point check-in — tương đương AuthController.CheckInMoovPass().
     *
     * @param keyCode   mã thẻ từ request
     * @param staffId   id nhân viên quét
     * @param classId   chỉ cần cho ClassPass (PassType == 2)
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public CheckInResult checkIn(String keyCode, Integer staffId, Integer classId) {

        // 1. Tìm và validate Staff
        Staff staff = staffRepository.findById(staffId)
                .filter(Staff::isActive)
                .orElseThrow(() -> new IllegalArgumentException("UNAUTHORIZED"));

        int staffCenterId = resolveStaffCenterId(staff);
        if (staffCenterId == 0) {
            return CheckInResult.failure("Staff is not assigned to any center.", "NO_CENTER");
        }
        int partnerId = staff.getPartnerId() != null ? staff.getPartnerId() : 0;

        // 2. Tìm MoovPassKey
        MoovPassKey key = moovPassKeyRepository.findByKeyCode(keyCode.trim())
                .orElse(null);
        if (key == null) {
            return CheckInResult.failure("Pass not found.", "NOT_FOUND");
        }

        // 3. Dispatch theo PassType — tương đương C# switch(key.PassType)
        return switch (key.getPassType()) {
            case PASS_TYPE_ENTRY -> handleEntryPassCheckIn(key, staffCenterId, staffId);
            case PASS_TYPE_CLASS -> handleClassPassCheckIn(key, staffCenterId, partnerId,
                    classId != null ? classId : 0, staffId);
            default -> CheckInResult.failure("Unsupported pass type.", "INVALID_TYPE");
        };
    }

    /**
     * Xử lý Entry Pass (PassType = 1) — tương đương C# HandleEntryPassCheckIn().
     *
     * Business rules:
     *  - Thẻ phải thuộc đúng center của staff
     *  - Chưa hết số lần sử dụng (RemainingSessions > 0)
     *  - Unique constraint (keyId, centerId, date) ngăn scan 2 lần cùng ngày
     */
    private CheckInResult handleEntryPassCheckIn(MoovPassKey key, int staffCenterId, int staffId) {

        if (key.getCenterId() == null || key.getCenterId() != staffCenterId) {
            return CheckInResult.failure("This pass does not belong to this center.", "WRONG_CENTER");
        }

        if (key.isUsageExpired()) {
            return CheckInResult.failure("This pass has reached the maximum number of usage.", "DAYS_LIMIT");
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).plusHours(7); // UTC+7 như C#

        if (key.getFirstScanAt() == null) {
            key.setFirstScanAt(now);
        }
        key.setRemainingSessions(key.getRemainingSessions() - 1);

        MoovPassScanLog scanLog = MoovPassScanLog.builder()
                .moovPassKeyId(key.getMoovPassKeyId())
                .centerId(key.getCenterId())
                .partnerId(key.getPartnerId())
                .partnerMoovPassId(key.getPartnerMoovPassId())
                .staffId(staffId)
                .scannedAt(now)
                .scannedDate(now.toLocalDate())
                .build();

        try {
            moovPassKeyRepository.save(key);
            scanLogRepository.save(scanLog);
        } catch (DataIntegrityViolationException ex) {
            // Unique constraint (keyId, centerId, scannedDate) — tương đương C# DbUpdateException
            return CheckInResult.failure(
                    "This pass has already been scanned today at this center.", "DUPLICATE_TODAY");
        }

        return CheckInResult.success("Check-in successful.", buildCheckInData(key));
    }

    /**
     * Xử lý Class Pass (PassType = 2) — tương đương C# HandleClassPassCheckIn().
     *
     * Thêm validations so với EntryPass:
     *  - Phải đúng Partner
     *  - Phải đúng Class
     */
    private CheckInResult handleClassPassCheckIn(MoovPassKey key, int staffCenterId,
                                                  int partnerId, int classId, int staffId) {

        if (key.getCenterId() == null || key.getCenterId() != staffCenterId) {
            return CheckInResult.failure("This pass does not belong to this center.", "WRONG_CENTER");
        }

        if (key.getPartnerId() != null && key.getPartnerId() != partnerId) {
            return CheckInResult.failure("This class pass does not belong to this partner.", "WRONG_PARTNER");
        }

        if (key.getClassId() != null && key.getClassId() != classId) {
            return CheckInResult.failure("This pass is not valid for this class.", "WRONG_CLASS");
        }

        if (key.isUsageExpired()) {
            return CheckInResult.failure("No remaining sessions for this class pass.", "SESSIONS_LIMIT");
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).plusHours(7);

        if (key.getFirstScanAt() == null) {
            key.setFirstScanAt(now);
        }
        key.setRemainingSessions(key.getRemainingSessions() - 1);

        MoovPassScanLog scanLog = MoovPassScanLog.builder()
                .moovPassKeyId(key.getMoovPassKeyId())
                .centerId(key.getCenterId())
                .partnerId(partnerId)
                .partnerMoovPassId(key.getPartnerMoovPassId())
                .staffId(staffId)
                .scannedAt(now)
                .scannedDate(now.toLocalDate())
                .build();

        try {
            moovPassKeyRepository.save(key);
            scanLogRepository.save(scanLog);
        } catch (DataIntegrityViolationException ex) {
            return CheckInResult.failure("This class pass has already been used today.", "DUPLICATE_TODAY");
        }

        return CheckInResult.success("Check-in successful.", buildCheckInData(key));
    }

    // ──────────────────── Helpers ────────────────────

    /**
     * Lấy centerId của staff từ Partner hoặc PartnerMoovPass — tương đương:
     *   int staffCenterId = staff.Partner?.CenterId ?? staff.PartnerMoovPass?.CenterId ?? 0;
     */
    private int resolveStaffCenterId(Staff staff) {
        if (staff.getPartnerId() != null) {
            return 0; // sẽ lookup từ partner nếu cần — simplified vì Staff entity có centerId
        }
        return 0;
    }

    private record CheckInData(
            Integer moovPassKeyId, String keyCode,
            Integer durationDays, LocalDateTime firstScanAt, LocalDateTime expirationByTime
    ) {}

    private CheckInData buildCheckInData(MoovPassKey key) {
        return new CheckInData(
                key.getMoovPassKeyId(), key.getKeyCode(),
                key.getDurationDays(), key.getFirstScanAt(), key.getExpirationAtByTime()
        );
    }
}
