package com.moovpark.moovparkbackend.services.royalty;

import com.moovpark.moovparkbackend.models.CenterKeyConfig;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.repositories.CenterKeyConfigRepository;
import com.moovpark.moovparkbackend.repositories.EventRegistrationRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Tính phí nền tảng MoovPark thu của COMPLEX (và CENTER gói Hyper License) —
 * NGUỒN CHÂN LÝ DUY NHẤT cho mọi màn hình hiển thị con số này.
 *
 * <p><b>WHY tồn tại (bài học 2026-07-28):</b> trước đây logic này bị chép ở 3
 * nơi độc lập — {@code StatisticsServiceImpl} (dashboard SYSTEM_ADMIN),
 * {@code RevenueLedgerServiceImpl} (trang doanh thu của tenant), mỗi nơi
 * hardcode riêng 0.05. Khi đổi sang % động đọc từ {@code platform_fee_rules},
 * chỉ 1 nơi được sửa ⇒ 2 dashboard báo 2 con số khác nhau mà không ai phát hiện.
 * Gom về đây để không thể lệch lần nữa.</p>
 *
 * <p><b>3 nguồn doanh thu chịu phí</b> (khớp Center Revenue page của chính
 * complex): MoovPass keys của root + Invoice CONFIRMED của các zone con (học
 * phí) + Event CONFIRMED (root + zones).</p>
 *
 * <p><b>Ai chịu phí:</b> COMPLEX luôn chịu. CENTER thường (Trial/Pro/Plus) MIỄN
 * — họ mua gói subscription, không chịu phí nền tảng. Riêng CENTER gói Hyper
 * License = full quyền ngang COMPLEX nên cũng gạch phí.</p>
 */
@Component
@RequiredArgsConstructor
public class PlatformFeeCalculator {

    private final PartnerRepository partnerRepository;
    private final MoovPassKeyRepository keyRepository;
    private final CenterKeyConfigRepository keyConfigRepository;
    private final InvoiceRepository invoiceRepository;
    private final EventRegistrationRepository eventRegistrationRepository;
    private final RoyaltyService royaltyService;

    /**
     * 1 khoản phí đã tính sẵn từ 1 giao dịch của 1 complex.
     *
     * @param base    doanh thu gốc của giao dịch (TRƯỚC khi nhân %)
     * @param feeRate PHÂN SỐ (0.05), không phải percent — nhân thẳng với base
     * @param fee     base × feeRate
     * @param isKey   true nếu nguồn là MoovPass key (đếm volume key riêng)
     */
    public record FeeAccrual(
            LocalDate date,
            String currency,
            Integer complexId,
            String complexName,
            String complexType,
            BigDecimal base,
            BigDecimal feeRate,
            BigDecimal fee,
            boolean isKey
    ) {}

    /**
     * COMPLEX luôn chịu phí; CENTER chỉ chịu khi ở gói Hyper License.
     *
     * WHY static? -> Không đụng field nào của instance. Giữ static để
     * RoyaltyServiceImpl gọi được mà KHÔNG cần inject PlatformFeeCalculator —
     * inject ngược sẽ tạo vòng phụ thuộc (PlatformFeeCalculator đã inject
     * RoyaltyService).
     */
    public static boolean chargesPlatformFee(Partner p) {
        boolean isHyperLicenseCenter = p.getType() == PartnerType.CENTER
                && PlanType.fromDisplayName(p.getPlanName()) == PlanType.HYPER_LICENSE;
        return p.getType() == PartnerType.COMPLEX || isHyperLicenseCenter;
    }

    /**
     * % phí đang áp cho 1 partner, dạng PHÂN SỐ (0.05 = 5%).
     * resolveFeeRate trả về percent (5.00) nên chia 100 tại đây — mọi caller
     * nhân trực tiếp, không ai phải nhớ chia.
     */
    public BigDecimal resolveFeeRateFraction(Integer partnerId) {
        return royaltyService.resolveFeeRate(partnerId, LocalDateTime.now())
                .divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);
    }

    /** Tính accrual cho MỌI complex chịu phí trong khoảng [from, to]. */
    public List<FeeAccrual> computeAll(LocalDateTime from, LocalDateTime to) {
        List<Partner> all = partnerRepository.findAll();

        // Map complexId -> zoneId con. Build 1 lần cho mọi complex.
        Map<Integer, List<Integer>> zonesByParent = all.stream()
                .filter(p -> p.getParentId() != null)
                .collect(Collectors.groupingBy(Partner::getParentId,
                        Collectors.mapping(Partner::getId, Collectors.toList())));

        Map<String, CenterKeyConfig> cfgMap = keyConfigRepository.findByEffectiveToIsNull().stream()
                .collect(Collectors.toMap(
                        c -> c.getCenterId() + "_" + c.getPassType(),
                        c -> c,
                        (existing, replacement) -> existing));

        List<FeeAccrual> out = new ArrayList<>();
        for (Partner complex : all) {
            if (!chargesPlatformFee(complex)) continue;

            Integer rootId = complex.getId();
            String cur = CurrencyResolver.fromCountry(complex.getCountry());
            String name = complex.getName() != null ? complex.getName() : "Unknown";
            String type = complex.getType() != null ? complex.getType().name() : "UNKNOWN";
            List<Integer> zoneIds = zonesByParent.getOrDefault(rootId, List.of());
            BigDecimal feeRate = resolveFeeRateFraction(rootId);

            // SOURCE 1: MoovPass keys của chính complex (zone không tạo key).
            for (MoovPassKey k : keyRepository.findWithDetailsByPartnerIds(List.of(rootId))) {
                if (k.getGeneratedAt().isBefore(from) || k.getGeneratedAt().isAfter(to)) continue;
                BigDecimal base = calculateKeyRevenue(cfgMap.get(rootId + "_" + k.getPassType()), k);
                out.add(new FeeAccrual(k.getGeneratedAt().toLocalDate(), cur, rootId, name, type,
                        base, feeRate, base.multiply(feeRate), true));
            }

            // SOURCE 2: Invoice CONFIRMED của các zone con (học phí).
            if (!zoneIds.isEmpty()) {
                for (Invoice inv : invoiceRepository.findConfirmedInRange(
                        zoneIds, InvoiceStatus.CONFIRMED, from, to)) {
                    BigDecimal base = inv.getAmount() != null ? inv.getAmount() : BigDecimal.ZERO;
                    out.add(new FeeAccrual(inv.getConfirmedAt().toLocalDate(), cur, rootId, name, type,
                            base, feeRate, base.multiply(feeRate), false));
                }
            }

            // SOURCE 3: Event CONFIRMED (complex tổ chức trực tiếp + zones).
            List<Integer> poolIds = new ArrayList<>(zoneIds);
            poolIds.add(rootId);
            for (var reg : eventRegistrationRepository.findConfirmedRevenueInRange(poolIds, from, to)) {
                BigDecimal base = reg.getAmount() != null ? reg.getAmount() : BigDecimal.ZERO;
                out.add(new FeeAccrual(reg.getConfirmedAt().toLocalDate(), cur, rootId, name, type,
                        base, feeRate, base.multiply(feeRate), false));
            }
        }
        return out;
    }

    /**
     * Giá bán thực tế của 1 MoovPass key theo config đang hiệu lực.
     *
     * <p>Entry Pass / Day Pass ưu tiên {@code config.price} (giá gói tính sẵn) để
     * tránh nhân sai duration/usage; các loại khác nhân đơn giá × số lượng thật.</p>
     */
    public BigDecimal calculateKeyRevenue(CenterKeyConfig config, MoovPassKey key) {
        if (config == null) return BigDecimal.ZERO;

        int type = key.getPassType();
        if (type == 1 || type == 2) {
            if (config.getPrice() != null && config.getPrice().compareTo(BigDecimal.ZERO) > 0) {
                return config.getPrice();
            }
        }

        return switch (type) {
            case 1 -> config.getPricePerEntry() != null && key.getTotalSessions() > 0
                    ? config.getPricePerEntry().multiply(BigDecimal.valueOf(key.getTotalSessions()))
                    : nullSafePrice(config);
            case 2 -> config.getPricePerDay() != null && key.getDurationDays() > 0
                    ? config.getPricePerDay().multiply(BigDecimal.valueOf(key.getDurationDays()))
                    : nullSafePrice(config);
            // Session Pass bán số lượng linh hoạt (gói 10 buổi, 20 buổi) → nhân theo buổi thật.
            case 3 -> config.getPricePerSession() != null && key.getTotalSessions() > 0
                    ? config.getPricePerSession().multiply(BigDecimal.valueOf(key.getTotalSessions()))
                    : nullSafePrice(config);
            default -> nullSafePrice(config);
        };
    }

    private BigDecimal nullSafePrice(CenterKeyConfig config) {
        return config.getPrice() != null ? config.getPrice() : BigDecimal.ZERO;
    }
}
