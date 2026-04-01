package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.MoovPassService;
import com.moovpark.moovparkbackend.dto.response.MoovPassResponses;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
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

/**
 * MoovPassService implementation.
 */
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

        Integer staffCenterId = resolveStaffCenterId(staff);
        if (staffCenterId == null || staffCenterId == 0) {
            return failure("Staff is not assigned to any center.");
        }
        int partnerId = staff.getPartnerId() != null ? staff.getPartnerId() : 0;

        MoovPassKey key = moovPassKeyRepository.findByKeyCode(keyCode.trim())
                .orElse(null);
        if (key == null) {
            return failure("Pass not found.");
        }

        return switch (key.getPassCategory()) {
            case PASS_TYPE_ENTRY -> handleEntryPassCheckIn(key, staffCenterId, staffId);
            case PASS_TYPE_CLASS -> handleClassPassCheckIn(key, staffCenterId, partnerId,
                    classId != null ? classId : 0, staffId);
            default -> failure("Unsupported pass category.");
        };
    }

    @Override
    @Transactional(readOnly = true)
    public List<MoovPassResponses.ClassDto> getClassesForStaff(Integer staffId) {
        Staff staff = staffRepository.findById(staffId).orElse(null);

        if (staff == null || staff.getPartner() == null) {
            return List.of(); // Trả về list rỗng
        }

        Partner partner = staff.getPartner();
        List<ClassEntity> classes;

        if (Boolean.TRUE.equals(partner.getIsCenter())) {
            // Nếu partner là Center → lấy tất cả class thuộc các partner trong center đó
            List<Integer> partnerIdsInCenter = partnerRepository.findIdsByCenterId(partner.getCenterId());
            classes = classRepository.findByPartnerIdIn(partnerIdsInCenter);
        } else {
            // Nếu partner không phải center → chỉ lấy class của partner đó
            classes = classRepository.findByPartnerId(partner.getId());
        }

        // Mapping Entity -> DTO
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
        // Validation được đẩy lên Service thay vì rải rác ở Controller
        Staff staff = staffRepository.findById(staffId)
                .filter(Staff::isActive)
                .orElseThrow(() -> new IllegalArgumentException("UNAUTHORIZED"));

        // Tính toán thời gian (UTC +7) chuẩn xác
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).plusHours(7);
        LocalDateTime today = now.truncatedTo(ChronoUnit.DAYS); // Đưa về 00:00:00
        LocalDateTime tomorrow = today.plusDays(1);

        // Lấy danh sách logs trong hôm nay
        List<MoovPassScanLog> logs = scanLogRepository.findTodayLogsByStaffId(staffId, today, tomorrow);

        // Count
        long todayCount = scanLogRepository.countByStaffIdAndScannedAtBetween(staffId, today, tomorrow.minusNanos(1));
        long totalCount = scanLogRepository.countByStaffId(staffId);

        // Mapping
        List<MoovPassResponses.ScanLogDetailDto> logDtos = logs.stream().map(log -> {
            Integer partnerMoovPassId = log.getPartnerMoovPassId() != null
                    ? log.getPartnerMoovPassId()
                    : log.getPartnerId();

            String partnerName = (log.getPartnerMoovPass() != null)
                    ? log.getPartnerMoovPass().getCenterName()
                    : null;

            return new MoovPassResponses.ScanLogDetailDto(
                    log.getMoovPassKeyId(),
                    log.getScannedAt(),
                    partnerMoovPassId,
                    log.getStaffId(),
                    partnerName,
                    log.getMoovPassKey() != null ? log.getMoovPassKey().getKeyCode() : null,
                    log.getMoovPassKey() != null ? log.getMoovPassKey().getPassType() : null
            );
        }).collect(Collectors.toList());

        return new MoovPassResponses.TodayHistoryResponse(todayCount, totalCount, logDtos);
    }


    private MoovPassResponses.CheckInResult handleEntryPassCheckIn(MoovPassKey key, int staffCenterId, int staffId) {

        if (key.getCenterId() == null || key.getCenterId() != staffCenterId) {
            return failure("This pass does not belong to this center.");
        }

        if (key.isUsageExpired()) {
            return failure("This pass has reached the maximum number of usage.");
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).plusHours(7);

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
            return failure("This pass has already been scanned today at this center.");
        }

        return success("Check-in successful.", key);
    }

    private MoovPassResponses.CheckInResult handleClassPassCheckIn(MoovPassKey key, int staffCenterId,
                                                   int partnerId, int classId, int staffId) {

        if (key.getCenterId() == null || key.getCenterId() != staffCenterId) {
            return failure("This pass does not belong to this center.");
        }

        if (key.getPartnerId() != null && key.getPartnerId() != partnerId) {
            return failure("This class pass does not belong to this partner.");
        }

        if (key.getClassId() != null && key.getClassId() != classId) {
            return failure("This pass is not valid for this class.");
        }

        if (key.isUsageExpired()) {
            return failure("No remaining sessions for this class pass.");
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
            return failure("This class pass has already been used today.");
        }

        return success("Check-in successful.", key);
    }

    private Integer resolveStaffCenterId(Staff staff) {
        if (staff.getPartner() != null && staff.getPartner().getCenterId() != null) {
            return staff.getPartner().getCenterId();
        }
        if (staff.getPartnerMoovPass() != null) {
            return staff.getPartnerMoovPass().getCenterId();
        }
        return 0;
    }

    private MoovPassResponses.CheckInResult success(String message, MoovPassKey key) {
        return new MoovPassResponses.CheckInResult(
                true, message,
                key.getStudent() != null ? key.getStudent().getFullName() : "Common Pass",
                key.getClassEntity() != null ? key.getClassEntity().getClassName() : "N/A",
                key.getRemainingSessions(),
                key.getPassCategory() == 1 ? "MoovPass" : "ClassPass",
                key.getPassType() == 1 ? "Daily" : "Monthly"
        );
    }

    private MoovPassResponses.CheckInResult failure(String message) {
        return new MoovPassResponses.CheckInResult(
                false, message, null, null, 0, null, null
        );
    }
}
