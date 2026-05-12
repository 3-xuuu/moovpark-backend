package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.MoovPassResponses;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.MoovPassScanLog;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.MoovPassService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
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
            case PASS_TYPE_CLASS -> handleClassPassCheckIn(key, effectivePartnerId,
                    classId != null ? classId : 0, staffId);
            default -> failure("Unsupported pass category.");
        };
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

    private boolean isAuthorized(Integer cardPartnerId, Integer staffPartnerId) {
        if (cardPartnerId == null || cardPartnerId.equals(staffPartnerId)) {
            return true;
        }
        // WHY: Cho phép Zone (con) quét thẻ được tạo bởi Complex (cha).
        return partnerRepository.findById(staffPartnerId)
                .map(p -> cardPartnerId.equals(p.getParentId()))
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

        if (key.getFirstScanAt() == null) {
            key.setFirstScanAt(now);
        }
        key.setRemainingSessions(key.getRemainingSessions() - 1);

        MoovPassScanLog scanLog = MoovPassScanLog.builder()
                .moovPassKeyId(key.getId())
                .partnerId(effectivePartnerId)
                .staffId(staffId)
                .scannedDate(now.toLocalDate())
                .build();

        try {
            moovPassKeyRepository.save(key);
            scanLogRepository.save(scanLog);
        } catch (DataIntegrityViolationException ex) {
            return failure("This pass has already been scanned today.");
        }

        return success("Check-in successful.", key);
    }

    private MoovPassResponses.CheckInResult handleClassPassCheckIn(MoovPassKey key, int effectivePartnerId,
                                                    int classId, int staffId) {

        if (!isAuthorized(key.getPartnerId(), effectivePartnerId)) {
            return failure("This pass does not belong to this partner or its parent.");
        }

        if (key.getClassId() != null && !key.getClassId().equals(classId)) {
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

        if (key.getFirstScanAt() == null) {
            key.setFirstScanAt(now);
        }

        // WHY: Day Pass (Type 2) quét không giới hạn số lần trong 1 ngày (đến khi isTimeExpired).
        // Session Pass (Type 3) quét trừ lùi số buổi (mỗi ngày 1 lần nhờ DB Constraint).
        if (key.getPassType() == 3) {
            key.setRemainingSessions(key.getRemainingSessions() - 1);
        }

        MoovPassScanLog scanLog = MoovPassScanLog.builder()
                .moovPassKeyId(key.getId())
                .partnerId(effectivePartnerId)
                .staffId(staffId)
                .scannedDate(now.toLocalDate())
                .build();

        try {
            moovPassKeyRepository.save(key);
            scanLogRepository.save(scanLog);
        } catch (DataIntegrityViolationException ex) {
            // WHY: Nếu quét lại trong cùng 1 ngày, Day Pass (Type 2) cho phép pass qua,
            // Session Pass (Type 3) thì bị chặn.
            if (key.getPassType() == 2) {
                return success("Day Pass re-entry successful.", key);
            }
            return failure("This pass has already been used today.");
        }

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
