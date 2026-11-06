package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.BackfillResult;
import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmDeal;
import com.moovpark.moovparkbackend.models.CrmDealStageEvent;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.repositories.CrmAccountRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmDealRepository;
import com.moovpark.moovparkbackend.repositories.CrmDealStageEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Dựng account và deal cho khách tạo TRƯỚC Phase B. Chạy tay qua {@code POST /api/admin/crm/accounts/backfill};
 * mặc định dry-run để in số liệu trước khi ghi (yêu cầu của plan).
 *
 * <p>Luật (cùng luật {@link CrmAccountService#ensureFor} dùng cho khách mới, nên khách cũ và mới gom giống hệt nhau):
 * mỗi {@code partner_id} một account; khách còn lại gom theo (nước, khoá tên); khách không có tên trung tâm mỗi người
 * một account. Khách có giai đoạn khác NEW hoặc giá trị dự kiến &gt; 0 thành một deal ở đúng giai đoạn đó.</p>
 *
 * <p>WHY chạy trong code thay vì migration: gộp theo tên cần {@link CrmText#fold} (bỏ dấu tiếng Việt) mà SQL không có,
 * và dùng chung hàm với đường tạo khách mới thì hai bên không thể lệch khoá. Idempotent: chỉ đụng khách chưa có
 * account, và chỉ tạo deal cho khách chưa có deal nào.</p>
 *
 * <p>WHY mỗi trang một transaction (không phải cả lần chạy một transaction): hàng trăm nghìn khách trong một transaction
 * giữ kết nối và khoá rất lâu, và lỗi ở khách cuối làm mất hết. Trang đã commit không bị chạy lại nhờ idempotent. Dry-run
 * chạy trong transaction chỉ đọc nên chắc chắn không ghi gì. Các tra cứu theo trang (deal đã có, account theo partner)
 * gộp thành một câu IN thay vì mỗi khách một câu.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmAccountBackfill {

    private static final int PAGE = 500;

    private final CrmContactRepository contactRepository;
    private final CrmAccountRepository accountRepository;
    private final CrmDealRepository dealRepository;
    private final CrmDealStageEventRepository dealEventRepository;
    private final CrmAccountService accountService;
    private final CrmAuditService auditService;
    private final PlatformTransactionManager txManager;
    private final jakarta.persistence.EntityManager entityManager;

    /** Cộng dồn qua các trang, và nhớ khoá đã "chiếm" để dry-run (không ghi) không đếm trùng hai khách cùng khoá. */
    private static final class Run {
        long withoutAccount, fromPartners, fromNames, single, deals;
        int afterId;
        boolean hasNext = true;
        final Set<String> seenKeys = new HashSet<>();
        final Set<Integer> seenPartners = new HashSet<>();
    }

    public BackfillResult run(boolean dryRun, Integer actorUserId) {
        Run run = new Run();
        var tx = new TransactionTemplate(txManager);
        tx.setReadOnly(dryRun);
        // Duyệt theo con trỏ id tăng dần, không OFFSET: ghi khách trong lúc duyệt không làm lệch trang.
        while (run.hasNext) {
            tx.executeWithoutResult(status -> page(run, dryRun));
        }
        if (!dryRun) {
            new TransactionTemplate(txManager).executeWithoutResult(status ->
                    auditService.record(CrmAuditService.ACCOUNT_BACKFILL, actorUserId, null, null, Map.of(
                            "contacts", run.withoutAccount, "partnerAccounts", run.fromPartners, "nameAccounts", run.fromNames,
                            "singleAccounts", run.single, "deals", run.deals)));
        }
        return new BackfillResult(dryRun, run.withoutAccount, run.fromPartners, run.fromNames, run.single, run.deals);
    }

    private void page(Run run, boolean dryRun) {
        Slice<CrmContact> slice = contactRepository.findByIdGreaterThanOrderByIdAsc(run.afterId, PageRequest.of(0, PAGE));
        run.hasNext = slice.hasNext();
        if (slice.isEmpty()) return;
        List<Integer> ids = slice.getContent().stream().map(CrmContact::getId).toList();
        Set<Integer> hasDeal = new HashSet<>(dealRepository.findPrimaryContactIdsIn(ids));
        Set<Integer> partnerIds = slice.getContent().stream().filter(c -> c.getAccountId() == null && c.getPartnerId() != null)
                .map(CrmContact::getPartnerId).collect(Collectors.toSet());
        Map<Integer, Boolean> partnerHasAccount = new HashMap<>();
        if (!partnerIds.isEmpty()) {
            accountRepository.findByPartnerIdIn(partnerIds).forEach(a -> partnerHasAccount.put(a.getPartnerId(), true));
        }

        for (CrmContact c : slice) {
            run.afterId = c.getId();
            if (c.getAccountId() == null && c.getErasedAt() == null) {
                run.withoutAccount++;
                String key = CrmAccountService.nameKey(c.getCenterName(), c.getId());
                if (c.getPartnerId() != null) {
                    boolean existed = partnerHasAccount.containsKey(c.getPartnerId()) || !run.seenPartners.add(c.getPartnerId());
                    if (!existed) run.fromPartners++;
                } else if (key.startsWith("#")) {
                    run.single++;
                } else {
                    String country = accountService.countryOf(c);
                    boolean existed = !accountRepository.findByCountryAndNameKeyOrderByIdAsc(country, key).isEmpty()
                            || !run.seenKeys.add(country + "|" + key);
                    if (!existed) run.fromNames++;
                }
                if (!dryRun) accountService.ensureFor(c);
            }
            if (c.getErasedAt() == null && !hasDeal.contains(c.getId())
                    && (c.getStage() != CrmStage.NEW || (c.getExpectedValue() != null && c.getExpectedValue().signum() > 0))) {
                run.deals++;
                if (!dryRun) createDeal(c);
            }
        }
        // Ghi rồi giải phóng bộ nhớ theo từng trang: hàng trăm nghìn khách không được nằm hết trong persistence context.
        if (!dryRun) {
            entityManager.flush();
            entityManager.clear();
        }
    }

    private void createDeal(CrmContact c) {
        CrmAccount account = accountRepository.findById(c.getAccountId()).orElseThrow();
        LocalDateTime now = LocalDateTime.now();
        CrmStage stage = c.getStage();
        // Giữ mốc cũ làm mốc vào giai đoạn: deal sinh ra từ khách đã nằm ở giai đoạn đó một thời gian rồi.
        LocalDateTime entered = c.getUpdatedAt() != null ? c.getUpdatedAt() : now;
        CrmDeal deal = dealRepository.save(CrmDeal.builder()
                .accountId(account.getId()).primaryContactId(c.getId()).ownerUserId(c.getOwnerUserId())
                .country(account.getCountry()).currency(CrmDealService.currencyFor(account.getCountry()))
                // Trung tâm đã có deal WON thì deal sinh thêm là gia hạn (cùng luật với CrmDealService.dealKindFor).
                .dealKind(dealRepository.existsByAccountIdAndStage(account.getId(), CrmStage.WON) ? "RENEWAL" : "NEW")
                .value(c.getExpectedValue() == null ? BigDecimal.ZERO : c.getExpectedValue())
                .stage(stage).stageEnteredAt(entered).closedAt(stage.isClosed() ? entered : null)
                .lostReasonCode(stage == CrmStage.LOST ? "OTHER" : null)
                .lostNote(stage == CrmStage.LOST ? c.getLostReason() : null)
                .build());
        dealEventRepository.save(CrmDealStageEvent.builder().dealId(deal.getId()).toStage(stage)
                .reasonCode(deal.getLostReasonCode()).value(deal.getValue()).via("SYSTEM").build());
    }
}
