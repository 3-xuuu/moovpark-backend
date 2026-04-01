package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.DashboardService;
import com.moovpark.moovparkbackend.dto.response.AdminResponses;
import com.moovpark.moovparkbackend.models.MoovPassScanLog;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassScanLogRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * DashboardService implementation.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DashboardServiceImpl implements DashboardService {

    private final MoovPassScanLogRepository scanLogRepository;
    private final MoovPassKeyRepository moovPassKeyRepository;
    private final PartnerRepository partnerRepository;
    private final StaffRepository staffRepository;

    @Override
    public AdminResponses.PartnerDashboardData getDashboardData(Integer partnerId,
                                           LocalDateTime fromDate, LocalDateTime toDate,
                                           Integer staffId) {
        Partner partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new IllegalArgumentException("Partner not found."));

        if (fromDate == null) fromDate = LocalDateTime.now().minusDays(7).toLocalDate().atStartOfDay();
        if (toDate == null) toDate = LocalDate.now().atTime(LocalTime.MAX);

        List<MoovPassScanLog> scanLogs;
        List<Map<String, Object>> staffList;

        if (Boolean.TRUE.equals(partner.getIsCenter())) {
            List<Integer> partnerIds = partnerRepository.findIdsByCenterId(partner.getCenterId());

            scanLogs = staffId != null
                    ? scanLogRepository.findByPartnerIdsAndStaffIdAndDateRange(partnerIds, staffId, fromDate, toDate)
                    : scanLogRepository.findByPartnerIdsAndDateRange(partnerIds, fromDate, toDate);

            staffList = staffRepository.findActiveByPartnerIds(partnerIds).stream()
                    .map(s -> Map.<String, Object>of(
                            "id", s.getId(),
                            "fullName", s.getFullName() != null ? s.getFullName() : "Unknown",
                            "partnerId", s.getPartnerId()
                    ))
                    .toList();
        } else {
            scanLogs = staffId != null
                    ? scanLogRepository.findByPartnerIdAndDateRange(partnerId, fromDate, toDate)
                              .stream()
                              .filter(sl -> sl.getStaffId() != null && sl.getStaffId().equals(staffId))
                              .toList()
                    : scanLogRepository.findByPartnerIdAndDateRange(partnerId, fromDate, toDate);

            staffList = staffRepository.findByPartnerIdAndIsActiveTrue(partnerId).stream()
                    .map(s -> Map.<String, Object>of(
                            "id", s.getId(),
                            "fullName", s.getFullName() != null ? s.getFullName() : "Unknown"
                    ))
                    .toList();
        }

        long totalKeys = partner.getIsCenter()
                ? moovPassKeyRepository.countByOwner(partner.getCenterId(), true)
                : moovPassKeyRepository.countByOwner(partner.getId(), false);

        long totalScannedUnique = scanLogs.stream()
                .map(MoovPassScanLog::getMoovPassKeyId)
                .distinct()
                .count();

        List<Map<String, Object>> scannedTickets = scanLogs.stream()
                .map(log -> Map.<String, Object>of(
                        "code",      log.getMoovPassKey() != null ? log.getMoovPassKey().getKeyCode() : "",
                        "staffName", log.getStaff() != null && log.getStaff().getFullName() != null
                                     ? log.getStaff().getFullName() : "Unknown Staff",
                        "usedAt",   log.getScannedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                ))
                .toList();

        List<Map<String, Object>> dailyData = new ArrayList<>();
        LocalDate cursor = fromDate.toLocalDate();
        LocalDate endLocalDate = toDate.toLocalDate();
        while (!cursor.isAfter(endLocalDate)) {
            final LocalDate day = cursor;
            long count = scanLogs.stream()
                    .filter(sl -> sl.getScannedAt().toLocalDate().equals(day))
                    .map(MoovPassScanLog::getMoovPassKeyId)
                    .distinct()
                    .count();
            dailyData.add(Map.of(
                    "date",  day.format(DateTimeFormatter.ofPattern("dd/MM")),
                    "count", count
            ));
            cursor = cursor.plusDays(1);
        }

        double usageRate = totalKeys > 0
                ? Math.round((double) totalScannedUnique / totalKeys * 100.0 * 10) / 10.0
                : 0.0;

        return new AdminResponses.PartnerDashboardData(
                scannedTickets,
                (long) scanLogs.size(),
                totalScannedUnique,
                totalKeys,
                usageRate,
                dailyData,
                staffList
        );
    }
}
