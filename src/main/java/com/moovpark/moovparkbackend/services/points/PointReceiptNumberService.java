package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.services.TenantClock;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Allocates tenant receipt numbers atomically inside the caller transaction. */
@Service
@RequiredArgsConstructor
public class PointReceiptNumberService {

    private final JdbcTemplate jdbcTemplate;
    private final TenantClock tenantClock;

    public String next(Integer rootPartnerId, char series) {
        if (series != 'S' && series != 'T' && series != 'G') {
            throw new IllegalArgumentException("Unsupported receipt series: " + series);
        }
        int year = tenantClock.today(rootPartnerId).getYear();
        Long value = jdbcTemplate.queryForObject("""
                INSERT INTO point_receipt_counters(root_partner_id, series, year, next_value)
                VALUES (?, ?, ?, 2)
                ON CONFLICT (root_partner_id, series, year)
                DO UPDATE SET next_value = point_receipt_counters.next_value + 1
                RETURNING next_value - 1
                """, Long.class, rootPartnerId, String.valueOf(series), year);
        return "%c%02d-%06d".formatted(series, year % 100, value);
    }
}
