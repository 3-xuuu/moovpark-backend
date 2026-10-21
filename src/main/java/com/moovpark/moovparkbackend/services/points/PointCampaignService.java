package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointTopupCampaign;
import com.moovpark.moovparkbackend.models.enums.PointTopupStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.PointTopupCampaignRepository;
import com.moovpark.moovparkbackend.repositories.PointTopupRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Chiến dịch thưởng khi nạp (W6, docs/WALLET_POINTS_PLAN.md §7.14).
 *
 * <ul>
 *   <li>Áp lúc TẠO lần nạp (khách chọn gói lúc chiến dịch còn chạy thì được, dù trả tiền sau) — như giá khoá lúc đặt.</li>
 *   <li>Nhiều chiến dịch cùng chạy: lấy cái có lợi nhất cho khách, KHÔNG cộng dồn (dễ hiểu, dễ kiểm soát chi phí).</li>
 *   <li>Phần thưởng thêm là điểm THƯỞNG (luật 6: giá gói = điểm nạp × mệnh giá, ưu đãi chỉ nằm ở điểm thưởng).</li>
 *   <li>Giờ bắt đầu / kết thúc: admin nhập theo giờ tổ hợp; DB lưu giờ máy chủ như mọi cột khác.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PointCampaignService {

    private final PointTopupCampaignRepository campaignRepository;
    private final PointTopupRepository topupRepository;
    private final PointsAccessGuard accessGuard;
    private final PointNameTranslations translations;

    @Value("${app.points.zone:Asia/Ho_Chi_Minh}")
    private String zone;

    /** {@code startsAt} / {@code endsAt}: giờ tổ hợp. */
    public record CampaignView(Integer id, String name, Integer bonusPercent, Integer bonusPoints, boolean firstTopupOnly,
                               LocalDateTime startsAt, LocalDateTime endsAt, boolean enabled, boolean runningNow) {}

    public record SaveCampaignRequest(String name, Integer bonusPercent, Integer bonusPoints, Boolean firstTopupOnly,
                                      LocalDateTime startsAt, LocalDateTime endsAt, Boolean enabled) {}

    /** Chiến dịch áp cho một lần nạp và số điểm thưởng thêm. */
    public record Applied(PointTopupCampaign campaign, int extraPoints) {}

    @Transactional(readOnly = true)
    public List<CampaignView> list(CallerContext ctx) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        boolean finance = ctx.isRootOwner()
                || (ctx.persona() == CallerContext.Persona.ROOT_STAFF && ctx.role() == StaffRole.ACCOUNTANT);
        if (!finance) throw new ForbiddenException("Only the owner or the accountant can see campaigns.");
        LocalDateTime now = LocalDateTime.now();
        return campaignRepository.findByRootPartnerIdOrderByStartsAtDescIdDesc(root.getId()).stream()
                .map(c -> toView(c, now)).toList();
    }

    @Transactional
    public List<CampaignView> save(CallerContext ctx, Integer actorUserId, Integer id, SaveCampaignRequest req) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        accessGuard.requireRootOwner(ctx);
        accessGuard.assertPlanAllows(root.getId());
        if (req.name() == null || req.name().isBlank() || req.startsAt() == null || req.endsAt() == null) {
            throw new BusinessException("POINT_CAMPAIGN_INVALID", "Name, start and end are required.");
        }
        if (!req.endsAt().isAfter(req.startsAt())) {
            throw new BusinessException("POINT_CAMPAIGN_INVALID", "The campaign must end after it starts.");
        }
        boolean percent = req.bonusPercent() != null;
        boolean fixed = req.bonusPoints() != null;
        if (percent == fixed
                || (percent && (req.bonusPercent() < 1 || req.bonusPercent() > 200))
                || (fixed && req.bonusPoints() < 1)) {
            throw new BusinessException("POINT_CAMPAIGN_INVALID",
                    "Give either a bonus percent (1–200) or a fixed number of bonus points.");
        }
        PointTopupCampaign c = id == null
                ? PointTopupCampaign.builder().rootPartnerId(root.getId()).enabled(true).build()
                : campaignRepository.findById(id).filter(x -> x.getRootPartnerId().equals(root.getId()))
                        .orElseThrow(() -> new ResourceNotFoundException("Campaign not found: #" + id));
        c.setName(req.name().trim().length() > 120 ? req.name().trim().substring(0, 120) : req.name().trim());
        c.setBonusPercent(req.bonusPercent());
        c.setBonusPoints(req.bonusPoints());
        c.setFirstTopupOnly(Boolean.TRUE.equals(req.firstTopupOnly()));
        c.setStartsAt(toServer(req.startsAt()));
        c.setEndsAt(toServer(req.endsAt()));
        if (req.enabled() != null) c.setEnabled(req.enabled());
        c.setUpdatedByUserId(actorUserId);
        campaignRepository.save(c);
        translations.saved(PointNameTranslations.CAMPAIGN, c.getId(), "name", c.getName(), root.getId());
        log.info("Points campaign saved: root={}, campaign={}, percent={}, fixed={}, firstOnly={}, {} → {}, enabled={}",
                root.getId(), c.getId(), c.getBonusPercent(), c.getBonusPoints(), c.isFirstTopupOnly(),
                c.getStartsAt(), c.getEndsAt(), c.isEnabled());
        return list(ctx);
    }

    /**
     * Chiến dịch có lợi nhất cho một lần nạp {@code paidPoints} điểm nạp, ngay lúc này. {@code walletId} null = ví chưa có
     * (coi như lần nạp đầu).
     */
    @Transactional(readOnly = true)
    public Optional<Applied> best(Integer rootId, Integer walletId, int paidPoints) {
        return picker(rootId, walletId).best(paidPoints);
    }

    /**
     * Cùng luật với {@link #best}, nhưng chỉ tra DB một lần cho cả danh sách gói nạp.
     *
     * <p>WHY: màn chọn gói gọi {@code best} cho từng gói — mỗi lần lại {@code findActive} +
     * {@code existsByWalletIdAndStatus} với tham số y hệt (N+1, docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.12).</p>
     */
    @Transactional(readOnly = true)
    public Picker picker(Integer rootId, Integer walletId) {
        List<PointTopupCampaign> active = campaignRepository.findActive(rootId, LocalDateTime.now());
        if (active.isEmpty()) return new Picker(List.of());
        boolean firstTopup = walletId == null || !topupRepository.existsByWalletIdAndStatus(walletId, PointTopupStatus.PAID);
        return new Picker(active.stream().filter(c -> !c.isFirstTopupOnly() || firstTopup).toList());
    }

    /** Chiến dịch đang chạy mà ví này hưởng được — đã lọc sẵn, chỉ còn chọn theo số điểm nạp. */
    public record Picker(List<PointTopupCampaign> eligible) {
        public Optional<Applied> best(int paidPoints) {
            return eligible.stream()
                    .map(c -> new Applied(c, c.extraFor(paidPoints)))
                    .filter(a -> a.extraPoints() > 0)
                    .max(Comparator.comparingInt(Applied::extraPoints));
        }
    }

    private CampaignView toView(PointTopupCampaign c, LocalDateTime now) {
        boolean running = c.isEnabled() && !c.getStartsAt().isAfter(now) && c.getEndsAt().isAfter(now);
        return new CampaignView(c.getId(), c.getName(), c.getBonusPercent(), c.getBonusPoints(), c.isFirstTopupOnly(),
                toVenue(c.getStartsAt()), toVenue(c.getEndsAt()), c.isEnabled(), running);
    }

    private LocalDateTime toServer(LocalDateTime venueTime) {
        return venueTime.atZone(ZoneId.of(zone)).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }

    private LocalDateTime toVenue(LocalDateTime serverTime) {
        return serverTime.atZone(ZoneId.systemDefault()).withZoneSameInstant(ZoneId.of(zone)).toLocalDateTime();
    }
}
