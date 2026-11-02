package com.moovpark.moovparkbackend.services;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Read-only evidence view for V114. It never assigns a currency or updates a
 * ledger row; the controlled SQL script remains the only mutation path.
 */
@Service
@RequiredArgsConstructor
public class LegacyRevenueCurrencyAuditService {
    private final JdbcTemplate jdbc;

    public record SourceRows(String sourceType, int rows) {}
    public record Review(String currencyCode, String evidenceRef, Integer actorUserId, LocalDateTime createdAt) {}
    public record Audit(Integer rootId, int pendingRows, int pendingReversals,
                        List<SourceRows> sources, Review review) {}

    @Transactional(readOnly = true)
    public Audit audit(Integer rootId) {
        int pending = count(rootId, false);
        int reversals = count(rootId, true);
        List<SourceRows> sources = jdbc.query("""
                SELECT source_type, COUNT(*)
                  FROM revenue_ledger
                 WHERE complex_id = ? AND currency_code IS NULL
                 GROUP BY source_type
                 ORDER BY source_type
                """, (rs, rowNum) -> new SourceRows(rs.getString(1), rs.getInt(2)), rootId);
        Review review = jdbc.query("""
                SELECT currency_code, evidence_ref, actor_user_id, created_at
                  FROM legacy_revenue_currency_reviews
                 WHERE root_id = ?
                """, (rs, rowNum) -> new Review(rs.getString(1), rs.getString(2),
                (Integer) rs.getObject(3), rs.getTimestamp(4).toLocalDateTime()), rootId)
                .stream().findFirst().orElse(null);
        return new Audit(rootId, pending, reversals, sources, review);
    }

    private int count(Integer rootId, boolean reversalsOnly) {
        Integer value = jdbc.queryForObject("SELECT COUNT(*) FROM revenue_ledger WHERE complex_id = ? "
                        + "AND currency_code IS NULL" + (reversalsOnly ? " AND reverses_entry_id IS NOT NULL" : ""),
                Integer.class, rootId);
        return value == null ? 0 : value;
    }
}
