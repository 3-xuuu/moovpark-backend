package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.AdminResponses;
import com.moovpark.moovparkbackend.models.MoovPassScanLog;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassScanLogRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.services.DashboardService;
import com.moovpark.moovparkbackend.utils.TimeZoneResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class DashboardServiceImpl implements DashboardService {

    private final MoovPassScanLogRepository scanLogRepository;
    private final MoovPassKeyRepository moovPassKeyRepository;
    private final PartnerRepository partnerRepository;
    private final StaffRepository staffRepository;

    @Override
    @Transactional(readOnly = true)
    public AdminResponses.PartnerDashboardData getDashboardData(Integer partnerId,
                                           LocalDateTime fromDate, LocalDateTime toDate,
                                           Integer staffId) {
        // "Hôm nay" theo MÚI GIỜ partner (SG/CN +8, VN/TH +7) — không phải giờ server (UTC).
        // Scan-side lọc theo scannedDate (ngày local) → robust timezone; nếu controller
        // truyền datetime tường minh thì lấy phần ngày của nó.
        ZoneId zone = resolveZoneForPartner(partnerId);
        LocalDate toDay = (toDate != null) ? toDate.toLocalDate() : LocalDate.now(zone);
        LocalDate fromDay = (fromDate != null) ? fromDate.toLocalDate() : toDay.minusDays(7);

        // WHY: Loại bỏ logic Center rườm rà. Dashboard tập trung vào PartnerId (Aggregate Root).
        List<MoovPassScanLog> scanLogs = staffId != null
                ? scanLogRepository.findByPartnerIdsAndStaffIdAndDateRange(List.of(partnerId), staffId, fromDay, toDay)
                : scanLogRepository.findByPartnerIdAndDateRange(partnerId, fromDay, toDay);

        // WHY: findActiveWithUserByPartnerId JOIN FETCH User → getFullName() lấy từ User (SSoT)
        List<Map<String, Object>> staffList = staffRepository.findActiveWithUserByPartnerId(partnerId).stream()
                .map(s -> Map.<String, Object>of(
                        "id", s.getId(),
                        "fullName", s.getFullName() != null ? s.getFullName() : "Unknown"
                ))
                .toList();

        long totalKeys = moovPassKeyRepository.countByPartnerId(partnerId);

        long totalScannedUnique = scanLogs.stream()
                .map(MoovPassScanLog::getMoovPassKeyId)
                .distinct()
                .count();

        List<Map<String, Object>> scannedTickets = scanLogs.stream()
                .map(log -> Map.<String, Object>of(
                        "code",      log.getMoovPassKey() != null ? log.getMoovPassKey().getKeyCode() : "",
                        "staffName", log.getStaff() != null && log.getStaff().getFullName() != null
                                     ? log.getStaff().getFullName() : "Unknown Staff",
                        "usedAt",   log.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                ))
                .toList();

        List<Map<String, Object>> dailyData = buildDailyAggregate(partnerId, staffId, fromDay, toDay);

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

    /**
     * Build daily aggregate qua DB GROUP BY thay vi loop in-memory.
     *
     * WHY: Truoc do loop 30 ngay × stream filter+distinct tren 10K+ logs ⇒ O(n × days).
     *      Gio: 1 query GROUP BY DATE(createdAt) tra ve [day, count] → O(distinct_days),
     *      sau do merge voi day list de fill 0 cho ngay khong co activity.
     *
     * WHY van fill 0 cho ngay trong rong?
     *   → Chart FE expect day axis lien tuc tu fromDate → toDate. Day vang =
     *      flat line khong gap → user thay duoc ngay nao traffic giam ve 0.
     */
    private List<Map<String, Object>> buildDailyAggregate(
            Integer partnerId, Integer staffId,
            LocalDate fromDate, LocalDate toDate) {
        // WHY HashMap (mutable) thay vi toMap?
        //   → Fill 0 sau, can put-if-absent. toMap throw IllegalStateException khi duplicate key.
        Map<LocalDate, Long> countByDay = new HashMap<>();
        List<Object[]> rows = staffId != null
                ? scanLogRepository.countDistinctKeysGroupedByDayForStaff(
                        List.of(partnerId), staffId, fromDate, toDate)
                : scanLogRepository.countDistinctKeysGroupedByDay(partnerId, fromDate, toDate);

        for (Object[] row : rows) {
            // CAST(... AS LocalDate) Hibernate tra ve java.sql.Date hoac java.time.LocalDate
            // tuy provider. Defensive convert ve LocalDate.
            LocalDate day = toLocalDate(row[0]);
            countByDay.put(day, (Long) row[1]);
        }

        List<Map<String, Object>> dailyData = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM");
        LocalDate cursor = fromDate;
        LocalDate end = toDate;
        while (!cursor.isAfter(end)) {
            dailyData.add(Map.of(
                    "date", cursor.format(fmt),
                    "count", countByDay.getOrDefault(cursor, 0L)
            ));
            cursor = cursor.plusDays(1);
        }
        return dailyData;
    }

    /**
     * Resolve múi giờ business của partner từ country (mirror MoovPassServiceImpl).
     * Child zone kế thừa country từ parent; null → TimeZoneResolver fallback Asia/Singapore.
     */
    private ZoneId resolveZoneForPartner(Integer partnerId) {
        String country = partnerId == null ? null
                : partnerRepository.findById(partnerId).map(Partner::getCountry).orElse(null);
        return TimeZoneResolver.fromCountry(country);
    }

    private LocalDate toLocalDate(Object raw) {
        if (raw instanceof LocalDate ld) return ld;
        if (raw instanceof java.sql.Date sd) return sd.toLocalDate();
        if (raw instanceof java.sql.Timestamp ts) return ts.toLocalDateTime().toLocalDate();
        throw new IllegalStateException("Unexpected date type from query: " + raw.getClass());
    }
}
