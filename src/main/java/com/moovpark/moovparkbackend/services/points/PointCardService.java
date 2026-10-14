package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointCardSetting;
import com.moovpark.moovparkbackend.models.PointProgram;
import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.PointWalletStatus;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PointCardSettingRepository;
import com.moovpark.moovparkbackend.repositories.PointOrderRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import com.moovpark.moovparkbackend.services.points.PointOwnerResolver.Owner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Con tiêu bằng thẻ MoovPass (W6, docs/WALLET_POINTS_PLAN.md §7.12, Q10). QR thẻ là QR tĩnh (mã thẻ), nên:
 * <ul>
 *   <li>mặc định TẮT — phụ huynh tự bật từng thẻ trong app;</li>
 *   <li>hạn mức điểm mỗi ngày, tối đa bằng trần không-PIN của chương trình (không có PIN nào để hỏi);</li>
 *   <li>trừ vào ví của phụ huynh chủ thẻ, mọi luật ví giữ nguyên (thưởng trước, khu cho thuê chỉ nhận điểm nạp).</li>
 * </ul>
 * "Ngày" tính theo giờ của tổ hợp ({@code app.points.zone}), không theo giờ máy chủ.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PointCardService {

    private final MoovPassKeyRepository keyRepository;
    private final PartnerRepository partnerRepository;
    private final PointCardSettingRepository settingRepository;
    private final PointOrderRepository orderRepository;
    private final PointWalletRepository walletRepository;
    private final PointWalletService walletService;
    private final PointProgramService programService;

    @Value("${app.points.zone:Asia/Ho_Chi_Minh}")
    private String zone;

    public record CardView(Integer keyId, String keyCodeTail, String childName, boolean enabled,
                           int dailyLimitPoints, int usedTodayPoints, Integer maxDailyLimitPoints) {}

    /** Thẻ quét được ở quầy: ví để trừ, thẻ, và số điểm còn được trừ hôm nay. */
    public record ChargeableCard(MoovPassKey key, PointCardSetting setting, PointWallet wallet, int remainingToday) {}

    // ───────────────────────────── app (phụ huynh) ─────────────────────────────

    @Transactional(readOnly = true)
    public List<CardView> listForParent(Owner owner) {
        requireParent(owner);
        PointProgram program = programService.findOpen(owner.rootId()).orElse(null);
        if (program == null) return List.of();
        List<MoovPassKey> keys = parentKeysInTree(owner);
        Map<Integer, PointCardSetting> settings = settingRepository
                .findByMoovPassKeyIdIn(keys.stream().map(MoovPassKey::getId).toList()).stream()
                .collect(Collectors.toMap(PointCardSetting::getMoovPassKeyId, Function.identity()));
        Integer cap = program.getNoPinLimitPoints();
        Map<Integer, Integer> used = usedToday(keys.stream().map(MoovPassKey::getId).toList());
        return keys.stream().map(k -> {
            PointCardSetting s = settings.get(k.getId());
            int limit = s != null ? s.getDailyLimitPoints() : defaultLimit(cap);
            return new CardView(k.getId(), tail(k.getKeyCode()), k.displayChildName(), s != null && s.isEnabled(),
                    limit, used.getOrDefault(k.getId(), 0), cap);
        }).toList();
    }

    @Transactional
    public CardView save(Owner owner, Integer keyId, boolean enabled, int dailyLimitPoints) {
        requireParent(owner);
        PointProgram program = programService.findOpen(owner.rootId()).orElseThrow(() ->
                new BusinessException("POINT_PROGRAM_DISABLED", "The points wallet is turned off."));
        MoovPassKey key = parentKeysInTree(owner).stream().filter(k -> k.getId().equals(keyId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("MoovPass card not found: #" + keyId));
        Integer cap = program.getNoPinLimitPoints();
        if (dailyLimitPoints < 1 || (cap != null && dailyLimitPoints > cap)) {
            throw new BusinessException("POINT_CARD_LIMIT_INVALID",
                    "The daily limit must be between 1 and %s points.".formatted(cap != null ? cap : "any"));
        }
        PointWallet wallet = walletService.getOrCreate(owner.rootId(), PointWalletOwnerType.PARENT, owner.id());
        PointCardSetting setting = settingRepository.findByMoovPassKeyId(keyId)
                .orElseGet(() -> PointCardSetting.builder().moovPassKeyId(keyId).build());
        setting.setWalletId(wallet.getId());
        setting.setEnabled(enabled);
        setting.setDailyLimitPoints(dailyLimitPoints);
        setting.setUpdatedByUserId(owner.userId());
        settingRepository.save(setting);
        log.info("Points card setting saved: key={}, wallet={}, enabled={}, dailyLimit={}",
                keyId, wallet.getId(), enabled, dailyLimitPoints);
        return new CardView(key.getId(), tail(key.getKeyCode()), key.displayChildName(), enabled, dailyLimitPoints,
                usedToday(keyId), cap);
    }

    // ───────────────────────────── quầy ─────────────────────────────

    /**
     * Mã quét được là mã thẻ MoovPass của cây này? {@code forUpdate}: khoá cài đặt thẻ (lúc trừ) để hai quầy không
     * cùng vượt hạn mức ngày.
     *
     * @return {@code null} nếu mã không phải thẻ MoovPass của cây này — bên gọi báo "QR không hợp lệ"
     * @throws BusinessException {@code POINT_CARD_NOT_ENABLED} thẻ đúng nhưng phụ huynh chưa bật / thẻ đã thu hồi
     */
    @Transactional
    public ChargeableCard findChargeable(Partner root, String rawCode, boolean forUpdate) {
        if (rawCode == null || rawCode.isBlank()) return null;
        MoovPassKey key = keyRepository.findByKeyCode(rawCode.trim()).orElse(null);
        if (key == null || !root.getId().equals(rootOf(key))) return null;
        var setting = forUpdate
                ? settingRepository.findByMoovPassKeyIdForUpdate(key.getId())
                : settingRepository.findByMoovPassKeyId(key.getId());
        if (key.isRevoked() || key.getParentId() == null || setting.isEmpty() || !setting.get().isEnabled()) {
            throw new BusinessException("POINT_CARD_NOT_ENABLED",
                    "Paying with this MoovPass card is not turned on — the parent turns it on in the app.");
        }
        PointWallet wallet = walletRepository.findById(setting.get().getWalletId()).orElseThrow();
        if (wallet.getStatus() == PointWalletStatus.LOCKED) {
            throw new BusinessException("POINT_WALLET_LOCKED", "This points wallet is locked.");
        }
        int remaining = Math.max(0, setting.get().getDailyLimitPoints() - usedToday(key.getId()));
        return new ChargeableCard(key, setting.get(), wallet, remaining);
    }

    // ───────────────────────────── helpers ─────────────────────────────

    private int usedToday(Integer keyId) {
        ZoneId tz = ZoneId.of(zone);
        LocalDate today = LocalDate.now(tz);
        LocalDateTime from = today.atStartOfDay(tz).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
        LocalDateTime to = today.plusDays(1).atStartOfDay(tz).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
        return (int) orderRepository.sumCardPointsBetween(keyId, from, to);
    }

    private Map<Integer, Integer> usedToday(List<Integer> keyIds) {
        if (keyIds.isEmpty()) return Map.of();
        ZoneId tz = ZoneId.of(zone);
        LocalDate today = LocalDate.now(tz);
        LocalDateTime from = today.atStartOfDay(tz).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
        LocalDateTime to = today.plusDays(1).atStartOfDay(tz).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
        return orderRepository.sumCardPointsBetweenByKeyIds(keyIds, from, to).stream()
                .collect(Collectors.toMap(r -> ((Number) r[0]).intValue(), r -> ((Number) r[1]).intValue()));
    }

    private List<MoovPassKey> parentKeysInTree(Owner owner) {
        return keyRepository.findByParentIdOrderByGeneratedAtDesc(owner.id()).stream()
                .filter(k -> !k.isRevoked())
                .filter(k -> owner.rootId().equals(rootOf(k)))
                .toList();
    }

    private Integer rootOf(MoovPassKey key) {
        return key.getPartnerId() == null ? null
                : partnerRepository.findById(key.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
    }

    private static void requireParent(Owner owner) {
        if (owner.type() != PointWalletOwnerType.PARENT) {
            throw new com.moovpark.moovparkbackend.exceptions.ForbiddenException("MoovPass cards belong to parents.");
        }
    }

    /** Gợi ý ban đầu: một nửa trần không-PIN (VN: 150 điểm = 150.000đ), đủ một bữa xế. */
    private static int defaultLimit(Integer cap) {
        return cap != null ? Math.max(1, cap / 2) : 100;
    }

    private static String tail(String keyCode) {
        return keyCode == null ? null : keyCode.length() <= 4 ? keyCode : keyCode.substring(keyCode.length() - 4);
    }
}
