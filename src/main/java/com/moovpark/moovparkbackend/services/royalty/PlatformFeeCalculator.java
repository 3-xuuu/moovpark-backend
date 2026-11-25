package com.moovpark.moovparkbackend.services.royalty;

import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CenterKeyConfig;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.MoovPassSource;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.repositories.CenterKeyConfigRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.models.RevenueLedger;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PlatformFeeRuleRepository;
import com.moovpark.moovparkbackend.services.royalty.impl.RoyaltyServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
 * <p><b>2 nguồn doanh thu chịu phí</b>, cả hai lấy từ root + mọi chi nhánh con:</p>
 * <ol>
 *   <li><b>Invoice CONFIRMED</b> — mọi khoản thu có hoá đơn: học phí, đăng ký
 *       sự kiện, vé website (guest order), nạp buổi MoovPass.</li>
 *   <li><b>MoovPass bán lẻ tại quầy</b> — luồng DUY NHẤT thu tiền mà không sinh
 *       Invoice, nên phải đếm từ bảng key.</li>
 *   <li><b>Hoàn tiền điểm khi đóng ví</b> (ví điểm §7.17) — từ §7.17 royalty tính lúc NẠP: hoá đơn nạp
 *       điểm nằm ở nguồn 1 như mọi hoá đơn (huỷ lần nạp nhầm → hoá đơn REJECTED, tự rơi khỏi nguồn 1).
 *       Đóng ví hoàn tiền mà không đụng hoá đơn nạp nào, nên ở đây trừ dòng {@code POINT_REFUND} (số âm)
 *       của {@code revenue_ledger}. Tiêu điểm không còn tính phí: tiền đó đã tính lúc nạp.</li>
 * </ol>
 *
 * <p><b>Bài học L1 (2026-09-26):</b> trước đây còn SOURCE 3 đếm
 * {@code EventRegistration} CONFIRMED, và SOURCE 1 đếm mọi key của root. Nhưng
 * duyệt đăng ký sự kiện, xác nhận vé website và nạp buổi đều ĐÃ tạo Invoice →
 * phí nền tảng bị tính 2 lần trên sự kiện, vé website, pass kèm học phí; còn
 * nạp buổi thì bị tính lại qua {@code totalSessions} phình ra của key. Luật từ
 * nay: giao dịch nào có Invoice thì CHỈ đếm qua Invoice.</p>
 *
 * <p><b>Ai chịu phí:</b> COMPLEX luôn chịu. CENTER thường (Trial/Pro/Plus) MIỄN
 * — họ mua gói subscription, không chịu phí nền tảng. Riêng CENTER gói Hyper
 * License = full quyền ngang COMPLEX nên cũng gạch phí.</p>
 *
 * <p><b>2 caller (bài học F3 2026-07-31):</b> {@code AdminRevenueService}
 * ({@code computeAll}) dựng trang {@code /admin/system/revenue}, và
 * {@code RoyaltyServiceImpl} ({@code computeForPartner}) dựng kỳ đối soát
 * royalty. Trước đây 2 nơi đọc 2 nguồn dữ liệu khác nhau (bên kia đọc thẳng
 * {@code revenue_ledger}) → gross lệch nhau ở 3 điểm (Event, MoovPass top-up,
 * giá key snapshot cũ). Cả 2 giờ CHỈ gọi qua đây — không còn cách nào lệch.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PlatformFeeCalculator {

    private final PartnerRepository partnerRepository;
    private final MoovPassKeyRepository keyRepository;
    private final CenterKeyConfigRepository keyConfigRepository;
    private final InvoiceRepository invoiceRepository;
    private final RevenueLedgerRepository ledgerRepository;
    // WHY PlatformFeeRuleRepository truc tiep, KHONG phai RoyaltyService?
    // -> RoyaltyServiceImpl.recompute() can goi computeForPartner() o class nay de
    //    ky doi soat khop CHINH XAC /admin/system/revenue (xem javadoc computeForPartner).
    //    Neu class nay inject nguoc RoyaltyService (interface do RoyaltyServiceImpl
    //    implement) se tao VONG PHU THUOC luc Spring khoi tao ca 2 bean bang
    //    constructor injection. Goi logic resolve fee rate qua static method
    //    RoyaltyServiceImpl.resolveFeeRatePercent (khong phai qua Spring DI) —
    //    chia se 1 nguon logic ma khong tao cycle trong bean graph.
    private final PlatformFeeRuleRepository feeRuleRepository;

    /**
     * 1 khoản phí đã tính sẵn từ 1 giao dịch của 1 complex.
     *
     * @param base    doanh thu gốc của giao dịch (TRƯỚC khi nhân %)
     * @param feeRate PHÂN SỐ (0.05), không phải percent — nhân thẳng với base
     * @param fee     base × feeRate
     * @param isKey   true nếu nguồn là MoovPass key (đếm volume key riêng)
     * @param noMoney true nếu nguồn có giá bán ghi nhận bằng 0 (key quầy miễn phí): không cần chứng cứ tiền tệ.
     *                Key chưa có giá ghi nhận mà base tính ra 0 KHÔNG thuộc nhóm này: giá thật chưa biết.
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
            boolean isKey,
            boolean noMoney,
            /** Currency evidence is missing/mixed; keep the row visible for review instead of failing the page. */
            boolean reviewRequired
    ) {
        public FeeAccrual(LocalDate date, String currency, Integer complexId, String complexName, String complexType,
                          BigDecimal base, BigDecimal feeRate, BigDecimal fee, boolean isKey) {
            this(date, currency, complexId, complexName, complexType, base, feeRate, fee, isKey, false, false);
        }

        public FeeAccrual(LocalDate date, String currency, Integer complexId, String complexName, String complexType,
                          BigDecimal base, BigDecimal feeRate, BigDecimal fee, boolean isKey, boolean noMoney) {
            this(date, currency, complexId, complexName, complexType, base, feeRate, fee, isKey, noMoney, false);
        }

        public FeeAccrual markReviewRequired() {
            return new FeeAccrual(date, null, complexId, complexName, complexType, base, feeRate, fee,
                    isKey, noMoney, true);
        }
    }

    /**
     * COMPLEX luôn chịu phí; CENTER chỉ chịu khi ở gói Hyper License.
     *
     * WHY static? -> Không đụng field nào của instance. Gọi được từ
     * RoyaltyServiceImpl (và bất kỳ nơi nào khác) mà không cần tạo/inject
     * instance PlatformFeeCalculator chỉ để check 1 điều kiện.
     */
    public static boolean chargesPlatformFee(Partner p) {
        boolean isHyperLicenseCenter = p.getType() == PartnerType.CENTER
                && PlanType.fromDisplayName(p.getPlanName()) == PlanType.HYPER_LICENSE;
        return p.getType() == PartnerType.COMPLEX || isHyperLicenseCenter;
    }

    /**
     * % phí đang áp cho 1 partner, dạng PHÂN SỐ (0.05 = 5%).
     * resolveFeeRatePercent trả về percent (5.00) nên chia 100 tại đây — mọi
     * caller nhân trực tiếp, không ai phải nhớ chia.
     */
    public BigDecimal resolveFeeRateFraction(Integer partnerId) {
        return RoyaltyServiceImpl.resolveFeeRatePercent(feeRuleRepository, partnerId, LocalDateTime.now())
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

        Map<String, CenterKeyConfig> cfgMap = loadActiveKeyConfigs();

        List<FeeAccrual> out = new ArrayList<>();
        for (Partner complex : all) {
            if (!chargesPlatformFee(complex)) continue;
            List<Integer> zoneIds = zonesByParent.getOrDefault(complex.getId(), List.of());
            List<FeeAccrual> accruals = accrualsForComplex(complex, zoneIds, from, to, cfgMap);
            try {
                currencyOf(accruals);
            } catch (BusinessException e) {
                // D1: one unproven complex must not turn the whole platform report into a 400.
                // Keep its rows with reviewRequired=true so the page still renders and accounting sees them.
                log.warn("Platform fee currency review required for complex {}: {}", complex.getId(), e.getMessage());
                accruals = accruals.stream().map(FeeAccrual::markReviewRequired).toList();
            }
            out.addAll(accruals);
        }
        return out;
    }

    /**
     * Tính accrual cho ĐÚNG 1 partner — dùng bởi RoyaltyServiceImpl.recompute()
     * để 1 kỳ đối soát royalty khớp CHÍNH XÁC con số /admin/system/revenue hiển
     * thị, thay vì recompute() tự đọc lại {@code revenue_ledger} độc lập (nguồn
     * dữ liệu KHÁC — từng lệch nhau ở 3 điểm: thiếu doanh thu Event, thừa
     * MoovPass top-up mà PlatformFeeCalculator không tính, giá key snapshot lúc
     * ghi ledger khác giá {@code CenterKeyConfig} hiện tại). Gộp về 1 nguồn duy
     * nhất loại bỏ khả năng lệch bằng thiết kế, đúng tinh thần "NGUỒN CHÂN LÝ
     * DUY NHẤT" đã nêu ở class javadoc.
     */
    public List<FeeAccrual> computeForPartner(Integer partnerId, LocalDateTime from, LocalDateTime to) {
        Partner partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));
        List<Integer> zoneIds = partnerRepository.findIdsByParentId(partnerId);
        List<FeeAccrual> accruals = accrualsForComplex(partner, zoneIds, from, to, loadActiveKeyConfigs());
        try {
            currencyOf(accruals);
            return accruals;
        } catch (BusinessException e) {
            log.warn("Platform fee currency review required for complex {}: {}", partnerId, e.getMessage());
            return accruals.stream().map(FeeAccrual::markReviewRequired).toList();
        }
    }

    /**
     * One evidenced currency for a monetary total; an empty source has no currency.
     * A counter key sold at a recorded price of 0 carries no money, so it needs no currency evidence and cannot mix currencies.
     */
    public static String currencyOf(List<FeeAccrual> accruals) {
        String currency = null;
        for (FeeAccrual accrual : accruals) {
            if (accrual.noMoney()) continue;
            String source = accrual.currency();
            if (source == null || source.isBlank() || currency != null && !currency.equals(source)) {
                throw new BusinessException("ROYALTY_CURRENCY_REVIEW_REQUIRED",
                        "Platform fee sources contain mixed or unknown currencies. Reconcile currency evidence before calculating royalty.");
            }
            currency = source;
        }
        return currency;
    }

    private Map<String, CenterKeyConfig> loadActiveKeyConfigs() {
        return keyConfigRepository.findByEffectiveToIsNull().stream()
                .collect(Collectors.toMap(
                        c -> c.getCenterId() + "_" + c.getPassType(),
                        c -> c,
                        (existing, replacement) -> existing));
    }

    /** Lõi tính 2 nguồn doanh thu chịu phí cho 1 complex — dùng chung bởi computeAll/computeForPartner. */
    private List<FeeAccrual> accrualsForComplex(Partner complex, List<Integer> zoneIds,
            LocalDateTime from, LocalDateTime to, Map<String, CenterKeyConfig> cfgMap) {
        Integer rootId = complex.getId();
        String name = complex.getName() != null ? complex.getName() : "Unknown";
        String type = complex.getType() != null ? complex.getType().name() : "UNKNOWN";
        BigDecimal feeRate = resolveFeeRateFraction(rootId);

        // Complex/Center TRỰC TIẾP tổ chức lớp/sự kiện (không qua zone) VẪN tính —
        // chỉ CENTER/COMPLEX không có chi nhánh con mới lộ ra: zoneIds rỗng thì
        // query Invoice cũ (chỉ theo zoneIds) bỏ sót TOÀN BỘ học phí ghi thẳng lên
        // chính nó. Bug có từ truoc, phat hien 2026-07-31 khi 1 CENTER Hyper
        // License khong co chi nhanh con hoc phi S$1000 chi hien S$10 (khoan le
        // tu MoovPass/Event) — query Invoice return rong vi zoneIds.isEmpty().
        List<Integer> poolIds = new ArrayList<>(zoneIds);
        poolIds.add(rootId);

        List<FeeAccrual> out = new ArrayList<>();

        // SOURCE 1: Invoice CONFIRMED của root + chi nhánh con (học phí, sự kiện, vé website, nạp buổi).
        for (Invoice inv : invoiceRepository.findConfirmedInRange(
                poolIds, InvoiceStatus.CONFIRMED, from, to)) {
            BigDecimal base = inv.getAmount() != null ? inv.getAmount() : BigDecimal.ZERO;
            // A confirmed invoice of amount 0 with NO currency (free enrolment, fully-discounted charge) carries no
            // money, so it needs no currency evidence. A zero invoice that DOES name a currency still counts, so a
            // mixed-currency history cannot hide behind net-zero rows. Without this, one NULL-currency zero invoice
            // left reviewRequired stuck on the whole period (TC-E-15, prod tenant 56: 31 such invoices).
            boolean noCurrencyZeroInvoice = base.signum() == 0
                    && (inv.getCurrencyCode() == null || inv.getCurrencyCode().isBlank());
            out.add(new FeeAccrual(inv.getConfirmedAt().toLocalDate(), inv.getCurrencyCode(), rootId, name, type,
                    base, feeRate, base.multiply(feeRate), false, noCurrencyZeroInvoice));
        }

        // SOURCE 2: MoovPass bán lẻ tại quầy của root + chi nhánh con. Chi nhánh được
        // uỷ quyền MANAGE_MOOVPASS cũng phát hành key (L4) nên quét cả poolIds.
        for (MoovPassKey k : keyRepository.findForRevenueByPartnerIds(poolIds, from, to)) {
            if (!isCounterSale(k)) continue;
            BigDecimal base = k.getIssuePrice() != null
                    ? k.getIssuePrice()
                    : calculateKeyRevenue(cfgMap.get(rootId + "_" + k.getPassType()), k);
            String currency = k.getIssuePrice() != null ? k.getIssueCurrencyCode() : null;
            boolean recordedFree = k.getIssuePrice() != null && k.getIssuePrice().signum() == 0;
            out.add(new FeeAccrual(k.getGeneratedAt().toLocalDate(), currency, rootId, name, type,
                    base, feeRate, base.multiply(feeRate), true, recordedFree));
        }

        // SOURCE 3: dòng ledger ÂM — hoàn tiền điểm khi đóng ví (§7.17) và hoàn tiền / quy đổi credit khi học viên
        // rút lớp (ENROLLMENT_REFUND, TC-M-24). Hoá đơn gốc vẫn CONFIRMED sau refund/credit nên nguồn 1 không tự giảm;
        // dòng đảo được tính vào kỳ chứa occurred_at của nó (kỳ hiện tại), KHÔNG sửa kỳ đã chốt của hoá đơn gốc.
        for (RevenueLedger r : ledgerRepository.findByComplexIdAndSourceTypeInAndOccurredAtBetween(
                rootId, NEGATIVE_LEDGER_SOURCES, from, to)) {
            BigDecimal base = r.getGrossAmount();
            out.add(new FeeAccrual(r.getOccurredAt().toLocalDate(), r.getCurrencyCode(), rootId, name, type,
                    base, feeRate, base.multiply(feeRate), false));
        }

        return out;
    }

    private static final List<RevenueSourceType> NEGATIVE_LEDGER_SOURCES =
            List.of(RevenueSourceType.POINT_REFUND, RevenueSourceType.ENROLLMENT_REFUND);

    /**
     * TC-M-24: tổng dòng điều chỉnh âm do refund/credit (ENROLLMENT_REFUND) của một root trong kỳ — số âm hoặc 0.
     * Đã nằm TRONG gross của {@link #computeForPartner}; tách riêng để kỳ royalty lưu lại và đối soát với ledger.
     */
    public long refundCreditTotal(Integer rootId, LocalDateTime from, LocalDateTime to) {
        return ledgerRepository.findByComplexIdAndSourceTypeInAndOccurredAtBetween(
                        rootId, List.of(RevenueSourceType.ENROLLMENT_REFUND), from, to).stream()
                .map(RevenueLedger::getGrossAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(0, RoundingMode.HALF_UP).longValue();
    }

    /**
     * Key bán lẻ tại quầy — loại DUY NHẤT thu tiền mà không có Invoice riêng.
     * Pass kèm học phí nằm trong Invoice đăng ký lớp; key của vé website nằm
     * trong Invoice của guest order.
     *
     * <p>Giá lấy {@code issuePrice} (snapshot lúc bán) chứ không tính lại từ
     * {@code totalSessions}: mỗi lần nạp buổi làm tăng {@code totalSessions} và
     * đã có Invoice top-up riêng. Chỉ key cũ chưa có snapshot mới tính theo config.</p>
     */
    static boolean isCounterSale(MoovPassKey k) {
        return k.getSource() == MoovPassSource.STANDALONE_PURCHASE && k.getGuestOrderId() == null;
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
