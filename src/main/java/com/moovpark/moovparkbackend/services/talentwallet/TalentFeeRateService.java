package com.moovpark.moovparkbackend.services.talentwallet;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentFeeRate;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentFeeRateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Mức phí Talent theo thứ tự ưu tiên: mức riêng của trung tâm gốc, rồi mức mặc định admin đặt, rồi cấu hình
 * {@code app.talent-wallet.fee-rate-bps} (khi admin chưa đặt gì).
 *
 * <p>Mức được chụp vào placement lúc Hired ({@code TalentPlacementService}), nên đổi mức chỉ áp cho gia sư giao từ đó
 * về sau; gia sư đang dạy giữ mức đã thoả thuận lúc nhận.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentFeeRateService {

    /** 50%: trên mức này gần như chắc chắn là gõ nhầm (5000 thay vì 500). Khớp CHECK của bảng. */
    public static final int MAX_BPS = 5000;

    private final TalentFeeRateRepository repository;
    private final PartnerRepository partnerRepository;
    private final TalentWalletPolicy policy;

    public record Override(Integer partnerId, String partnerName, int feeRateBps, LocalDateTime updatedAt) {}

    public record Settings(int defaultFeeRateBps, boolean defaultFromConfig, List<Override> overrides) {}

    /** Mức áp cho trung tâm gốc {@code rootPartnerId}. */
    @Transactional(readOnly = true)
    public int rateFor(Integer rootPartnerId) {
        if (rootPartnerId != null) {
            var own = repository.findByPartnerId(rootPartnerId);
            if (own.isPresent()) return own.get().getFeeRateBps();
        }
        return defaultRate();
    }

    @Transactional(readOnly = true)
    public int defaultRate() {
        return repository.findByPartnerIdIsNull().map(TalentFeeRate::getFeeRateBps).orElse(policy.defaultFeeRateBps());
    }

    @Transactional(readOnly = true)
    public Settings settings() {
        List<TalentFeeRate> rows = repository.findByPartnerIdIsNotNullOrderByPartnerIdAsc();
        Map<Integer, Partner> partners = partnerRepository.findAllById(rows.stream().map(TalentFeeRate::getPartnerId).toList())
                .stream().collect(Collectors.toMap(Partner::getId, Function.identity()));
        List<Override> overrides = rows.stream().map(r -> new Override(r.getPartnerId(),
                partners.containsKey(r.getPartnerId()) ? partners.get(r.getPartnerId()).getName() : null,
                r.getFeeRateBps(), r.getUpdatedAt() != null ? r.getUpdatedAt() : r.getCreatedAt())).toList();
        return new Settings(defaultRate(), repository.findByPartnerIdIsNull().isEmpty(), overrides);
    }

    @Transactional
    public Settings setDefault(int feeRateBps, Integer userId) {
        assertBps(feeRateBps);
        TalentFeeRate row = repository.findByPartnerIdIsNull().orElseGet(() -> TalentFeeRate.builder().build());
        row.setFeeRateBps(feeRateBps);
        row.setUpdatedByUserId(userId);
        repository.save(row);
        log.info("Talent default fee rate set to {}bps by user={}", feeRateBps, userId);
        return settings();
    }

    /** Mức riêng chỉ đặt cho trung tâm gốc: phí và ví đều tính theo trung tâm gốc. */
    @Transactional
    public Settings setForPartner(Integer partnerId, int feeRateBps, Integer userId) {
        assertBps(feeRateBps);
        Partner partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: #" + partnerId));
        if (partner.getParentId() != null) {
            throw new BusinessException("TALENT_FEE_RATE_ROOT_ONLY",
                    "Set the Talent fee on the head center; branches use the head center's rate.");
        }
        TalentFeeRate row = repository.findByPartnerId(partnerId)
                .orElseGet(() -> TalentFeeRate.builder().partnerId(partnerId).build());
        row.setFeeRateBps(feeRateBps);
        row.setUpdatedByUserId(userId);
        repository.save(row);
        log.info("Talent fee rate for partner={} set to {}bps by user={}", partnerId, feeRateBps, userId);
        return settings();
    }

    /** Bỏ mức riêng: trung tâm quay về mức mặc định. */
    @Transactional
    public Settings clearForPartner(Integer partnerId, Integer userId) {
        repository.findByPartnerId(partnerId).ifPresent(repository::delete);
        log.info("Talent fee rate override for partner={} removed by user={}", partnerId, userId);
        return settings();
    }

    private static void assertBps(int feeRateBps) {
        if (feeRateBps < 0 || feeRateBps > MAX_BPS) {
            throw new BusinessException("TALENT_FEE_RATE_RANGE", "The Talent fee must be between 0% and 50%.");
        }
    }
}
