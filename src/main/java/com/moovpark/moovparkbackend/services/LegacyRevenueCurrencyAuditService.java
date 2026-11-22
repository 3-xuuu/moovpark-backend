package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Audit view for V114 plus the controlled review write. The write applies one evidenced currency to the
 * root's unknown-currency rows; it never guesses or changes an already classified row (P3-8).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LegacyRevenueCurrencyAuditService {
    private final JdbcTemplate jdbc;

    public record SourceRows(String sourceType, int rows) {}
    public record Review(String currencyCode, String evidenceRef, Integer actorUserId, LocalDateTime createdAt) {}
    public record Audit(Integer rootId, int pendingRows, int pendingReversals,
                        List<SourceRows> sources, Review review) {}

    public record ReviewRequest(String currencyCode, String evidenceRef) {}

    /**
     * Applies one reviewed currency to every unknown-currency row of the root.
     * The database triggers remain the final guard; this method only wraps the
     * same ordered statements as the controlled SQL script.
     */
    @Transactional
    public Audit applyReview(Integer rootId, ReviewRequest request, Integer actorUserId) {
        String currency = request == null ? null : request.currencyCode();
        String evidence = request == null ? null : request.evidenceRef();
        if (currency == null || !Pattern.matches("[A-Z]{3}", currency)) {
            throw new BusinessException("LEGACY_CURRENCY_INVALID", "Use an ISO 4217 uppercase currency.");
        }
        if (evidence == null || evidence.isBlank()) {
            throw new BusinessException("LEGACY_CURRENCY_EVIDENCE_REQUIRED", "Evidence reference is required.");
        }
        if (actorUserId == null) {
            throw new BusinessException("LEGACY_CURRENCY_ACTOR_REQUIRED", "An authenticated reviewer is required.");
        }
        Audit before = audit(rootId);
        if (before.pendingRows() == 0) {
            throw new BusinessException("LEGACY_CURRENCY_REVIEW_NOT_APPLICABLE", "This root has no unknown-currency revenue rows.");
        }
        try {
            // A previous review may have switched constraints to IMMEDIATE in this transaction. Defer again so
            // the V114 trigger checks after the NULL rows are updated, not right after this INSERT (P3-5).
            jdbc.execute("SET CONSTRAINTS ALL DEFERRED");
            jdbc.update("INSERT INTO legacy_revenue_currency_reviews(root_id,currency_code,evidence_ref,actor_user_id) VALUES (?,?,?,?)",
                    rootId, currency, evidence.trim(), actorUserId);
            jdbc.update("UPDATE revenue_ledger SET currency_code=? WHERE complex_id=? AND currency_code IS NULL AND reverses_entry_id IS NULL",
                    currency, rootId);
            jdbc.update("UPDATE revenue_ledger SET currency_code=? WHERE complex_id=? AND currency_code IS NULL AND reverses_entry_id IS NOT NULL",
                    currency, rootId);
            // V114 uses DEFERRABLE INITIALLY DEFERRED triggers. Force them now so a rejection happens
            // inside this catch block instead of after return, where it became a raw 500 (P3-7).
            jdbc.execute("SET CONSTRAINTS ALL IMMEDIATE");
        } catch (DataAccessException failure) {
            log.warn("Legacy currency review rejected root={} currency={}: {}", rootId, currency, failure.getMessage());
            throw new BusinessException("LEGACY_CURRENCY_REVIEW_REJECTED",
                    "The database rejected this currency review: " + failure.getMostSpecificCause().getMessage());
        }
        return audit(rootId);
    }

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
                 ORDER BY created_at DESC, id DESC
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
