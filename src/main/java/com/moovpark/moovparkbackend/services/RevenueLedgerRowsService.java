package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.RevenueResponses.LedgerPage;
import com.moovpark.moovparkbackend.dto.response.RevenueResponses.LedgerRowView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.RevenueLedger;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Locale;

/**
 * TC-E-13: read-only paged rows of revenue_ledger, so an accountant can trace a summary number to its entries.
 * Kept apart from RevenueLedgerServiceImpl (write/aggregate path) so this stays a pure read with one scoping rule.
 */
@Service
@RequiredArgsConstructor
public class RevenueLedgerRowsService {

    static final int MAX_PAGE_SIZE = 100;
    // WHY sentinels instead of null bounds: a null LocalDateTime bind in "(:from IS NULL OR ...)" has no
    // inferable SQL type on PostgreSQL; a wide fixed range keeps the query plain and index-friendly.
    private static final LocalDateTime MIN = LocalDate.of(1970, 1, 1).atStartOfDay();
    private static final LocalDateTime MAX = LocalDate.of(9999, 12, 31).atTime(LocalTime.MAX);

    private final RevenueLedgerRepository ledgerRepository;
    private final PartnerRepository partnerRepository;
    private final CallerContextService callerContextService;

    /** SYSTEM_ADMIN view of one tenant tree; the root must be named explicitly so no call is platform-wide by accident. */
    @Transactional(readOnly = true)
    public LedgerPage forRoot(Integer rootPartnerId, LocalDate from, LocalDate to, String currency, int page, int size) {
        if (rootPartnerId == null) {
            throw new BusinessException("REVENUE_LEDGER_ROOT_REQUIRED", "rootPartnerId is required.");
        }
        var root = partnerRepository.findById(rootPartnerId)
                .orElseThrow(() -> new BusinessException("Partner not found: " + rootPartnerId));
        if (root.getParentId() != null) {
            throw new BusinessException("REVENUE_LEDGER_ROOT_REQUIRED", "rootPartnerId must be a root partner (center/complex).");
        }
        return query(true, rootPartnerId, from, to, currency, page, size);
    }

    /**
     * Tenant view. Scope comes only from the authenticated caller: a root node sees its whole tree,
     * a branch node only its own rows. There is deliberately no partnerId parameter.
     */
    @Transactional(readOnly = true)
    public LedgerPage forCaller(User user, LocalDate from, LocalDate to, String currency, int page, int size) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.persona().isTenant()) {
            throw new ForbiddenException("This account has no tenant revenue ledger.");
        }
        // Route security already limits to owners + ACCOUNTANT; re-checked because other staff roles share tenant personas.
        if (!ctx.isOwner() && ctx.role() != StaffRole.ACCOUNTANT) {
            throw new ForbiddenException("Only owners and accountants can view the revenue ledger.");
        }
        return query(ctx.isRootNode(), ctx.isRootNode() ? ctx.rootId() : ctx.partnerId(), from, to, currency, page, size);
    }

    private LedgerPage query(boolean root, Integer scopeId, LocalDate from, LocalDate to, String currency, int page, int size) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessException("Invalid date range: from=" + from + ", to=" + to);
        }
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException("REVENUE_LEDGER_PAGE_INVALID", "page must be >= 0 and size between 1 and " + MAX_PAGE_SIZE + ".");
        }
        String code = null;
        if (currency != null && !currency.isBlank()) {
            code = currency.trim().toUpperCase(Locale.ROOT);
            if (!code.matches("[A-Z]{3}")) {
                throw new BusinessException("REVENUE_CURRENCY_INVALID", "Use an ISO 4217 currency code such as VND.");
            }
        }
        LocalDateTime fromDt = from == null ? MIN : from.atStartOfDay();
        LocalDateTime toDt = to == null ? MAX : to.atTime(LocalTime.MAX);
        PageRequest pageable = PageRequest.of(page, size);
        Page<RevenueLedger> rows = root
                ? ledgerRepository.pageComplex(scopeId, fromDt, toDt, code, pageable)
                : ledgerRepository.pageZone(scopeId, fromDt, toDt, code, pageable);
        return new LedgerPage(rows.getContent().stream().map(RevenueLedgerRowsService::toView).toList(),
                rows.getNumber(), rows.getSize(), rows.getTotalElements(), rows.getTotalPages());
    }

    private static LedgerRowView toView(RevenueLedger r) {
        // partnerId = the node that made the sale (branch if any, else the root), matching how summaries attribute it.
        Integer partnerId = r.getZoneId() != null ? r.getZoneId() : r.getComplexId();
        return new LedgerRowView(r.getId(), r.getOccurredAt(), r.getSourceType().name(), r.getGrossAmount(),
                r.getCurrencyCode(), partnerId, r.getSourceType().name() + "#" + r.getSourceRefId());
    }
}
