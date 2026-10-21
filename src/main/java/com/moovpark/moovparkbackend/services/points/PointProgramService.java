package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.dto.request.PointRequests.SaveProgramRequest;
import com.moovpark.moovparkbackend.dto.response.PointResponses.ProgramView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointProgram;
import com.moovpark.moovparkbackend.repositories.PointProgramRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Chương trình điểm của tổ hợp (docs/WALLET_POINTS_PLAN.md §3.1, W1): mệnh giá, tên đơn vị, hạn điểm
 * thưởng, trần số dư, bật / tắt.
 *
 * <p>Khoá mệnh giá (luật 7) dùng khoá dòng {@code point_programs}: lần cộng điểm đầu tiên và lần
 * chủ tổ hợp lưu chương trình xếp hàng trên cùng một dòng, nên không thể vừa đổi mệnh giá vừa phát
 * hành điểm theo mệnh giá cũ.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PointProgramService {

    /** Q2: mặc định 1 điểm = 1.000đ. Nước khác: 1 đơn vị tiền — tổ hợp tự sửa trước khi khoá. */
    private static final BigDecimal VND_FACE_VALUE = new BigDecimal("1000.00");
    private static final BigDecimal OTHER_FACE_VALUE = new BigDecimal("1.00");
    /** Q3: điểm thưởng hết hạn sau 90 ngày. */
    private static final int DEFAULT_BONUS_EXPIRY_DAYS = 90;
    /** §4.2: QR tới 300 điểm (300.000đ) không cần PIN. Nước khác: {@link #FOREIGN_DEFAULTS}. */
    private static final int VND_NO_PIN_LIMIT_POINTS = 300;
    /** Q13: trần mặc định 50.000.000đ tiền nạp mỗi ví (nâng từ 5 triệu 2026-10-09). Nước khác: {@link #FOREIGN_DEFAULTS}. */
    private static final BigDecimal VND_MAX_BALANCE_MONEY = new BigDecimal("50000000");

    /**
     * Mặc định của nước khác (1 điểm = 1 đơn vị tiền): trần ≈ 2.000 USD, QR không PIN ≈ 10–15 USD, cùng
     * mức với VN (50 triệu / 300 điểm). Số tròn cố định theo tiền tệ phổ biến — hệ thống chưa có tỷ giá
     * cho mọi tiền tệ. Tiền tệ không có trong bảng: để trống, tổ hợp tự đặt.
     */
    private record ForeignDefaults(int maxBalancePoints, int noPinLimitPoints) {}

    private static final Map<String, ForeignDefaults> FOREIGN_DEFAULTS = Map.ofEntries(
            Map.entry("USD", new ForeignDefaults(2_000, 10)),
            Map.entry("EUR", new ForeignDefaults(2_000, 10)),
            Map.entry("GBP", new ForeignDefaults(1_500, 10)),
            Map.entry("CHF", new ForeignDefaults(2_000, 10)),
            Map.entry("SGD", new ForeignDefaults(2_500, 15)),
            Map.entry("AUD", new ForeignDefaults(3_000, 20)),
            Map.entry("NZD", new ForeignDefaults(3_000, 20)),
            Map.entry("CAD", new ForeignDefaults(3_000, 15)),
            Map.entry("JPY", new ForeignDefaults(300_000, 2_000)),
            Map.entry("KRW", new ForeignDefaults(3_000_000, 15_000)),
            Map.entry("CNY", new ForeignDefaults(15_000, 80)),
            Map.entry("HKD", new ForeignDefaults(15_000, 80)),
            Map.entry("TWD", new ForeignDefaults(60_000, 300)),
            Map.entry("THB", new ForeignDefaults(70_000, 400)),
            Map.entry("MYR", new ForeignDefaults(9_000, 50)),
            Map.entry("IDR", new ForeignDefaults(30_000_000, 200_000)),
            Map.entry("PHP", new ForeignDefaults(100_000, 600)),
            Map.entry("INR", new ForeignDefaults(150_000, 1_000)),
            Map.entry("AED", new ForeignDefaults(7_000, 40)),
            Map.entry("SAR", new ForeignDefaults(7_000, 40)),
            Map.entry("QAR", new ForeignDefaults(7_000, 40)),
            Map.entry("ILS", new ForeignDefaults(7_000, 40)),
            Map.entry("SEK", new ForeignDefaults(20_000, 100)),
            Map.entry("NOK", new ForeignDefaults(20_000, 100)),
            Map.entry("DKK", new ForeignDefaults(15_000, 80)),
            Map.entry("PLN", new ForeignDefaults(8_000, 50)),
            Map.entry("CZK", new ForeignDefaults(45_000, 250)),
            Map.entry("MXN", new ForeignDefaults(35_000, 200)),
            Map.entry("BRL", new ForeignDefaults(10_000, 60)),
            Map.entry("ZAR", new ForeignDefaults(35_000, 200)));

    private final PointProgramRepository programRepository;
    private final PointsAccessGuard accessGuard;
    private final EntityManager entityManager;
    private final PointNameTranslations translations;

    @Transactional(readOnly = true)
    public ProgramView get(CallerContext ctx) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        return programRepository.findByRootPartnerId(root.getId())
                .map(PointProgramService::toView)
                .orElseGet(() -> defaultsFor(root));
    }

    @Transactional
    public ProgramView save(CallerContext ctx, SaveProgramRequest req) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        accessGuard.requireRootOwner(ctx);
        accessGuard.assertPlanAllows(root.getId());

        BigDecimal faceValue = req.faceValue().setScale(2, RoundingMode.HALF_UP);
        PointProgram program = programRepository.findByRootPartnerId(root.getId()).orElse(null);
        if (program == null) {
            program = PointProgram.builder()
                    .rootPartnerId(root.getId())
                    .currencyCode(CurrencyResolver.fromCountry(root.getCountry()))
                    .faceValue(faceValue)
                    .build();
        } else {
            entityManager.refresh(program, LockModeType.PESSIMISTIC_WRITE);
            if (program.isFaceValueLocked() && program.getFaceValue().compareTo(faceValue) != 0) {
                throw new BusinessException("POINT_FACE_VALUE_LOCKED",
                        "Points have already been issued, so the point value can no longer change. "
                                + "Change item prices instead.");
            }
            program.setFaceValue(faceValue);
        }
        program.setEnabled(req.enabled());
        program.setUnitName(req.unitName().trim());
        program.setBonusExpiryDays(req.bonusExpiryDays());
        if (Boolean.TRUE.equals(req.clearMaxBalancePoints())) {
            program.setMaxBalancePoints(null);
        } else if (req.maxBalancePoints() != null) {
            program.setMaxBalancePoints(req.maxBalancePoints());
        } else if (program.getId() == null) {
            program.setMaxBalancePoints(defaultMaxBalance(program.getCurrencyCode(), faceValue));
        }
        if (req.topupGatewayEnabled() != null) program.setTopupGatewayEnabled(req.topupGatewayEnabled());
        if (req.topupTransferEnabled() != null) program.setTopupTransferEnabled(req.topupTransferEnabled());
        if (req.topupCounterEnabled() != null) program.setTopupCounterEnabled(req.topupCounterEnabled());
        if (req.staffAllowancePoints() != null) {
            program.setStaffAllowancePoints(req.staffAllowancePoints() > 0 ? req.staffAllowancePoints() : null);
        }
        if (req.topupVatRate() != null) {
            program.setTopupVatRate(req.topupVatRate().setScale(2, RoundingMode.HALF_UP));
        }
        if (Boolean.TRUE.equals(req.clearNoPinLimitPoints())) {
            program.setNoPinLimitPoints(null);
        } else if (req.noPinLimitPoints() != null) {
            program.setNoPinLimitPoints(req.noPinLimitPoints());
        } else if (program.getId() == null) {
            program.setNoPinLimitPoints(defaultNoPinLimit(program.getCurrencyCode()));
        }
        program = programRepository.save(program);
        translations.saved(PointNameTranslations.PROGRAM, program.getId(), "unitName", program.getUnitName(), root.getId());

        log.info("Points program saved: root={}, enabled={}, faceValue={} {}, locked={}",
                root.getId(), program.isEnabled(), program.getFaceValue(), program.getCurrencyCode(),
                program.isFaceValueLocked());
        return toView(program);
    }

    /**
     * Chương trình phải tồn tại để cộng / trừ điểm — gọi bởi {@code PointWalletService}.
     *
     * @throws BusinessException tổ hợp chưa cấu hình chương trình điểm
     */
    @Transactional(readOnly = true)
    public PointProgram requireProgram(Integer rootId) {
        return programRepository.findByRootPartnerId(rootId)
                .orElseThrow(() -> new BusinessException("POINT_PROGRAM_MISSING",
                        "The complex has not set up its points program yet."));
    }

    /**
     * Chương trình ĐANG MỞ cho khách: root là COMPLEX có cờ gói ({@link PointsAccessGuard#isAvailable}) và
     * chương trình đã bật. Rỗng = app ẩn ví, mọi luồng của khách bị chặn.
     */
    @Transactional(readOnly = true)
    public java.util.Optional<PointProgram> findOpen(Integer rootId) {
        if (!accessGuard.isAvailable(rootId)) return java.util.Optional.empty();
        return programRepository.findByRootPartnerId(rootId).filter(PointProgram::isEnabled);
    }

    /**
     * Khoá mệnh giá ở lần cộng điểm đầu tiên (luật 7). Chạy trong transaction của lần cộng điểm:
     * dòng chương trình bị khoá tới khi transaction đó xong, nên lần lưu chương trình chạy song song
     * phải chờ và sẽ thấy mệnh giá đã khoá.
     */
    @Transactional
    public void lockFaceValueIfNeeded(PointProgram program) {
        if (program.isFaceValueLocked()) return;
        entityManager.refresh(program, LockModeType.PESSIMISTIC_WRITE);
        if (program.isFaceValueLocked()) return;
        program.setFaceValueLockedAt(LocalDateTime.now());
        programRepository.save(program);
        log.info("Points face value locked: root={}, faceValue={} {}",
                program.getRootPartnerId(), program.getFaceValue(), program.getCurrencyCode());
    }

    private static ProgramView defaultsFor(Partner root) {
        String currency = CurrencyResolver.fromCountry(root.getCountry());
        boolean vnd = "VND".equals(currency);
        BigDecimal faceValue = vnd ? VND_FACE_VALUE : OTHER_FACE_VALUE;
        ForeignDefaults foreign = FOREIGN_DEFAULTS.get(currency);
        Integer maxBalance = vnd ? VND_MAX_BALANCE_MONEY.divide(faceValue, 0, RoundingMode.DOWN).intValueExact()
                : foreign != null ? foreign.maxBalancePoints() : null;
        return new ProgramView(null, false, false, vnd ? "điểm" : "points", faceValue, currency,
                DEFAULT_BONUS_EXPIRY_DAYS, maxBalance, false, defaultNoPinLimit(currency), true, true, true, null, null);
    }

    private static Integer defaultNoPinLimit(String currency) {
        if ("VND".equals(currency)) return VND_NO_PIN_LIMIT_POINTS;
        ForeignDefaults foreign = FOREIGN_DEFAULTS.get(currency);
        return foreign != null ? foreign.noPinLimitPoints() : null;
    }

    @Transactional
    public ProgramView updateTopupVatRate(CallerContext ctx, BigDecimal rate) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        if (!ctx.isRootOwner() && ctx.role() != com.moovpark.moovparkbackend.models.enums.StaffRole.ACCOUNTANT) {
            throw new com.moovpark.moovparkbackend.exceptions.ForbiddenException(
                    "Only the root owner or accountant may change top-up VAT.");
        }
        if (rate != null && (rate.signum() < 0 || rate.compareTo(BigDecimal.valueOf(100)) > 0)) {
            throw new BusinessException("Top-up VAT rate must be between 0 and 100.");
        }
        PointProgram program = programRepository.findByRootPartnerId(root.getId())
                .orElseThrow(() -> new BusinessException("POINT_PROGRAM_MISSING", "Set up the points program first."));
        program.setTopupVatRate(rate != null ? rate.setScale(2, RoundingMode.HALF_UP) : null);
        return toView(programRepository.save(program));
    }

    private static Integer defaultMaxBalance(String currency, BigDecimal faceValue) {
        if ("VND".equals(currency)) {
            return VND_MAX_BALANCE_MONEY.divide(faceValue, 0, RoundingMode.DOWN).intValueExact();
        }
        ForeignDefaults foreign = FOREIGN_DEFAULTS.get(currency);
        return foreign != null ? foreign.maxBalancePoints() : null;
    }

    static ProgramView toView(PointProgram p) {
        return new ProgramView(p.getId(), true, p.isEnabled(), p.getUnitName(), p.getFaceValue(),
                p.getCurrencyCode(), p.getBonusExpiryDays(), p.getMaxBalancePoints(), p.isFaceValueLocked(),
                p.getNoPinLimitPoints(), p.isTopupGatewayEnabled(), p.isTopupTransferEnabled(),
                p.isTopupCounterEnabled(), p.getStaffAllowancePoints(), p.getTopupVatRate());
    }
}
