package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.ChangeDealStage;
import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.CreateDeal;
import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.UpdateDeal;
import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.DealDetail;
import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.DealStageEventView;
import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.DealView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmDeal;
import com.moovpark.moovparkbackend.models.CrmDealStageEvent;
import com.moovpark.moovparkbackend.models.CrmStageEvent;
import com.moovpark.moovparkbackend.models.enums.CrmLifecycle;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.repositories.CrmAccountDealSpecs;
import com.moovpark.moovparkbackend.repositories.CrmAccountRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmDealRepository;
import com.moovpark.moovparkbackend.repositories.CrmDealStageEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmStageEventRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Deal (cơ hội bán) của một trung tâm.
 *
 * <h3>Hai chiều đồng bộ với giai đoạn của khách (shim)</h3>
 * <p>Phase B giữ {@code crm_contacts.stage / lost_reason / expected_value} làm BẢN SAO của deal chính để phễu, bộ lọc và
 * báo cáo hiện có chạy nguyên (và rollback an toàn). Hai đường đi, mỗi đường một chiều, nên không vòng lặp:</p>
 * <ul>
 *   <li>khách → deal: {@code CrmContactService#changeStage} gọi {@link #syncStageFromContact} sau khi khách đã đổi;</li>
 *   <li>deal → khách: {@link #changeStage}, {@link #create} gọi {@link #mirrorToContact} ghi lên khách bằng UPDATE có
 *       mục tiêu.</li>
 * </ul>
 * <p>"Deal chính" của khách: trong các deal mở mà khách là người liên hệ chính, deal ở giai đoạn XA NHẤT (hoà thì mới hơn):
 * mở thêm một deal NEW không được kéo khách đang PROPOSAL về NEW. Không còn deal mở thì không có deal chính: khách giữ
 * giai đoạn đang có (một khách WON được mở lại về NEW bằng đường cũ không bị deal đã đóng kéo ngược về WON).</p>
 */
@Service
@RequiredArgsConstructor
public class CrmDealService {

    /** Mã lý do mất deal. Mã ổn định, web dịch nhãn; thêm mã mới ở đây không cần migration (cột là chữ). */
    public static final Set<String> LOST_REASONS = Set.of("PRICE", "COMPETITOR", "NO_BUDGET", "NO_RESPONSE", "NOT_A_FIT", "OTHER");

    private final CrmDealRepository dealRepository;
    private final CrmDealStageEventRepository dealEventRepository;
    private final CrmAccountRepository accountRepository;
    private final CrmContactRepository contactRepository;
    private final CrmStageEventRepository contactEventRepository;
    private final UserRepository userRepository;
    private final CrmAuditService auditService;
    private final CrmSlaService slaService;
    private final jakarta.persistence.EntityManager entityManager;
    private final CrmCommissionService commissionService;

    static String currencyFor(String country) {
        return "VN".equals(country) ? "VND" : CurrencyResolver.INTERNATIONAL_CURRENCY;
    }

    static DealView toView(CrmDeal d) {
        return new DealView(d.getId(), d.getAccountId(), d.getPrimaryContactId(), d.getOwnerUserId(), d.getCountry(),
                d.getStage(), d.getValue(), d.getCurrency(), d.getExpectedCloseOn(), d.getLostReasonCode(),
                d.getLostNote(), d.getStageEnteredAt(), d.getClosedAt(), d.getCreatedAt());
    }

    // ───────────────────────── đọc ─────────────────────────

    /** Deal của trung tâm mà {@code scope} thấy được, mới nhất trước. */
    @Transactional(readOnly = true)
    public List<DealView> visibleDealsOf(Integer accountId, CrmScope scope) {
        return dealRepository.findAll(CrmAccountDealSpecs.dealVisibleTo(scope)
                        .and((root, query, cb) -> cb.equal(root.get("accountId"), accountId)))
                .stream().sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .map(CrmDealService::toView).toList();
    }

    @Transactional(readOnly = true)
    public DealDetail detail(CrmDeal deal) {
        var history = dealEventRepository.findByDealIdOrderByCreatedAtDesc(deal.getId()).stream()
                .map(e -> new DealStageEventView(e.getFromStage(), e.getToStage(), e.getActorUserId(), e.getCreatedAt()))
                .toList();
        return new DealDetail(toView(deal), history);
    }

    // ───────────────────────── ghi ─────────────────────────

    /**
     * Tạo deal mới ở giai đoạn NEW. Người phụ trách: người được chỉ định, không thì chủ của khách chính, không thì chủ
     * của trung tâm. Người liên hệ chính (nếu có) lên SQL: tạo deal là sales đã nhận việc với người đó.
     */
    @Transactional
    public DealDetail create(CrmAccount account, CreateDeal request, Integer actorUserId, CrmScope scope) {
        CrmContact primary = null;
        if (request.primaryContactId() != null) {
            primary = contactRepository.findById(request.primaryContactId())
                    .filter(c -> account.getId().equals(c.getAccountId()) && c.getErasedAt() == null)
                    .orElseThrow(() -> new BusinessException("CRM_DEAL_CONTACT_NOT_IN_ACCOUNT",
                            "Người liên hệ chính phải thuộc trung tâm này"));
        }
        if (request.ownerUserId() != null) {
            requireCanOwn(request.ownerUserId());
            // Cùng luật gán khách: giám đốc nước (hoặc HQ) giao cho ai cũng được, sales thường chỉ nhận về mình.
            if (!request.ownerUserId().equals(actorUserId) && !scope.canReassignIn(account.getCountry())) {
                throw new ForbiddenException("Chỉ giám đốc của nước này hoặc admin được giao deal cho người khác");
            }
        }
        Integer owner = firstNonNull(request.ownerUserId(), primary == null ? null : primary.getOwnerUserId(), account.getOwnerUserId());

        CrmDeal deal = dealRepository.save(CrmDeal.builder()
                .accountId(account.getId()).primaryContactId(primary == null ? null : primary.getId()).ownerUserId(owner)
                .country(account.getCountry()).currency(currencyFor(account.getCountry()))
                .dealKind(dealKindFor(account.getId(), request.dealKind()))
                .value(request.value() == null ? BigDecimal.ZERO : request.value())
                .expectedCloseOn(request.expectedCloseOn()).build());
        dealEventRepository.save(CrmDealStageEvent.builder().dealId(deal.getId()).toStage(CrmStage.NEW).actorUserId(actorUserId)
                .value(deal.getValue()).via("DEAL").build());
        auditService.record(CrmAuditService.DEAL_CREATED, actorUserId, deal.getPrimaryContactId(), null,
                Map.of("dealId", deal.getId(), "accountId", account.getId()));
        if (primary != null) {
            contactRepository.raiseLifecycle(primary.getId(), CrmLifecycle.SQL, CrmLifecycle.below(CrmLifecycle.SQL));
            mirrorToContact(primary.getId(), null);
        }
        return detail(deal);
    }

    /** Sửa giá trị và ngày dự kiến chốt. Giai đoạn đổi bằng {@link #changeStage}; người phụ trách bằng luồng riêng sau. */
    @Transactional
    public DealDetail update(CrmDeal deal, UpdateDeal request) {
        requireNotErased(deal);
        boolean wonValueChanged = deal.getStage() == CrmStage.WON && request.value() != null
                && (deal.getValue() == null || deal.getValue().compareTo(request.value()) != 0);
        if (request.value() != null) deal.setValue(request.value());
        if (request.clearExpectedCloseOn()) deal.setExpectedCloseOn(null);
        else if (request.expectedCloseOn() != null) deal.setExpectedCloseOn(request.expectedCloseOn());
        // Flush trước: móc hoa hồng đọc giá trị mới bằng JDBC trong cùng transaction.
        dealRepository.saveAndFlush(deal);
        // Giá trị đổi sau WON: won_value (ảnh chụp lúc chốt) giữ nguyên; kế toán đã xác nhận thu thì 409, huỷ cả lần sửa này.
        if (wonValueChanged) commissionService.requireValueEditable(deal.getId());
        // Deal đã đóng chỉ đổi số liệu: không sao lại giai đoạn đã đóng lên khách đang được làm lại.
        if (deal.isOpen() && deal.getPrimaryContactId() != null) mirrorToContact(deal.getPrimaryContactId(), null);
        return detail(deal);
    }

    /**
     * Đổi giai đoạn deal. LOST bắt buộc có mã lý do hợp lệ. Luôn là một UPDATE có điều kiện (so với giai đoạn client đã
     * thấy, hoặc giai đoạn vừa đọc nếu client không gửi): hai người kéo cùng một thẻ thì đúng một người thắng.
     */
    @Transactional
    public DealDetail changeStage(Integer dealId, ChangeDealStage request, Integer actorUserId) {
        CrmDeal deal = dealRepository.findById(dealId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy deal " + dealId));
        requireNotErased(deal);
        CrmStage expected = request.expectedStage() != null ? request.expectedStage() : deal.getStage();
        // Giá trị thực chốt phải có TRƯỚC khi ghi lịch sử (sự kiện lưu giá trị lúc đó: báo cáo "giá trị chốt" đọc số này) và chỉ khi
        // THẬT SỰ chuyển sang WON: bấm lại trên deal đã WON không được lặng lẽ đổi giá trị đã chốt. Xung đột (409) ném ra trong
        // cùng transaction nên giá trị này cũng được huỷ theo.
        if (request.stage() == CrmStage.WON && request.wonValue() != null && deal.getStage() != CrmStage.WON && expected == deal.getStage()) {
            deal.setValue(request.wonValue());
            dealRepository.save(deal);
        }
        if (!applyStage(deal, expected, request.stage(), request.lostReasonCode(), request.lostNote(), actorUserId, "DEAL")) {
            throw new ConflictException("CRM_CONFLICT", "Deal vừa được người khác chuyển giai đoạn. Hãy tải lại rồi thử lại");
        }
        // UPDATE có điều kiện không đi qua entity nên phải nạp lại bản vừa ghi. Nhánh WON còn có UPDATE xoá persistence
        // context (nâng vòng đời cả trung tâm), khi đó entity đã bị tách và chỉ đọc lại được bằng findById.
        CrmDeal fresh;
        if (entityManager.contains(deal)) {
            entityManager.refresh(deal);
            fresh = deal;
        } else {
            fresh = dealRepository.findById(dealId).orElseThrow();
        }
        if (fresh.getPrimaryContactId() != null) mirrorToContact(fresh.getPrimaryContactId(), fresh);
        return detail(fresh);
    }

    /**
     * Ghi giai đoạn mới lên deal và lịch sử. Trả false khi deal không còn ở {@code expected}. KHÔNG ghi lên khách: người
     * gọi chọn chiều đồng bộ (xem mô tả lớp).
     */
    private boolean applyStage(CrmDeal deal, CrmStage expected, CrmStage to, String lostCode, String lostNote, Integer actorUserId, String via) {
        // Cùng giai đoạn (bấm đúp, thử lại): không ghi gì. Ghi lại sẽ dời closed_at/stage_entered_at sang hiện tại, làm deal
        // nhảy kỳ báo cáo và đồng hồ "ở giai đoạn" chạy lại. Vẫn là xung đột nếu client tưởng deal đang ở giai đoạn khác.
        if (to == expected) return deal.getStage() == to;
        String code = null;
        String note = null;
        if (to == CrmStage.LOST) {
            code = lostCode == null ? null : lostCode.trim().toUpperCase(java.util.Locale.ROOT);
            if (code == null || !LOST_REASONS.contains(code)) {
                throw new BusinessException("CRM_LOST_REASON_REQUIRED", "Chuyển sang Mất phải chọn lý do hợp lệ: " + LOST_REASONS);
            }
            note = lostNote == null || lostNote.isBlank() ? null : lostNote.trim();
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime closedAt = to.isClosed() ? now : null;
        if (dealRepository.changeStageIfCurrent(deal.getId(), expected, to, closedAt, code, note, now) == 0) {
            return false;
        }
        // Hoa hồng đi cùng transaction đổi giai đoạn: hoa hồng đã duyệt chặn mở lại deal (409 rollback cả lần đổi này).
        if (expected == CrmStage.WON) commissionService.onReopened(deal.getId());
        if (to == CrmStage.WON) commissionService.onWon(deal.getId());
        if (to != expected) {
            dealEventRepository.save(CrmDealStageEvent.builder().dealId(deal.getId()).fromStage(expected).toStage(to).actorUserId(actorUserId)
                    .reasonCode(code).value(deal.getValue()).via(via).build());
        }
        if (to == CrmStage.WON) {
            // Chốt deal: cả trung tâm là khách hàng, không riêng người liên hệ chính.
            contactRepository.raiseLifecycleByAccount(deal.getAccountId(), CrmLifecycle.CUSTOMER, CrmLifecycle.below(CrmLifecycle.CUSTOMER));
        }
        return true;
    }

    // ───────────────────────── đồng bộ với khách (shim) ─────────────────────────

    /** Deal chính của khách (xem mô tả lớp): deal mở ở giai đoạn xa nhất, hoà thì mới hơn. */
    private Optional<CrmDeal> mainOpenDeal(Integer contactId) {
        return dealRepository.findByPrimaryContactIdAndStageNotIn(contactId, List.of(CrmStage.WON, CrmStage.LOST)).stream()
                .max(Comparator.comparing((CrmDeal d) -> d.getStage().ordinal()).thenComparing(CrmDeal::getCreatedAt));
    }

    /**
     * Deal → khách: ghi giai đoạn, lý do mất và giá trị của deal chính lên khách để màn cũ đọc đúng. Đổi giai đoạn của
     * khách được ghi vào {@code crm_stage_events} như khi sales tự đổi, nên dòng thời gian của khách không bị đứt.
     *
     * @param justChanged deal vừa đóng ở lần gọi này: khi không còn deal mở thì chính nó là nguồn (khách WON/LOST theo deal
     *                    vừa chốt/mất). Null khi không có deal nào vừa đóng.
     */
    private void mirrorToContact(Integer contactId, CrmDeal justChanged) {
        Optional<CrmDeal> source = mainOpenDeal(contactId);
        if (source.isEmpty() && justChanged != null && justChanged.getStage().isClosed()) source = Optional.of(justChanged);
        if (source.isEmpty()) return;
        // Khách đã xoá dữ liệu (GDPR) không được ghi gì nữa: mirrorDeal sẽ điền lại lý do mất vừa xoá.
        CrmContact c = contactRepository.findById(contactId).filter(x -> x.getErasedAt() == null).orElse(null);
        if (c == null) return;
        CrmDeal d = source.get();
        if (c.getStage() != d.getStage()) {
            contactEventRepository.save(CrmStageEvent.builder()
                    .contactId(contactId).fromStage(c.getStage()).toStage(d.getStage()).build());
        }
        String lost = d.getStage() == CrmStage.LOST ? firstNonNull(d.getLostNote(), d.getLostReasonCode()) : null;
        contactRepository.mirrorDeal(contactId, d.getStage(), lost, d.getValue(), LocalDateTime.now());
        // Deal đóng: khách không còn nghĩa vụ phản hồi SLA; mở lại sẽ bắt đầu lần đo mới khi có thư/tin hoặc gán lại.
        if (d.getStage().isClosed()) slaService.clearById(contactId);
    }

    /**
     * Khách → deal (đường cũ {@code PATCH /contacts/{id}/stage}): khách đã được đổi giai đoạn, cập nhật deal chính theo.
     * Chưa có deal mở mà khách rời NEW thì tạo deal ở giai đoạn đó (đúng luật backfill: giai đoạn khác NEW là một deal).
     * Khách chưa gắn account (chưa backfill) thì bỏ qua: backfill sẽ dựng deal từ giai đoạn hiện tại.
     */
    @Transactional
    public void syncStageFromContact(CrmContact c, CrmStage to, String lostReason, Integer actorUserId) {
        Optional<CrmDeal> open = mainOpenDeal(c.getId());
        if (open.isPresent()) {
            CrmDeal d = open.get();
            if (d.getStage() != to) {
                // Lý do mất của đường cũ là chữ tự do: mã OTHER, chữ giữ ở lost_note.
                applyStage(d, d.getStage(), to, "OTHER", lostReason, actorUserId, "CONTACT");
            }
            return;
        }
        if (to == CrmStage.NEW || c.getAccountId() == null) return;
        CrmAccount account = accountRepository.findById(c.getAccountId()).orElse(null);
        if (account == null) return;
        LocalDateTime now = LocalDateTime.now();
        CrmDeal deal = dealRepository.save(CrmDeal.builder()
                .accountId(account.getId()).primaryContactId(c.getId()).ownerUserId(c.getOwnerUserId())
                .country(account.getCountry()).currency(currencyFor(account.getCountry()))
                // Cùng luật với deal tạo ở màn mới: trung tâm đã từng chốt thì là gia hạn, để hoa hồng tra đúng mức.
                .dealKind(dealKindFor(account.getId(), null))
                .value(c.getExpectedValue() == null ? BigDecimal.ZERO : c.getExpectedValue())
                .stage(to).stageEnteredAt(now).closedAt(to.isClosed() ? now : null)
                .lostReasonCode(to == CrmStage.LOST ? "OTHER" : null).lostNote(to == CrmStage.LOST ? lostReason : null)
                .build());
        dealEventRepository.save(CrmDealStageEvent.builder().dealId(deal.getId()).toStage(to).actorUserId(actorUserId)
                .reasonCode(deal.getLostReasonCode()).value(deal.getValue()).via("CONTACT").build());
        if (to == CrmStage.WON) {
            contactRepository.raiseLifecycleByAccount(account.getId(), CrmLifecycle.CUSTOMER, CrmLifecycle.below(CrmLifecycle.CUSTOMER));
            commissionService.onWon(deal.getId());
        }
    }

    /** Loại deal: theo yêu cầu nếu có; không thì RENEWAL khi trung tâm đã từng chốt một deal, NEW khi chưa. */
    private String dealKindFor(Integer accountId, String requested) {
        if (requested != null && !requested.isBlank()) return requested.trim().toUpperCase(java.util.Locale.ROOT);
        return dealRepository.existsByAccountIdAndStage(accountId, CrmStage.WON) ? "RENEWAL" : "NEW";
    }

    /** Khách → deal: sales sửa "giá trị dự kiến" trên khách (màn cũ) thì deal mở chính đổi theo. */
    @Transactional
    public void syncValueFromContact(Integer contactId, BigDecimal value) {
        mainOpenDeal(contactId).ifPresent(d -> {
            d.setValue(value);
            dealRepository.save(d);
        });
    }

    /** Deal của khách đã xoá dữ liệu (GDPR) không sửa được: mỗi lần ghi kéo theo đồng bộ lên một dòng đã ẩn danh. */
    private void requireNotErased(CrmDeal deal) {
        if (deal.getPrimaryContactId() != null && contactRepository.findById(deal.getPrimaryContactId())
                .map(c -> c.getErasedAt() != null).orElse(false)) {
            throw new BusinessException("CRM_CONTACT_ERASED", "Người liên hệ chính của deal này đã bị xoá dữ liệu");
        }
    }

    private void requireCanOwn(Integer userId) {
        boolean ok = userRepository.findById(userId).map(CrmAccess::canOwn).orElse(false);
        if (!ok) throw new BusinessException("CRM_OWNER_INVALID", "Người phụ trách phải là sales hoặc admin đang hoạt động");
    }

    @SafeVarargs
    private static <T> T firstNonNull(T... values) {
        for (T v : values) if (v != null) return v;
        return null;
    }
}
