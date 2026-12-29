package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentHomeSlot;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.TalentHomeSlotStatus;
import com.moovpark.moovparkbackend.models.enums.TalentWalletEntryType;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentHomeSlotRepository;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletPolicy;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletService;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Gói "Lên trang chủ" (docs/TALENT_HOT_JOBS_REVIEW.md D1): {@code capacity} suất cùng lúc (mặc định 24 = carousel 3 trang × 8),
 * mỗi suất 7 ngày, trả bằng Credits và đã gồm Đẩy top. Hết suất thì xếp hàng; Credits chỉ trừ lúc được cấp suất (ví không hoàn
 * tiền nên không giữ trước), thiếu Credits khi tới lượt thì bị bỏ khỏi hàng. Mọi thay đổi số suất chạy dưới một khoá toàn cục
 * ({@code pg_advisory_xact_lock}) để hai người mua cùng lúc không cùng chiếm suất cuối.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentHomeSlotService {

    public static final String SLOT_EXISTS = "TALENT_HOME_SLOT_EXISTS";
    public static final String SLOT_LIMIT = "TALENT_HOME_SLOT_LIMIT";
    public static final int SLOT_DAYS = 7;
    private static final long LOCK_KEY = 7_301_001L;
    private static final Set<TalentHomeSlotStatus> LIVE = EnumSet.of(TalentHomeSlotStatus.WAITING, TalentHomeSlotStatus.ACTIVE);

    private final TalentHomeSlotRepository slots;
    private final JobPostRepository posts;
    private final PartnerRepository partners;
    private final TalentWalletService wallet;
    private final TalentWalletPolicy policy;
    private final TalentPosterAccess access;
    private final DelegationGuard delegationGuard;
    private final EntityManager em;
    private final org.springframework.context.ApplicationEventPublisher events;

    @Value("${app.talent.home-slot-capacity:24}")
    private int capacity;

    /** Mỗi đơn vị tối đa ngần này suất (đang chờ + đang chạy), để trang chủ đa dạng. */
    @Value("${app.talent.home-slot-per-employer:2}")
    private int perEmployer;

    public record SlotView(Integer jobPostId, String status, LocalDateTime startsAt, LocalDateTime endsAt, Integer queuePosition) {}

    public record Overview(int capacity, long taken, long priceCredits, List<SlotView> mine) {}

    /** Mua suất. Còn chỗ thì ACTIVE ngay (đã trừ Credits), hết chỗ thì WAITING. */
    @Transactional
    public SlotView buy(Integer jobPostId, Integer partnerId) {
        lockAll();
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_RECRUITMENT);
        access.assertCanRecruit(partnerId);
        JobPost post = posts.findOwnedOrChildJobPost(jobPostId, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Job post not found."));
        LocalDateTime now = LocalDateTime.now();
        assertEligible(post, now);
        if (slots.findFirstByJobPostIdAndStatusIn(post.getId(), LIVE).isPresent()) {
            throw new BusinessException(SLOT_EXISTS, "This job post already has a homepage slot or is waiting for one.");
        }
        Integer root = rootOf(post.getPartnerId());
        if (slots.countLiveInTenant(root, LIVE) >= perEmployer) {
            throw new BusinessException(SLOT_LIMIT, "An organisation can hold at most " + perEmployer + " homepage slots at a time.");
        }
        long price = policy.priceHomeSlot7dCredits();
        TalentHomeSlot slot = slots.save(TalentHomeSlot.builder().jobPostId(post.getId()).partnerId(post.getPartnerId())
                .status(TalentHomeSlotStatus.WAITING).queuedAt(now).build());
        if (hasFreeSlot(now) && noOneWaiting()) {
            activate(slot, post, root, price, now);
        } else {
            assertCanAfford(root, price);
        }
        return view(slot);
    }

    /** Huỷ một suất đang chờ (suất ACTIVE đã trả tiền, không huỷ / hoàn). */
    @Transactional
    public void cancelWaiting(Integer jobPostId, Integer partnerId) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_RECRUITMENT);
        access.assertCanRecruit(partnerId);
        JobPost post = posts.findOwnedOrChildJobPost(jobPostId, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Job post not found."));
        TalentHomeSlot slot = slots.findFirstByJobPostIdAndStatusIn(post.getId(), EnumSet.of(TalentHomeSlotStatus.WAITING))
                .orElseThrow(() -> new ResourceNotFoundException("No waiting homepage slot for this job post."));
        slot.setStatus(TalentHomeSlotStatus.CANCELLED);
        slots.save(slot);
    }

    @Transactional(readOnly = true)
    public Overview overview(Integer partnerId) {
        LocalDateTime now = LocalDateTime.now();
        List<SlotView> mine = slots.findByPartnerIdAndStatusInOrderByQueuedAtAsc(partnerId, LIVE).stream().map(this::view).toList();
        return new Overview(capacity, slots.countByStatusAndEndsAtAfter(TalentHomeSlotStatus.ACTIVE, now),
                policy.priceHomeSlot7dCredits(), mine);
    }

    /** Tin này đang chiếm suất trang chủ (đã gồm Đẩy top). */
    @Transactional(readOnly = true)
    public boolean hasActiveSlot(Integer jobPostId) {
        return slots.existsByJobPostIdAndStatusAndEndsAtAfter(jobPostId, TalentHomeSlotStatus.ACTIVE, LocalDateTime.now());
    }

    /** Id các tin đang chiếm suất trang chủ. */
    @Transactional(readOnly = true)
    public List<Integer> activeJobPostIds() {
        return slots.activeJobPostIds(LocalDateTime.now());
    }

    /** Job mỗi phút: đóng suất hết hạn. @return số suất vừa đóng. */
    @Transactional
    public int endDue() {
        lockAll();
        LocalDateTime now = LocalDateTime.now();
        // Tin đã đóng / bị từ chối / gỡ thì trả suất về kho và bỏ khỏi hàng (không để suất trống chiếm chỗ tới hết 7 ngày).
        int released = slots.endForUnpublished(now);
        slots.findWaitingForUnpublished().forEach(this::dropUnavailable);
        return slots.endDue(now) + released;
    }

    /**
     * Cấp một suất cho người đầu hàng nếu còn chỗ. Mỗi lần gọi một transaction riêng (do job điều khiển) để một khoản trừ lỗi
     * không làm rollback các suất đã cấp.
     *
     * @return true nếu đã xử lý một mục (cấp hoặc bỏ khỏi hàng), false nếu hết chỗ hoặc hàng trống
     */
    @Transactional
    public boolean promoteNext() {
        lockAll();
        LocalDateTime now = LocalDateTime.now();
        if (!hasFreeSlot(now)) return false;
        List<TalentHomeSlot> head = slots.findByStatusOrderByQueuedAtAscIdAsc(TalentHomeSlotStatus.WAITING, PageRequest.of(0, 1));
        if (head.isEmpty()) return false;
        TalentHomeSlot slot = head.get(0);
        JobPost post = posts.findById(slot.getJobPostId()).orElse(null);
        if (post == null || post.getStatus() != JobPostStatus.PUBLISHED || expiresSoon(post, now)) {
            dropUnavailable(slot);
            return true;
        }
        Integer root = rootOf(post.getPartnerId());
        long price = policy.priceHomeSlot7dCredits();
        if (wallet.snapshot(root).creditsBalance().compareTo(BigDecimal.valueOf(price)) < 0) {
            slot.setStatus(TalentHomeSlotStatus.CANCELLED);
            slots.save(slot);
            events.publishEvent(new HomeSlotQueueEvent(post.getId(), HomeSlotQueueEvent.Outcome.DROPPED_NO_CREDITS, null));
            return true;
        }
        activate(slot, post, root, price, now);
        // Chỉ người xếp hàng mới cần email: mua trực tiếp thấy kết quả ngay trên màn hình.
        events.publishEvent(new HomeSlotQueueEvent(post.getId(), HomeSlotQueueEvent.Outcome.ACTIVATED, slot.getEndsAt()));
        return true;
    }

    /** Bỏ người đầu hàng khi lần cấp suất của họ lỗi bất ngờ (vd ví đổi số dư giữa chừng): tránh kẹt hàng. */
    @Transactional
    public void dropHead() {
        lockAll();
        slots.findByStatusOrderByQueuedAtAscIdAsc(TalentHomeSlotStatus.WAITING, PageRequest.of(0, 1)).forEach(s -> {
            s.setStatus(TalentHomeSlotStatus.CANCELLED);
            slots.save(s);
        });
    }

    // ──────────────────────────────────────────────────────────

    private void dropUnavailable(TalentHomeSlot slot) {
        slot.setStatus(TalentHomeSlotStatus.CANCELLED);
        slots.save(slot);
        events.publishEvent(new HomeSlotQueueEvent(slot.getJobPostId(), HomeSlotQueueEvent.Outcome.DROPPED_POST_UNAVAILABLE, null));
    }

    private void activate(TalentHomeSlot slot, JobPost post, Integer root, long price, LocalDateTime now) {
        wallet.charge(root, TalentWalletEntryType.HOME_SLOT, price, "home-slot:" + slot.getId());
        slot.setStatus(TalentHomeSlotStatus.ACTIVE);
        slot.setStartsAt(now);
        slot.setEndsAt(now.plusDays(SLOT_DAYS));
        slots.save(slot);
        // Đã gồm Đẩy top.
        post.applyPaidBoost(SLOT_DAYS, now);
        posts.save(post);
        log.info("Home slot activated: slot={}, post={}, root={}, ends={}", slot.getId(), post.getId(), root, slot.getEndsAt());
    }

    private void assertEligible(JobPost post, LocalDateTime now) {
        if (post.getStatus() != JobPostStatus.PUBLISHED) {
            throw new BusinessException(JobPostService.BOOST_NOT_PUBLISHED, "Only published job posts can take a homepage slot.");
        }
        if (expiresSoon(post, now)) {
            throw new BusinessException(JobPostService.BOOST_EXPIRING,
                    "This job post expires within " + JobPostService.BOOST_MIN_REMAINING_HOURS + " hours. Extend its expiry date first.");
        }
    }

    private static boolean expiresSoon(JobPost post, LocalDateTime now) {
        return post.getExpiresAt() != null && post.getExpiresAt().isBefore(now.plusHours(JobPostService.BOOST_MIN_REMAINING_HOURS));
    }

    private boolean hasFreeSlot(LocalDateTime now) {
        return slots.countByStatusAndEndsAtAfter(TalentHomeSlotStatus.ACTIVE, now) < capacity;
    }

    /** Có người đang chờ trước thì người mới không được chen ngang dù vừa có suất trống. */
    private boolean noOneWaiting() {
        return slots.countByStatus(TalentHomeSlotStatus.WAITING) <= 1;
    }

    private void assertCanAfford(Integer root, long price) {
        BigDecimal balance = wallet.snapshot(root).creditsBalance();
        if (balance.compareTo(BigDecimal.valueOf(price)) < 0) {
            throw new BusinessException("TALENT_WALLET_INSUFFICIENT", "Not enough Moov Points: need " + price + ".",
                    Map.of("credits", price, "balanceCredits", balance));
        }
    }

    private Integer rootOf(Integer partnerId) {
        Partner p = partners.findById(partnerId).orElseThrow(() -> new ResourceNotFoundException("Partner not found."));
        return p.resolveTenantRootId();
    }

    private SlotView view(TalentHomeSlot s) {
        Integer position = s.getStatus() == TalentHomeSlotStatus.WAITING
                ? (int) slots.countWaitingAhead(s.getQueuedAt(), s.getId()) + 1 : null;
        return new SlotView(s.getJobPostId(), s.getStatus().name(), s.getStartsAt(), s.getEndsAt(), position);
    }

    private void lockAll() {
        em.createNativeQuery("select pg_advisory_xact_lock(:k)").setParameter("k", LOCK_KEY).getSingleResult();
    }
}
