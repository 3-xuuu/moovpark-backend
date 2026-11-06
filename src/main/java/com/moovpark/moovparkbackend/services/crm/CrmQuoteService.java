package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.config.CrmProperties;
import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.ChangeDealStage;
import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.UpdateDeal;
import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.CreateQuote;
import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.QuoteLineInput;
import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.UpdateQuote;
import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.UpsertDiscountPolicy;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.DiscountPolicyView;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.PlanOptionView;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.PublicQuoteLineView;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.PublicQuoteView;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.QuoteApprovalView;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.QuoteDetail;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.QuoteLineView;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.QuotePage;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.QuoteSendResult;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.QuoteView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmDeal;
import com.moovpark.moovparkbackend.models.CrmDiscountPolicy;
import com.moovpark.moovparkbackend.models.CrmQuote;
import com.moovpark.moovparkbackend.models.CrmQuoteApproval;
import com.moovpark.moovparkbackend.models.CrmQuoteLine;
import com.moovpark.moovparkbackend.models.PlanPricing;
import com.moovpark.moovparkbackend.models.SubscriptionPlan;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmBillingCycle;
import com.moovpark.moovparkbackend.models.enums.CrmQuoteApprovalDecision;
import com.moovpark.moovparkbackend.models.enums.CrmQuoteApprovalLevel;
import com.moovpark.moovparkbackend.models.enums.CrmQuoteStatus;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.repositories.CrmAccountRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmDealRepository;
import com.moovpark.moovparkbackend.repositories.CrmDiscountPolicyRepository;
import com.moovpark.moovparkbackend.repositories.CrmQuoteApprovalRepository;
import com.moovpark.moovparkbackend.repositories.CrmQuoteLineRepository;
import com.moovpark.moovparkbackend.repositories.CrmQuoteRepository;
import com.moovpark.moovparkbackend.repositories.CrmQuoteSpecs;
import com.moovpark.moovparkbackend.repositories.PlanPricingRepository;
import com.moovpark.moovparkbackend.repositories.SubscriptionPlanRepository;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Báo giá và duyệt chiết khấu (Phase D).
 *
 * <h3>Giá</h3>
 * <p>Đơn giá lấy từ {@code plan_pricing} đang hiệu lực tại lúc tạo/sửa rồi lưu vào {@link CrmQuoteLine} và
 * {@link CrmQuote#getPricingSnapshot()}. Không đọc lại bảng giá khi hiện báo giá cũ: đổi giá gói hôm nay không được làm
 * đổi con số khách đã nhận. Sales không có trường đơn giá trong yêu cầu.</p>
 *
 * <h3>Duyệt</h3>
 * <ul>
 *   <li>% ≤ khung rep: tự APPROVED, ghi một dòng duyệt AUTO;</li>
 *   <li>% ≤ khung giám đốc: PENDING_L1, giám đốc nước duyệt là xong;</li>
 *   <li>% cao hơn: PENDING_L1, giám đốc duyệt chuyển PENDING_L2, HQ (SYSTEM_ADMIN) duyệt mới APPROVED.</li>
 * </ul>
 * <p>Khung được chốt vào snapshot lúc submit, nên policy đổi giữa lúc chờ duyệt không làm đổi đường duyệt của báo giá
 * đang bay. Không ai tự duyệt báo giá của mình.</p>
 *
 * <h3>Vòng đời</h3>
 * <p>DRAFT sửa được; APPROVED bị sửa thì về DRAFT và phải duyệt lại; PENDING/SENT/đã đóng không sửa. Khách chấp nhận
 * trên link ký làm deal WON với giá trị bằng tổng báo giá. Mọi bước ghi {@link CrmAuditService}.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmQuoteService {

    private static final int MAX_PAGE_SIZE = 100;

    private final CrmQuoteRepository quoteRepository;
    private final CrmQuoteLineRepository lineRepository;
    private final CrmQuoteApprovalRepository approvalRepository;
    private final CrmDiscountPolicyRepository policyRepository;
    private final SubscriptionPlanRepository planRepository;
    private final PlanPricingRepository pricingRepository;
    private final CrmDealRepository dealRepository;
    private final CrmAccountRepository accountRepository;
    private final CrmContactRepository contactRepository;
    private final CrmDealService dealService;
    private final CrmCommissionService commissionService;
    private final CrmAuditService auditService;
    private final CrmNotificationService notificationService;
    private final CrmManagers managers;
    private final EntityManager em;
    private final CrmMarkets markets;
    private final CrmScopeService scopeService;
    private final CrmQuoteTokenService tokenService;
    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;

    @org.springframework.beans.factory.annotation.Value("${app.crm.mail.sender-identity:}")
    private String senderIdentity;

    // ───────────────────────── Đọc ─────────────────────────

    /** Danh sách báo giá trong phạm vi, lọc thêm theo trạng thái/deal/nước/người tạo/từ khoá. */
    @Transactional(readOnly = true)
    public QuotePage list(CrmScope scope, CrmQuoteStatus status, Integer dealId, String country, Integer createdBy,
                          String q, int page, int size) {
        Specification<CrmQuote> spec = CrmQuoteSpecs.visibleTo(scope);
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (dealId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("dealId"), dealId));
        }
        if (country != null && !country.isBlank()) {
            String cc = country.trim().toUpperCase(java.util.Locale.ROOT);
            spec = spec.and((root, query, cb) -> cb.equal(root.get("country"), cc));
        }
        if (createdBy != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("createdBy"), createdBy));
        }
        String keyword = q == null || q.isBlank() ? null : q.trim().toLowerCase(java.util.Locale.ROOT);
        if (keyword != null) {
            String like = "%" + keyword + "%";
            Integer numeric = null;
            String numericToken = keyword.startsWith("deal #") ? keyword.substring(6).trim()
                    : keyword.startsWith("deal#") ? keyword.substring(5).trim()
                    : keyword.startsWith("#") ? keyword.substring(1).trim() : keyword;
            try {
                numeric = Integer.valueOf(numericToken);
            } catch (NumberFormatException ignored) {
                // q chữ: chỉ tìm quoteNo + tên account/contact/deal
            }
            Integer dealNumber = numeric;
            spec = spec.and((root, query, cb) -> {
                var dealIds = query.subquery(Integer.class);
                var deal = dealIds.from(CrmDeal.class);
                var account = deal.join("account", jakarta.persistence.criteria.JoinType.LEFT);
                var contact = deal.join("primaryContact", jakarta.persistence.criteria.JoinType.LEFT);
                var nameMatch = cb.or(
                        cb.like(cb.lower(account.get("name")), like),
                        cb.like(cb.lower(contact.get("contactName")), like),
                        cb.like(cb.lower(contact.get("centerName")), like));
                if (dealNumber != null) nameMatch = cb.or(nameMatch, cb.equal(deal.get("id"), dealNumber));
                dealIds.select(deal.get("id")).where(nameMatch);
                return cb.or(cb.like(cb.lower(root.get("quoteNo")), like),
                        root.get("dealId").in(dealIds));
            });
        }
        Page<CrmQuote> result = quoteRepository.findAll(spec, PageRequest.of(Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE), Sort.by(Sort.Direction.DESC, "createdAt", "id")));
        return new QuotePage(result.getContent().stream().map(quote -> view(quote, scope, false)).toList(),
                result.getTotalElements(), result.getNumber(), result.getSize());
    }

    @Transactional(readOnly = true)
    public QuoteDetail detail(CrmQuote quote, CrmScope scope) {
        return detailOf(quoteRepository.findWithNamesById(quote.getId()).orElse(quote), scope);
    }

    /** Admin xem toàn bộ khung, kể cả khung chưa dùng. */
    @Transactional(readOnly = true)
    public List<DiscountPolicyView> policies() {
        return policyRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .map(CrmQuoteService::policyView).toList();
    }

    /**
     * Catalog gói cho form báo giá: mỗi gói trả dòng THÁNG và NĂM nếu đang có giá hiệu lực, theo tiền tệ của nước.
     * Chỉ đọc; không dùng endpoint admin subscription để sales không cần quyền quản trị gói.
     */
    @Transactional(readOnly = true)
    public List<PlanOptionView> planOptions(String country) {
        String cc = country == null || country.isBlank() ? "VN" : country.trim().toUpperCase(java.util.Locale.ROOT);
        String currency = CurrencyResolver.resolveSubscriptionCurrency(cc);
        List<SubscriptionPlan> plans = planRepository.findAllActiveOrdered();
        if (plans.isEmpty()) return List.of();
        List<Integer> ids = plans.stream().map(SubscriptionPlan::getId).toList();
        Map<Integer, PlanPricing> pricings = pricingRepository.findActiveByPlanIds(ids, LocalDateTime.now());
        List<PlanOptionView> options = new ArrayList<>();
        for (SubscriptionPlan plan : plans) {
            PlanPricing pricing = pricings.get(plan.getId());
            if (pricing == null) continue;
            options.add(new PlanOptionView(plan.getId(), plan.getCode(), plan.getDisplayName(),
                    CrmBillingCycle.MONTHLY, mainUnits(pricing.discountedBase(currency), currency), currency,
                    pricing.getValidFrom(), pricing.getValidTo()));
            options.add(new PlanOptionView(plan.getId(), plan.getCode(), plan.getDisplayName(),
                    CrmBillingCycle.YEARLY, mainUnits(pricing.discountedYearly(currency), currency), currency,
                    pricing.getValidFrom(), pricing.getValidTo()));
        }
        return options;
    }

    private static BigDecimal mainUnits(long amount, String currency) {
        BigDecimal value = BigDecimal.valueOf(amount);
        return ("VND".equalsIgnoreCase(currency) ? value : value.movePointLeft(2)).setScale(2, RoundingMode.HALF_UP);
    }

    // ───────────────────────── Tạo / sửa ─────────────────────────

    /** Controller dùng để trả 200 cho replay thay vì 201 như vừa tạo mới. Kết quả quyết định trong cùng transaction. */
    public record CreateResult(boolean created, QuoteDetail detail) {}

    /** Giữ API tiện cho test/caller cũ; controller dùng {@link #createOrReplay} để biết 200/201. */
    @Transactional
    public QuoteDetail create(CrmDeal deal, CreateQuote request, Integer actorUserId) {
        return createOrReplay(deal, request, actorUserId).detail();
    }

    /** Tạo báo giá nháp, hoặc trả bản cũ nếu cùng {@code clientRequestId}. Giá và khung chiết khấu chụp ngay tại đây. */
    @Transactional
    public CreateResult createOrReplay(CrmDeal deal, CreateQuote request, Integer actorUserId) {
        String requestId = cleanClientRequest(request.clientRequestId());
        if (requestId != null) {
            // Cùng idempotency key: khoá theo key rồi trả báo giá cũ. Double-click không tạo thêm quote/số.
            jdbcTemplate.queryForList("SELECT pg_advisory_xact_lock(hashtext(?)::bigint)", requestId);
            var existing = quoteRepository.findByClientRequestId(requestId);
            if (existing.isPresent()) {
                if (!existing.get().getDealId().equals(deal.getId())) {
                    throw new ConflictException("CRM_QUOTE_IDEMPOTENCY_MISMATCH",
                            "clientRequestId này đã dùng cho một báo giá của deal khác");
                }
                return new CreateResult(false, detailOf(existing.get(), null));
            }
        }
        requireValidUntil(request.validUntil());
        PriceResult priced = price(request.lines(), deal.getCountry(), deal.getCurrency());
        BigDecimal discount = discount(request.discountPct());
        int year = LocalDate.now(clock).getYear();
        String quoteNo = nextQuoteNo(deal.getCountry(), year);

        CrmQuote quote = quoteRepository.save(CrmQuote.builder()
                .dealId(deal.getId())
                .quoteNo(quoteNo)
                .quoteYear(year)
                .country(deal.getCountry())
                .currency(deal.getCurrency())
                .discountPct(discount)
                .subtotal(priced.subtotal())
                .total(totalOf(priced.subtotal(), discount))
                .note(cleanNote(request.note()))
                .clientRequestId(requestId)
                .validUntil(request.validUntil())
                .pricingSnapshot(priced.snapshot())
                .status(CrmQuoteStatus.DRAFT)
                .createdBy(actorUserId)
                .build());
        saveLines(quote, priced.lines());
        audit(CrmAuditService.QUOTE_CREATED, actorUserId, quote,
                Map.of("quoteId", quote.getId(), "dealId", deal.getId(), "status", quote.getStatus().name(),
                        "discountPct", discount));
        return new CreateResult(true, detailOf(quote, null));
    }

    /**
     * Sửa nội dung và tính lại giá. Chỉ DRAFT hoặc APPROVED: báo giá APPROVED bị sửa thì về DRAFT, vì con số đã đổi thì
     * chữ ký duyệt cũ không còn nghĩa. PENDING không sửa được để người duyệt không duyệt nhầm bản đã đổi.
     *
     * <p>Khoá dòng trong transaction: request submit/duyệt/gửi xen giữa không thể ghi đè trạng thái hoặc số tiền vừa đọc.</p>
     */
    @Transactional
    public QuoteDetail update(Integer quoteId, UpdateQuote request, Integer actorUserId, CrmScope scope) {
        CrmQuote quote = requireLocked(quoteId);
        if (!Objects.equals(quote.getCreatedBy(), actorUserId) && !scope.admin()) {
            throw new ForbiddenException("Chỉ người tạo báo giá hoặc admin được sửa báo giá");
        }
        if (request.expectedRevision() != null && !Objects.equals(request.expectedRevision(), quote.getRevision())) {
            throw new ConflictException("CRM_QUOTE_REVISION_CONFLICT",
                    "Báo giá đã được sửa bởi người khác (revision hiện tại " + quote.getRevision() + ")");
        }
        if (quote.getStatus() != CrmQuoteStatus.DRAFT && quote.getStatus() != CrmQuoteStatus.APPROVED) {
            throw new ConflictException("CRM_QUOTE_NOT_EDITABLE",
                    "Báo giá vừa đổi trạng thái, không sửa được nữa. Hãy tải lại");
        }
        CrmDeal deal = dealRepository.findById(quote.getDealId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy deal của báo giá " + quote.getDealId()));
        requireValidUntil(request.validUntil());
        PriceResult priced = price(request.lines(), quote.getCountry(), quote.getCurrency());
        BigDecimal discount = discount(request.discountPct());

        BigDecimal oldTotal = quote.getTotal();
        Integer oldRevision = quote.getRevision();
        CrmQuoteStatus previous = quote.getStatus();
        quote.setDiscountPct(discount);
        quote.setSubtotal(priced.subtotal());
        quote.setTotal(totalOf(priced.subtotal(), discount));
        quote.setNote(cleanNote(request.note()));
        quote.setValidUntil(request.validUntil());
        quote.setPricingSnapshot(priced.snapshot());
        quote.setRevision(oldRevision == null ? 2 : oldRevision + 1);
        // Sửa bản đã duyệt: rút chữ ký duyệt cũ khỏi trạng thái, lịch sử vẫn nằm ở crm_quote_approvals để kiểm toán.
        quote.setStatus(CrmQuoteStatus.DRAFT);
        quote.setSentAt(null);
        quote.setAcceptedAt(null);
        quote.setRejectedAt(null);
        quote.setExpiredAt(null);
        quote.setDocumentSnapshot(null);
        quoteRepository.saveAndFlush(quote);
        lineRepository.deleteByQuoteId(quote.getId());
        lineRepository.flush();
        saveLines(quote, priced.lines());

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("quoteId", quote.getId());
        detail.put("fromStatus", previous.name());
        detail.put("status", quote.getStatus().name());
        detail.put("oldTotal", oldTotal);
        detail.put("newTotal", quote.getTotal());
        detail.put("oldRevision", oldRevision);
        detail.put("newRevision", quote.getRevision());
        detail.put("dealId", deal.getId());
        audit(CrmAuditService.QUOTE_UPDATED, actorUserId, quote, detail);
        return detailOf(quote, scope);
    }

    // ───────────────────────── Duyệt ─────────────────────────

    /**
     * Chuyển nháp sang bước duyệt. Khung lấy tại đây và ghi vào snapshot: policy đổi sau đó không đổi đường duyệt của báo
     * giá đang chờ, tránh chuyện giám đốc duyệt xong mới phát hiện mức vượt khung vì admin vừa sửa policy.
     */
    @Transactional
    public QuoteDetail submit(Integer quoteId, User actor) {
        CrmQuote quote = requireLocked(quoteId);
        if (quote.getStatus() != CrmQuoteStatus.DRAFT) {
            throw new ConflictException("CRM_QUOTE_NOT_DRAFT", "Báo giá vừa đổi trạng thái, chỉ bản nháp mới gửi duyệt được");
        }
        List<CrmQuoteLine> lines = lineRepository.findByQuoteIdOrderBySortOrderAscIdAsc(quote.getId());
        if (lines.isEmpty()) {
            throw new BusinessException("CRM_QUOTE_EMPTY", "Báo giá phải có ít nhất một dòng");
        }
        if (quote.getValidUntil().isBefore(LocalDate.now(clock))) {
            throw new BusinessException("CRM_QUOTE_VALID_UNTIL_PAST", "Hạn hiệu lực của báo giá đã qua");
        }
        Limits limits = limitsFor(quote, lines);
        quote.setPricingSnapshot(withApprovalLimits(quote.getPricingSnapshot(), limits));

        CrmQuoteStatus next;
        if (quote.getDiscountPct().compareTo(limits.repMaxPct()) <= 0) {
            next = CrmQuoteStatus.APPROVED;
        } else {
            next = CrmQuoteStatus.PENDING_L1;
        }
        quote.setStatus(next);
        quote.setSubmittedAt(LocalDateTime.now(clock));
        quoteRepository.saveAndFlush(quote);
        audit(CrmAuditService.QUOTE_SUBMITTED, actor.getId(), quote,
                Map.of("quoteId", quote.getId(), "discountPct", quote.getDiscountPct(), "nextStatus", next.name(),
                        "repMaxPct", limits.repMaxPct(), "managerMaxPct", limits.managerMaxPct()));

        if (next == CrmQuoteStatus.APPROVED) {
            approvalRepository.save(approval(quote, CrmQuoteApprovalLevel.AUTO, CrmQuoteApprovalDecision.APPROVED,
                    null, "Trong khung chiết khấu của rep"));
            audit(CrmAuditService.QUOTE_APPROVED_AUTO, actor.getId(), quote,
                    Map.of("quoteId", quote.getId(), "discountPct", quote.getDiscountPct(),
                            "repMaxPct", limits.repMaxPct()));
        } else {
            notifyApprovers(quote, CrmQuoteApprovalLevel.L1, Set.of(actor.getId()));
        }
        return detailOf(quote, scopeService.of(actor));
    }

    /** Giám đốc nước duyệt L1; HQ duyệt L2. Không ai duyệt báo giá do chính mình tạo, L2 phải khác người duyệt L1. */
    @Transactional
    public QuoteDetail approve(Integer quoteId, User approver, CrmScope scope, String reason) {
        CrmQuote quote = requireLocked(quoteId);
        if (!quote.getStatus().pending()) {
            throw new ConflictException("CRM_QUOTE_NOT_PENDING", "Báo giá vừa đổi trạng thái, không còn chờ duyệt");
        }
        CrmQuoteApprovalLevel level = quote.getStatus() == CrmQuoteStatus.PENDING_L1
                ? CrmQuoteApprovalLevel.L1 : CrmQuoteApprovalLevel.L2;
        requireCanDecide(quote, approver, scope, level);
        if (level == CrmQuoteApprovalLevel.L2) requireDifferentL2Approver(quote, approver);

        approvalRepository.save(approval(quote, level, CrmQuoteApprovalDecision.APPROVED, approver.getId(),
                clean(reason)));
        Limits limits = limitsOf(quote);
        if (level == CrmQuoteApprovalLevel.L1 && quote.getDiscountPct().compareTo(limits.managerMaxPct()) > 0) {
            quote.setStatus(CrmQuoteStatus.PENDING_L2);
        } else {
            quote.setStatus(CrmQuoteStatus.APPROVED);
        }
        quoteRepository.saveAndFlush(quote);

        audit(level == CrmQuoteApprovalLevel.L1 ? CrmAuditService.QUOTE_APPROVED_L1 : CrmAuditService.QUOTE_APPROVED_L2,
                approver.getId(), quote, Map.of("quoteId", quote.getId(), "status", quote.getStatus().name(),
                        "discountPct", quote.getDiscountPct(), "revision", quote.getRevision()));
        if (quote.getStatus() == CrmQuoteStatus.PENDING_L2) {
            notifyApprovers(quote, CrmQuoteApprovalLevel.L2, Set.of(approver.getId()));
        }
        return detailOf(quote, scope);
    }

    @Transactional
    public QuoteDetail reject(Integer quoteId, User approver, CrmScope scope, String reason) {
        CrmQuote quote = requireLocked(quoteId);
        if (!quote.getStatus().pending()) {
            throw new ConflictException("CRM_QUOTE_NOT_PENDING", "Báo giá vừa đổi trạng thái, không còn chờ duyệt");
        }
        String cleanReason = clean(reason);
        if (cleanReason == null) {
            throw new BusinessException("CRM_QUOTE_REJECT_REASON_REQUIRED", "Từ chối báo giá phải ghi lý do");
        }
        CrmQuoteApprovalLevel level = quote.getStatus() == CrmQuoteStatus.PENDING_L1
                ? CrmQuoteApprovalLevel.L1 : CrmQuoteApprovalLevel.L2;
        requireCanDecide(quote, approver, scope, level);
        if (level == CrmQuoteApprovalLevel.L2) requireDifferentL2Approver(quote, approver);

        approvalRepository.save(approval(quote, level, CrmQuoteApprovalDecision.REJECTED, approver.getId(), cleanReason));
        quote.setStatus(CrmQuoteStatus.REJECTED);
        quote.setRejectedAt(LocalDateTime.now(clock));
        quoteRepository.saveAndFlush(quote);
        audit(CrmAuditService.QUOTE_REJECTED, approver.getId(), quote,
                Map.of("quoteId", quote.getId(), "reason", cleanReason, "level", level.name(),
                        "revision", quote.getRevision()));
        return detailOf(quote, scope);
    }

    // ───────────────────────── Gửi / khách quyết định ─────────────────────────

    /** Chốt link ký rồi chuyển SENT. Chưa gửi email thật: slice này chỉ trả link cho web/composer dùng tiếp. */
    @Transactional
    public QuoteSendResult send(Integer quoteId, User actor) {
        CrmQuote quote = requireLocked(quoteId);
        if (quote.getStatus() == CrmQuoteStatus.SENT) {
            // Gửi lại/lấy lại link sau khi mất response: token HMAC của cùng quote là tất định, không đổi nội dung.
            if (quote.getValidUntil().isBefore(LocalDate.now(clock))) {
                throw new BusinessException("CRM_QUOTE_EXPIRED", "Báo giá đã quá hạn hiệu lực, không gửi được");
            }
            String existingToken = tokenService.token(quote.getId());
            return new QuoteSendResult(tokenService.url(existingToken), existingToken);
        }
        if (quote.getStatus() != CrmQuoteStatus.APPROVED) {
            throw new ConflictException("CRM_QUOTE_NOT_SENDABLE",
                    "Báo giá vừa đổi trạng thái, chỉ bản đã duyệt hoặc đã gửi mới lấy được link");
        }
        if (quote.getValidUntil().isBefore(LocalDate.now(clock))) {
            throw new BusinessException("CRM_QUOTE_EXPIRED", "Báo giá đã quá hạn hiệu lực, không gửi được");
        }
        Map<String, Object> documentSnapshot = captureDocumentSnapshot(quote);
        // Tạo token TRƯỚC khi đổi trạng thái: thiếu khoá thì request hỏng mà báo giá vẫn nguyên APPROVED để sửa cấu hình.
        String token = tokenService.token(quote.getId());
        String url = tokenService.url(token);
        quote.setDocumentSnapshot(documentSnapshot);
        quote.setStatus(CrmQuoteStatus.SENT);
        quote.setSentAt(LocalDateTime.now(clock));
        quoteRepository.saveAndFlush(quote);
        audit(CrmAuditService.QUOTE_SENT, actor.getId(), quote,
                Map.of("quoteId", quote.getId(), "quoteNo", quote.getQuoteNo(), "revision", quote.getRevision()));
        return new QuoteSendResult(url, token);
    }

    /** Trang công khai cho khách. Token sai và báo giá chưa gửi trả cùng một lỗi 404 để không dò được id. */
    @Transactional
    public PublicQuoteView publicView(String token) {
        CrmQuote quote = byToken(token);
        if (quote.getStatus() == CrmQuoteStatus.SENT && expired(quote)) {
            if (!markExpired(quote, contactIdOf(quote))) {
                // Người khác vừa đổi trạng thái giữa lúc đọc và UPDATE có điều kiện: buộc đọc lại entity đang quản lý.
                em.refresh(quote);
            }
        }
        if (!visibleToCustomer(quote.getStatus())) {
            throw new ResourceNotFoundException("Không tìm thấy báo giá");
        }
        return publicViewOf(quote);
    }

    /** Khách đồng ý: báo giá ACCEPTED và deal chuyển WON, giá trị deal bằng tổng báo giá. */
    @Transactional
    public PublicQuoteView accept(String token) {
        CrmQuote quote = requireCustomerDecision(token);
        // Bấm lại đúng thao tác đã xảy ra: trả 200 cùng trạng thái. Đã từ chối/hết hạn thì 409, không giả vờ accept.
        if (quote.getStatus() == CrmQuoteStatus.ACCEPTED) return publicViewOf(quote);
        if (quote.getStatus() != CrmQuoteStatus.SENT) {
            throw new ConflictException("CRM_QUOTE_ALREADY_DECIDED", "Báo giá đã được quyết định trước đó");
        }
        CrmDeal deal = dealRepository.findById(quote.getDealId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy deal của báo giá " + quote.getDealId()));
        if (deal.getStage() == CrmStage.WON) {
            var accepted = quoteRepository.findFirstByDealIdAndStatusOrderByAcceptedAtDescIdDesc(
                    deal.getId(), CrmQuoteStatus.ACCEPTED);
            if (accepted.isPresent() && !accepted.get().getId().equals(quote.getId())) {
                throw new ConflictException("CRM_QUOTE_DEAL_ALREADY_WON",
                        "Deal đã chốt bằng báo giá " + accepted.get().getQuoteNo() + ", không nhận thêm báo giá khác");
            }
        }
        quote.setStatus(CrmQuoteStatus.ACCEPTED);
        quote.setAcceptedAt(LocalDateTime.now(clock));
        quoteRepository.saveAndFlush(quote);

        if (deal.getStage() == CrmStage.WON) {
            // Deal đã WON từ trước và chưa có báo giá nào được chấp nhận: cập nhật giá trị theo báo giá khách vừa nhận. Kế toán đã
            // xác nhận thu thì giá trị chốt bị khoá: bỏ qua bước này (khách vẫn chấp nhận được), không để việc sửa giá trị làm
            // 409 và huỷ luôn lần chấp nhận của khách với thông báo nội bộ.
            if (!commissionService.isValueLocked(deal.getId())) {
                dealService.update(deal, new UpdateDeal(quote.getTotal(), null, false));
            }
        } else {
            dealService.changeStage(quote.getDealId(),
                    new ChangeDealStage(CrmStage.WON, null, null, null, quote.getTotal()), null);
        }
        audit(CrmAuditService.QUOTE_ACCEPTED, null, quote,
                Map.of("quoteId", quote.getId(), "dealId", quote.getDealId(), "total", quote.getTotal()));
        return publicViewOf(quote);
    }

    /** Khách từ chối trên link: không phải quyết định duyệt nội bộ nên không ghi vào bảng approval. */
    @Transactional
    public PublicQuoteView rejectByCustomer(String token, String reason) {
        CrmQuote quote = requireCustomerDecision(token);
        if (quote.getStatus() == CrmQuoteStatus.REJECTED) return publicViewOf(quote);
        if (quote.getStatus() != CrmQuoteStatus.SENT) {
            throw new ConflictException("CRM_QUOTE_ALREADY_DECIDED", "Báo giá đã được quyết định trước đó");
        }
        String cleanReason = clean(reason);
        quote.setStatus(CrmQuoteStatus.REJECTED);
        quote.setRejectedAt(LocalDateTime.now(clock));
        quoteRepository.saveAndFlush(quote);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("quoteId", quote.getId());
        detail.put("dealId", quote.getDealId());
        if (cleanReason != null) detail.put("reason", cleanReason);
        audit(CrmAuditService.QUOTE_CUSTOMER_REJECTED, null, quote, detail);
        return publicViewOf(quote);
    }

    // ───────────────────────── Khung chiết khấu ─────────────────────────

    /** Admin đặt/sửa khung. Cùng cặp (nước, gói) sửa dòng cũ, không tạo trùng. */
    @Transactional
    public DiscountPolicyView upsertPolicy(UpsertDiscountPolicy request, Integer actorUserId) {
        String country = request.country() == null || request.country().isBlank()
                ? null : request.country().trim().toUpperCase(java.util.Locale.ROOT);
        if (request.planId() != null && !planRepository.existsById(request.planId())) {
            throw new BusinessException("CRM_DISCOUNT_PLAN_NOT_FOUND", "Gói của khung chiết khấu không tồn tại");
        }
        BigDecimal rep = discount(request.repMaxPct());
        BigDecimal manager = discount(request.managerMaxPct());
        if (rep.compareTo(manager) > 0) {
            throw new BusinessException("CRM_DISCOUNT_POLICY_ORDER",
                    "Khung giám đốc phải lớn hơn hoặc bằng khung rep");
        }
        // Hai admin lưu cùng cặp (nước, gói) phải xếp hàng: partial unique index không bắt được find-then-insert song song.
        jdbcTemplate.query("SELECT pg_advisory_xact_lock(hashtext('crm.discount.policy'), hashtext(?))",
                ps -> ps.setString(1, country + ":" + request.planId()), rs -> null);
        CrmDiscountPolicy policy = policyRepository.findExact(country, request.planId())
                .orElseGet(() -> CrmDiscountPolicy.builder().country(country).planId(request.planId()).build());
        policy.setRepMaxPct(rep);
        policy.setManagerMaxPct(manager);
        policyRepository.saveAndFlush(policy);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("policyId", policy.getId());
        detail.put("country", country);
        detail.put("planId", request.planId());
        detail.put("repMaxPct", rep);
        detail.put("managerMaxPct", manager);
        auditService.record(CrmAuditService.DISCOUNT_POLICY_CHANGED, actorUserId, null, null, detail);
        return policyView(policy);
    }

    // ───────────────────────── Giá và snapshot ─────────────────────────

    private record PricedLine(SubscriptionPlan plan, CrmBillingCycle cycle, int quantity, BigDecimal unitPrice,
                              BigDecimal lineTotal, Integer pricingId, BigDecimal pricingDiscountPct) {}

    private record PriceResult(List<PricedLine> lines, BigDecimal subtotal, Map<String, Object> snapshot) {}

    private record Limits(BigDecimal repMaxPct, BigDecimal managerMaxPct) {}

    /** Kết quả một lô expiry: số dòng quét và số dòng thực sự đổi trạng thái (có thể lệch do race). */
    public record ExpiryBatch(int scanned, int changed) {}

    /**
     * Chụp giá cho toàn bộ dòng. Một câu cho tất cả gói và pricing để không N+1; gói không có giá đang hiệu lực bị từ chối
     * thay vì lặng lẽ lấy giá cũ.
     */
    private PriceResult price(List<QuoteLineInput> inputs, String country, String currency) {
        if (inputs == null || inputs.isEmpty()) {
            throw new BusinessException("CRM_QUOTE_EMPTY", "Báo giá phải có ít nhất một dòng");
        }
        Set<Integer> planIds = new HashSet<>();
        Set<String> seen = new HashSet<>();
        for (QuoteLineInput input : inputs) {
            if (input == null || input.planId() == null || input.billingCycle() == null || input.quantity() == null) {
                throw new BusinessException("CRM_QUOTE_LINE_INVALID", "Dòng báo giá phải có gói, chu kỳ và số lượng");
            }
            if (input.quantity() <= 0) {
                throw new BusinessException("CRM_QUOTE_QUANTITY_INVALID", "Số lượng phải lớn hơn 0");
            }
            if (input.quantity() > 100000) {
                throw new BusinessException("CRM_QUOTE_QUANTITY_INVALID", "Số lượng vượt mức tối đa 100000");
            }
            String key = input.planId() + ":" + input.billingCycle().name();
            if (!seen.add(key)) {
                throw new BusinessException("CRM_QUOTE_LINE_DUPLICATE",
                        "Một gói chỉ được xuất hiện một lần cho mỗi chu kỳ trong báo giá");
            }
            planIds.add(input.planId());
        }

        Map<Integer, SubscriptionPlan> plans = new HashMap<>();
        for (SubscriptionPlan plan : planRepository.findAllById(planIds)) plans.put(plan.getId(), plan);
        Map<Integer, PlanPricing> pricings = pricingRepository.findActiveByPlanIds(planIds, LocalDateTime.now());

        List<PricedLine> lines = new ArrayList<>();
        List<Map<String, Object>> snapLines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (QuoteLineInput input : inputs) {
            SubscriptionPlan plan = plans.get(input.planId());
            if (plan == null || !Boolean.TRUE.equals(plan.getIsActive())) {
                throw new BusinessException("CRM_QUOTE_PLAN_NOT_FOUND", "Gói " + input.planId() + " không tồn tại hoặc đã ngừng bán");
            }
            PlanPricing pricing = pricings.get(input.planId());
            if (pricing == null) {
                throw new BusinessException("CRM_QUOTE_NO_ACTIVE_PRICING",
                        "Gói " + plan.getCode() + " chưa có bảng giá đang hiệu lực");
            }
            long minor = input.billingCycle() == CrmBillingCycle.MONTHLY
                    ? pricing.discountedBase(currency) : pricing.discountedYearly(currency);
            // plan_pricing lưu USD bằng cent, VND bằng đồng. Quote/deal lưu đơn vị chính (USD/VND) để deal.value không lệch 100x.
            BigDecimal unitPrice = "VND".equalsIgnoreCase(currency)
                    ? BigDecimal.valueOf(minor) : BigDecimal.valueOf(minor).movePointLeft(2);
            unitPrice = unitPrice.setScale(2, RoundingMode.HALF_UP);
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(input.quantity())).setScale(2, RoundingMode.HALF_UP);
            subtotal = subtotal.add(lineTotal);
            lines.add(new PricedLine(plan, input.billingCycle(), input.quantity(), unitPrice, lineTotal,
                    pricing.getId(), pricing.getDiscountPercent()));

            Map<String, Object> snap = new LinkedHashMap<>();
            snap.put("planId", plan.getId());
            snap.put("planCode", plan.getCode());
            snap.put("planName", plan.getDisplayName());
            snap.put("pricingId", pricing.getId());
            snap.put("billingCycle", input.billingCycle().name());
            snap.put("quantity", input.quantity());
            snap.put("pricingDiscountPercent", pricing.getDiscountPercent());
            snap.put("unitPrice", unitPrice);
            snap.put("lineTotal", lineTotal);
            snapLines.add(snap);
        }
        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);

        Limits limits = limitsFor(country, planIds);
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("capturedAt", LocalDateTime.now(clock).toString());
        snapshot.put("currency", currency);
        snapshot.put("repMaxPct", limits.repMaxPct());
        snapshot.put("managerMaxPct", limits.managerMaxPct());
        snapshot.put("lines", snapLines);
        return new PriceResult(lines, subtotal, snapshot);
    }

    /**
     * Cấp số kế tiếp cho cặp nước/năm, giữ khoá dòng tới lúc transaction commit. Hai người tạo cùng nước/năm xếp hàng ở
     * {@code FOR UPDATE}; rollback thì cả UPDATE lẫn quote cùng mất nên số không bị tiêu.
     *
     * <p>WHY không dùng sequence chung: số phải bắt đầu lại theo từng nước/năm (VN/2026 0001, SG/2026 0001). Bảng đếm
     * theo cặp khoá làm đúng việc đó mà vẫn an toàn khi chạy song song.</p>
     */
    private String nextQuoteNo(String country, int year) {
        jdbcTemplate.update("""
                INSERT INTO crm_quote_counters (country, quote_year, last_no) VALUES (?, ?, 0)
                ON CONFLICT (country, quote_year) DO NOTHING
                """, country, year);
        Integer last = jdbcTemplate.queryForObject("""
                SELECT last_no FROM crm_quote_counters WHERE country = ? AND quote_year = ? FOR UPDATE
                """, Integer.class, country, year);
        int next = (last == null ? 0 : last) + 1;
        jdbcTemplate.update("""
                UPDATE crm_quote_counters SET last_no = ? WHERE country = ? AND quote_year = ?
                """, next, country, year);
        return "Q-%s-%d-%04d".formatted(country, year, next);
    }

    private void saveLines(CrmQuote quote, List<PricedLine> lines) {
        int order = 0;
        for (PricedLine line : lines) {
            lineRepository.save(CrmQuoteLine.builder()
                    .quoteId(quote.getId())
                    .planId(line.plan().getId())
                    .planCode(line.plan().getCode())
                    .planName(line.plan().getDisplayName())
                    .billingCycle(line.cycle())
                    .quantity(line.quantity())
                    .unitPrice(line.unitPrice())
                    .lineTotal(line.lineTotal())
                    .sortOrder(order++)
                    .build());
        }
    }

    private BigDecimal totalOf(BigDecimal subtotal, BigDecimal discountPct) {
        BigDecimal multiplier = BigDecimal.ONE.subtract(discountPct.divide(BigDecimal.valueOf(100)));
        return subtotal.multiply(multiplier).setScale(2, RoundingMode.HALF_UP);
    }

    /** Khung chặt nhất trong các gói của báo giá: báo giá nhiều gói không được lách qua gói có khung rộng. */
    private Limits limitsFor(String country, Set<Integer> planIds) {
        if (planIds == null || planIds.isEmpty()) return new Limits(BigDecimal.ZERO, BigDecimal.ZERO);
        String key = country == null ? null : country.trim().toUpperCase(java.util.Locale.ROOT);
        List<CrmDiscountPolicy> candidates = policyRepository.findApplicableForPlans(key, planIds);
        BigDecimal rep = null;
        BigDecimal manager = null;
        for (Integer planId : planIds) {
            Limits one = limitsForPlan(planId, candidates);
            rep = rep == null ? one.repMaxPct() : rep.min(one.repMaxPct());
            manager = manager == null ? one.managerMaxPct() : manager.min(one.managerMaxPct());
        }
        return new Limits(rep == null ? BigDecimal.ZERO : rep, manager == null ? BigDecimal.ZERO : manager);
    }

    /** Chọn dòng cụ thể nhất trong bộ policy đã nạp một lần: (nước,gói) > (nước,mọi gói) > (toàn cầu,gói) > (toàn cầu,mọi gói). */
    private static Limits limitsForPlan(Integer planId, List<CrmDiscountPolicy> candidates) {
        CrmDiscountPolicy best = null;
        int bestScore = -1;
        for (CrmDiscountPolicy policy : candidates) {
            if (policy.getPlanId() != null && !policy.getPlanId().equals(planId)) continue;
            int score = (policy.getCountry() == null ? 0 : 2) + (policy.getPlanId() == null ? 0 : 1);
            if (score > bestScore || (score == bestScore && best != null
                    && policy.getRepMaxPct().compareTo(best.getRepMaxPct()) < 0)) {
                best = policy;
                bestScore = score;
            }
        }
        return best == null ? new Limits(BigDecimal.ZERO, BigDecimal.ZERO)
                : new Limits(best.getRepMaxPct(), best.getManagerMaxPct());
    }

    private Limits limitsFor(CrmQuote quote, List<CrmQuoteLine> lines) {
        Set<Integer> planIds = new HashSet<>();
        for (CrmQuoteLine line : lines) planIds.add(line.getPlanId());
        return limitsFor(quote.getCountry(), planIds);
    }

    /** Đọc khung đã chốt lúc submit; snapshot cũ/thiếu thì tính lại từ policy hiện tại. */
    @SuppressWarnings("unchecked")
    private Limits limitsOf(CrmQuote quote) {
        Object raw = quote.getPricingSnapshot() == null ? null : quote.getPricingSnapshot().get("approvalLimits");
        if (raw instanceof Map<?, ?> map) {
            return new Limits(decimal(map.get("repMaxPct")), decimal(map.get("managerMaxPct")));
        }
        return limitsFor(quote, lineRepository.findByQuoteIdOrderBySortOrderAscIdAsc(quote.getId()));
    }

    private Map<String, Object> withApprovalLimits(Map<String, Object> snapshot, Limits limits) {
        Map<String, Object> next = snapshot == null ? new LinkedHashMap<>() : new LinkedHashMap<>(snapshot);
        Map<String, Object> approval = new LinkedHashMap<>();
        approval.put("repMaxPct", limits.repMaxPct());
        approval.put("managerMaxPct", limits.managerMaxPct());
        next.put("approvalLimits", approval);
        return next;
    }

    private static BigDecimal decimal(Object value) {
        return value == null ? BigDecimal.ZERO : new BigDecimal(value.toString());
    }

    // ───────────────────────── Quyền và thông báo ─────────────────────────

    private void requireCanDecide(CrmQuote quote, User approver, CrmScope scope, CrmQuoteApprovalLevel level) {
        if (Objects.equals(quote.getCreatedBy(), approver.getId())) {
            throw new ForbiddenException("Không được tự duyệt báo giá của chính mình");
        }
        boolean allowed;
        if (level == CrmQuoteApprovalLevel.L1) {
            boolean countryManager = scope.managerCountries().contains(quote.getCountry())
                    || managers.isActiveManager(quote.getCountry(), approver.getId());
            // Admin chỉ thay giám đốc nước khi nước đó KHÔNG có giám đốc đang hoạt động khác người tạo; nếu chính người
            // tạo là giám đốc duy nhất thì họ bị chặn tự duyệt, nên admin phải duyệt thay để báo giá không kẹt.
            allowed = countryManager || (scope.admin()
                    && !managers.hasActiveManagerOtherThan(quote.getCountry(), quote.getCreatedBy()));
        } else {
            allowed = scope.admin();
        }
        if (!allowed) {
            throw new ForbiddenException(level == CrmQuoteApprovalLevel.L1
                    ? "Chỉ giám đốc của nước này (hoặc admin khi nước chưa có giám đốc) được duyệt cấp 1"
                    : "Chỉ admin (HQ) được duyệt cấp 2");
        }
    }

    /**
     * Pháp nhân của nước để chụp vào báo giá lúc gửi. Từ 06/11 thiếu pháp nhân KHÔNG chặn gửi nữa (quyết định của user):
     * header PDF chỉ còn logo, pháp nhân in ở chân trang khi có. Thiếu thì ghi WARN và chụp các trường null; PDF rơi về
     * sender identity như bản nội bộ.
     */
    private CrmProperties.QuoteEntity quoteEntityOrEmpty(CrmQuote quote) {
        var market = markets.forCountry(quote.getCountry());
        CrmProperties.QuoteEntity entity = market.configured() ? market.quoteEntity() : null;
        if (entity == null || blank(entity.name()) || blank(entity.address()) || blank(entity.taxId())) {
            log.warn("CRM quote {}: pháp nhân nước {} chưa đủ (app.crm.markets.{}.quote-entity), vẫn gửi",
                    quote.getId(), quote.getCountry(), quote.getCountry());
        }
        // Tên LUÔN có trong bản chụp: PDF coi bản chụp không tên là "chưa chụp" và đọc lại cấu hình sống, nên PDF của báo giá đã
        // gửi sẽ đổi theo cấu hình pháp nhân thêm vào sau. Thiếu pháp nhân thì chụp đúng thứ PDF sẽ in (danh tính người gửi mail).
        String name = entity == null ? null : blankToNullText(entity.name());
        if (name == null) name = blank(senderIdentity) ? "MoovPark" : senderIdentity.trim();
        return new CrmProperties.QuoteEntity(name, entity == null ? null : blankToNullText(entity.address()),
                entity == null ? null : blankToNullText(entity.taxId()));
    }

    private static String blankToNullText(String value) {
        return blank(value) ? null : value.trim();
    }

    /** L2 phải do người khác L1 duyệt, nếu không một admin có thể duyệt trọn hai cấp. */
    private void requireDifferentL2Approver(CrmQuote quote, User approver) {
        var l1 = approvalRepository.findFirstByQuoteIdAndQuoteRevisionAndLevelAndDecisionOrderByDecidedAtDescIdDesc(
                quote.getId(), quote.getRevision(), CrmQuoteApprovalLevel.L1, CrmQuoteApprovalDecision.APPROVED);
        if (l1.isPresent() && Objects.equals(l1.get().getApproverUserId(), approver.getId())) {
            throw new ForbiddenException("Cấp 2 phải do người khác người đã duyệt cấp 1");
        }
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private void notifyApprovers(CrmQuote quote, CrmQuoteApprovalLevel level, Set<Integer> alsoExclude) {
        Set<Integer> recipients = level == CrmQuoteApprovalLevel.L1
                ? managers.of(quote.getCountry(), quote.getCreatedBy())
                : managers.of(null, quote.getCreatedBy());
        recipients.removeAll(alsoExclude);
        if (recipients.isEmpty()) return;
        Integer contactId = dealRepository.findById(quote.getDealId()).map(CrmDeal::getPrimaryContactId).orElse(null);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("quoteId", quote.getId());
        payload.put("quoteNo", quote.getQuoteNo());
        payload.put("discountPct", quote.getDiscountPct());
        payload.put("level", level.name());
        // Khoá chống trùng có mốc cập nhật: cùng một cấp nhưng lần gửi duyệt lại (sau khi sửa) vẫn phải báo lại.
        notificationService.notifyAll(recipients, CrmNotificationService.QUOTE_APPROVAL_NEEDED, contactId, payload,
                "quote-approval:" + quote.getId() + ":" + level.name() + ":" + quote.getUpdatedAt());
    }

    // ───────────────────────── Token / công khai ─────────────────────────

    private CrmQuote byToken(String token) {
        int quoteId = tokenService.verify(token)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy báo giá"));
        return quoteRepository.findById(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy báo giá"));
    }

    private CrmQuote byTokenForUpdate(String token) {
        int quoteId = tokenService.verify(token)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy báo giá"));
        return quoteRepository.findForUpdate(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy báo giá"));
    }

    /** Chỉ báo giá đã gửi mới mở cho khách; token phát sau bước send nên trạng thái khác là link cũ/hỏng. */
    private static boolean visibleToCustomer(CrmQuoteStatus status) {
        return status == CrmQuoteStatus.SENT || status == CrmQuoteStatus.ACCEPTED
                || status == CrmQuoteStatus.REJECTED || status == CrmQuoteStatus.EXPIRED;
    }

    /**
     * Nạp báo giá bằng token và khoá dòng. Trạng thái đã quyết định (ACCEPTED/REJECTED/EXPIRED) vẫn trả về để
     * accept/reject lần hai idempotent; trạng thái nội bộ (DRAFT/PENDING/APPROVED) coi như link không tồn tại.
     */
    private CrmQuote requireCustomerDecision(String token) {
        CrmQuote quote = byTokenForUpdate(token);
        if (quote.getStatus() == CrmQuoteStatus.SENT && expired(quote)) {
            if (!markExpired(quote, contactIdOf(quote))) {
                // Node khác vừa accept/reject: đọc lại trạng thái thật trước khi khách quyết định.
                em.refresh(quote);
            }
        }
        if (!visibleToCustomer(quote.getStatus())) {
            throw new ResourceNotFoundException("Không tìm thấy báo giá");
        }
        return quote;
    }

    private boolean expired(CrmQuote quote) {
        return quote.getValidUntil() != null && quote.getValidUntil().isBefore(LocalDate.now(clock));
    }

    /**
     * UPDATE có điều kiện status=SENT. Trả false khi người khác vừa đổi trạng thái: không ghi đè, không audit trùng.
     */
    private boolean markExpired(CrmQuote quote, Integer contactId) {
        if (quote.getStatus() != CrmQuoteStatus.SENT) return false;
        LocalDateTime now = LocalDateTime.now(clock);
        if (quoteRepository.expireIfSent(quote.getId(), CrmQuoteStatus.SENT, CrmQuoteStatus.EXPIRED, now) == 0) {
            return false;
        }
        quote.setStatus(CrmQuoteStatus.EXPIRED);
        quote.setExpiredAt(now);
        quote.setUpdatedAt(now);
        audit(CrmAuditService.QUOTE_EXPIRED, null, quote, contactId, Map.of("quoteId", quote.getId()));
        return true;
    }

    /**
     * Job hết hạn: đánh EXPIRED MỘT lô tối đa 500 báo giá đã gửi quá {@code valid_until}. Mỗi lần gọi là một transaction
     * riêng; job lặp tới khi lô ngắn hơn 500, nên backlog lớn không giữ transaction/lock quá lâu.
     */
    @Transactional
    public ExpiryBatch expireSentBefore(LocalDate today) {
        List<CrmQuote> due = quoteRepository.findDueForExpiry(CrmQuoteStatus.SENT, today, PageRequest.of(0, 500));
        if (due.isEmpty()) return new ExpiryBatch(0, 0);
        Set<Integer> dealIds = new HashSet<>();
        for (CrmQuote quote : due) dealIds.add(quote.getDealId());
        Map<Integer, Integer> contacts = new HashMap<>();
        for (CrmDeal deal : dealRepository.findAllById(dealIds)) contacts.put(deal.getId(), deal.getPrimaryContactId());
        int changed = 0;
        for (CrmQuote quote : due) {
            if (markExpired(quote, contacts.get(quote.getDealId()))) changed++;
        }
        return new ExpiryBatch(due.size(), changed);
    }

    // ───────────────────────── Chuyển kiểu ─────────────────────────

    private QuoteDetail detailOf(CrmQuote quote, CrmScope scope) {
        List<QuoteLineView> lines = lineRepository.findByQuoteIdOrderBySortOrderAscIdAsc(quote.getId()).stream()
                .map(CrmQuoteService::lineView).toList();
        List<QuoteApprovalView> approvals = approvalRepository.findByQuoteIdOrderByDecidedAtDescIdDesc(quote.getId())
                .stream().map(a -> new QuoteApprovalView(a.getLevel(), a.getApproverUserId(), a.getDecision(),
                        a.getReason(), a.getQuoteRevision(), a.getDiscountPct(), a.getSubtotal(), a.getTotal(),
                        a.getDecidedAt())).toList();
        return new QuoteDetail(view(quote, scope, true), lines, approvals);
    }

    private PublicQuoteView publicViewOf(CrmQuote quote) {
        List<PublicQuoteLineView> lines = lineRepository.findByQuoteIdOrderBySortOrderAscIdAsc(quote.getId()).stream()
                .map(CrmQuoteService::publicLineView).toList();
        return new PublicQuoteView(quote.getQuoteNo(), quote.getCountry(), quote.getCurrency(), quote.getDiscountPct(),
                quote.getSubtotal(), quote.getTotal(), quote.getNote(), quote.getValidUntil(), quote.getStatus(), lines);
    }

    private QuoteView view(CrmQuote q, CrmScope scope, boolean computeDecision) {
        CrmDeal deal = q.getDeal();
        String accountName = deal == null || deal.getAccount() == null ? null : deal.getAccount().getName();
        String contactName = deal == null || deal.getPrimaryContact() == null ? null
                : deal.getPrimaryContact().getContactName();
        // Schema chưa có cột tên deal; dùng nhãn ổn định + account/contact để web không phải ghép 100 deal.
        String dealName = deal == null ? null : "Deal #" + deal.getId();
        boolean canL1 = computeDecision && canDecideL1(q, scope);
        boolean canL2 = computeDecision && canDecideL2(q, scope);
        return new QuoteView(q.getId(), q.getDealId(), q.getQuoteNo(), dealName, accountName, contactName,
                q.getCountry(), q.getCurrency(), q.getDiscountPct(), q.getSubtotal(), q.getTotal(), q.getNote(),
                q.getValidUntil(), q.getStatus(), q.getRevision(), q.getCreatedBy(), q.getSentAt(), q.getAcceptedAt(),
                q.getRejectedAt(), q.getExpiredAt(), q.getCreatedAt(), q.getUpdatedAt(), canL1, canL2);
    }

    /** Quyền duyệt L1 theo đúng người xem, độc lập cờ scope: manager nước khác creator, admin chỉ khi không còn manager khác. */
    private boolean canDecideL1(CrmQuote quote, CrmScope scope) {
        if (quote.getStatus() != CrmQuoteStatus.PENDING_L1 || scope == null || scope.userId() == null
                || Objects.equals(quote.getCreatedBy(), scope.userId())) return false;
        String country = quote.getCountry();
        boolean manager = scope.managerCountries().contains(country) || managers.isActiveManager(country, scope.userId());
        return manager || (scope.admin() && !managers.hasActiveManagerOtherThan(country, quote.getCreatedBy()));
    }

    /** Quyền duyệt L2: admin, đang PENDING_L2, không phải creator và không phải người duyệt L1 gần nhất của revision này. */
    private boolean canDecideL2(CrmQuote quote, CrmScope scope) {
        if (quote.getStatus() != CrmQuoteStatus.PENDING_L2 || scope == null || !scope.admin()
                || scope.userId() == null || Objects.equals(quote.getCreatedBy(), scope.userId())) return false;
        return approvalRepository.findFirstByQuoteIdAndQuoteRevisionAndLevelAndDecisionOrderByDecidedAtDescIdDesc(
                        quote.getId(), quote.getRevision(), CrmQuoteApprovalLevel.L1, CrmQuoteApprovalDecision.APPROVED)
                .map(a -> !Objects.equals(a.getApproverUserId(), scope.userId()))
                .orElse(true);
    }

    private static QuoteLineView lineView(CrmQuoteLine line) {
        return new QuoteLineView(line.getId(), line.getPlanId(), line.getPlanCode(), line.getPlanName(),
                line.getBillingCycle(), line.getQuantity(), line.getUnitPrice(), line.getLineTotal());
    }

    private static PublicQuoteLineView publicLineView(CrmQuoteLine line) {
        return new PublicQuoteLineView(line.getPlanCode(), line.getPlanName(), line.getBillingCycle(),
                line.getQuantity(), line.getUnitPrice(), line.getLineTotal());
    }

    private static DiscountPolicyView policyView(CrmDiscountPolicy policy) {
        return new DiscountPolicyView(policy.getId(), policy.getCountry(), policy.getPlanId(),
                policy.getRepMaxPct(), policy.getManagerMaxPct(), policy.getUpdatedAt());
    }

    // ───────────────────────── Nhỏ ─────────────────────────

    /** Nạp báo giá bằng khoá dòng; mọi thao tác đổi trạng thái dùng hàm này, không dùng entity load ngoài transaction. */
    private CrmQuote requireLocked(Integer quoteId) {
        if (quoteId == null) throw new ResourceNotFoundException("Không tìm thấy báo giá");
        return quoteRepository.findForUpdate(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy báo giá " + quoteId));
    }

    /** Bản số liệu đúng lúc duyệt; không đọc lại dòng về sau nên approval cũ vẫn giữ số đã ký. */
    private CrmQuoteApproval approval(CrmQuote quote, CrmQuoteApprovalLevel level,
                                      CrmQuoteApprovalDecision decision, Integer approverUserId, String reason) {
        return CrmQuoteApproval.builder()
                .quoteId(quote.getId())
                .quoteRevision(quote.getRevision())
                .level(level)
                .approverUserId(approverUserId)
                .decision(decision)
                .reason(reason)
                .discountPct(quote.getDiscountPct())
                .subtotal(quote.getSubtotal())
                .total(quote.getTotal())
                .linesSnapshot(linesSnapshot(quote.getId()))
                .decidedAt(LocalDateTime.now(clock))
                .build();
    }

    private Map<String, Object> linesSnapshot(Integer quoteId) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (CrmQuoteLine line : lineRepository.findByQuoteIdOrderBySortOrderAscIdAsc(quoteId)) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("planId", line.getPlanId());
            row.put("planCode", line.getPlanCode());
            row.put("planName", line.getPlanName());
            row.put("billingCycle", line.getBillingCycle() == null ? null : line.getBillingCycle().name());
            row.put("quantity", line.getQuantity());
            row.put("unitPrice", line.getUnitPrice());
            row.put("lineTotal", line.getLineTotal());
            rows.add(row);
        }
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("lines", rows);
        return snapshot;
    }

    /**
     * Chụp pháp nhân/khách/deal tại lúc gửi. PDF từ SENT trở đi đọc bản này; đổi tên account/contact sau khi gửi không
     * làm bản khách đã nhận thay đổi.
     */
    private Map<String, Object> captureDocumentSnapshot(CrmQuote quote) {
        CrmProperties.QuoteEntity seller = quoteEntityOrEmpty(quote);
        CrmDeal deal = dealRepository.findById(quote.getDealId()).orElse(null);
        CrmAccount account = deal == null || deal.getAccountId() == null ? null
                : accountRepository.findById(deal.getAccountId()).orElse(null);
        CrmContact contact = deal == null || deal.getPrimaryContactId() == null ? null
                : contactRepository.findById(deal.getPrimaryContactId()).orElse(null);

        Map<String, Object> sellerMap = new LinkedHashMap<>();
        sellerMap.put("name", seller.name());
        sellerMap.put("address", seller.address());
        sellerMap.put("taxId", seller.taxId());

        Map<String, Object> customerMap = new LinkedHashMap<>();
        customerMap.put("accountName", account == null ? null : account.getName());
        customerMap.put("contactName", contact == null ? null : contact.getContactName());
        customerMap.put("dealId", quote.getDealId());
        customerMap.put("dealStage", deal == null || deal.getStage() == null ? null : deal.getStage().name());

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("capturedAt", LocalDateTime.now(clock).toString());
        snapshot.put("issuedOn", LocalDate.now(clock).toString());
        snapshot.put("seller", sellerMap);
        snapshot.put("customer", customerMap);
        return snapshot;
    }

    private void audit(String action, Integer actorUserId, CrmQuote quote, Map<String, ?> detail) {
        audit(action, actorUserId, quote, contactIdOf(quote), detail);
    }

    private void audit(String action, Integer actorUserId, CrmQuote quote, Integer contactId, Map<String, ?> detail) {
        auditService.record(action, actorUserId, contactId, null, detail);
    }

    private Integer contactIdOf(CrmQuote quote) {
        return dealRepository.findById(quote.getDealId()).map(CrmDeal::getPrimaryContactId).orElse(null);
    }

    private static String cleanClientRequest(String value) {
        String clean = clean(value);
        if (clean != null && clean.length() > 100) {
            throw new BusinessException("CRM_QUOTE_CLIENT_REQUEST_TOO_LONG",
                    "clientRequestId tối đa 100 ký tự");
        }
        return clean;
    }

    private static BigDecimal discount(BigDecimal value) {
        BigDecimal result = (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
        if (result.signum() < 0 || result.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BusinessException("CRM_QUOTE_DISCOUNT_INVALID", "Chiết khấu phải nằm trong khoảng 0-100%");
        }
        return result;
    }

    private void requireValidUntil(LocalDate validUntil) {
        if (validUntil == null) {
            throw new BusinessException("CRM_QUOTE_VALID_UNTIL_REQUIRED", "Báo giá phải có hạn hiệu lực");
        }
        if (validUntil.isBefore(LocalDate.now(clock))) {
            throw new BusinessException("CRM_QUOTE_VALID_UNTIL_PAST", "Hạn hiệu lực của báo giá đã qua");
        }
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String cleanNote(String value) {
        String clean = clean(value);
        if (clean != null && clean.length() > 1000) {
            throw new BusinessException("CRM_QUOTE_NOTE_TOO_LONG", "Ghi chú báo giá tối đa 1000 ký tự");
        }
        return clean;
    }
}
