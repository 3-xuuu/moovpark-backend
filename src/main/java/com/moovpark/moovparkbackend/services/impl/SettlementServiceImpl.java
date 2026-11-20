package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.SettlementResponses.BranchSettlementRow;
import com.moovpark.moovparkbackend.dto.response.SettlementResponses.RoyaltyPeriodView;
import com.moovpark.moovparkbackend.dto.response.SettlementResponses.RoyaltyReport;
import com.moovpark.moovparkbackend.dto.response.SettlementResponses.SettlementDirection;
import com.moovpark.moovparkbackend.dto.response.SettlementResponses.SettlementReport;
import com.moovpark.moovparkbackend.dto.response.SettlementResponses.SettlementStatus;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.BranchSettlementPeriod;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RoyaltyPeriod;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.repositories.BranchSettlementPeriodRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.repositories.RoyaltyPeriodRepository;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.OperatingUnitService;
import com.moovpark.moovparkbackend.services.SettlementService;
import com.moovpark.moovparkbackend.services.royalty.PlatformFeeCalculator;
import com.moovpark.moovparkbackend.services.royalty.RoyaltyService;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * P3 — xem {@link SettlementService}.
 *
 * <p><b>Hai nguồn số, hai luật khác nhau, cố ý:</b></p>
 * <ul>
 *   <li><b>Hoa hồng</b> = {@code SUM(complex_net)} trên các dòng của chi nhánh, TÍNH CẢ
 *       dòng đảo (huỷ đăng ký thì hoa hồng huỷ theo). Không nhân lại tỷ lệ hiện hành —
 *       mỗi dòng sổ đã snapshot tỷ lệ lúc ghi, nên đổi tỷ lệ không sửa số kỳ cũ.</li>
 *   <li><b>Tiền đang giữ</b> = query custody của L5, LOẠI dòng đảo (huỷ không làm tiền
 *       rời két của node đang giữ). C12/A11-04 tính lại dòng hoàn ngoài đã có exit
 *       REFUNDED_OUTSIDE vì khoản đó thực sự rời két.</li>
 * </ul>
 *
 * <p>Vì vậy {@code sellerGross} (cơ sở hoa hồng) và {@code collected} (tiền đã thu) có thể
 * lệch nhau đúng bằng phần đã huỷ — đó là thông tin, không phải lỗi làm tròn.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SettlementServiceImpl implements SettlementService {

    /** Dòng đảo mặc định; query custody tính lại hoàn ngoài đã xác minh, hoa hồng vẫn giữ mọi dòng có dấu. */
    private static final List<RevenueSourceType> REVERSAL_TYPES =
            java.util.Arrays.stream(RevenueSourceType.values()).filter(RevenueSourceType::isReversal).toList();

    private final CallerContextService callerContextService;
    private final RevenueLedgerRepository ledgerRepository;
    private final BranchSettlementPeriodRepository settlementPeriodRepository;
    private final PartnerRepository partnerRepository;
    private final RoyaltyPeriodRepository royaltyPeriodRepository;
    private final RoyaltyService royaltyService;
    private final PlatformFeeCalculator platformFeeCalculator;
    private final OperatingUnitService operatingUnitService;

    // ──────────────────── Với chi nhánh ────────────────────

    @Override
    @Transactional(readOnly = true,
            isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ,
            propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public SettlementReport getBranchSettlement(User caller, String period) {
        var ctx = callerContextService.resolve(caller);
        YearMonth ym = parsePeriod(period);
        LocalDate from = ym.atDay(1);
        LocalDate to = ym.atEndOfMonth();
        LocalDateTime fromDt = from.atStartOfDay();
        LocalDateTime toDt = to.atTime(LocalTime.MAX);

        Partner node = partnerRepository.findById(ctx.partnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + ctx.partnerId()));

        return ctx.isRootNode()
                ? rootReport(node, ym, from, to, fromDt, toDt)
                : branchReport(node, ym, from, to, fromDt, toDt);
    }

    private SettlementReport rootReport(Partner root, YearMonth ym, LocalDate from, LocalDate to,
                                        LocalDateTime fromDt, LocalDateTime toDt) {
        var currencyGroups = ledgerRepository.settlementCurrencyGroupsComplex(root.getId(), fromDt, toDt);
        // [zoneId, sumGross, sumComplexNet, count] — cơ sở hoa hồng, tính cả dòng đảo.
        var commissionRows = ledgerRepository.settlementByBranchComplex(root.getId(), fromDt, toDt);
        // [zoneId, custodianNodeId, sumCash, unclassifiedRows] — tiền đang giữ theo cash movement (C12), loại dòng đảo (L5).
        var custodyRows = ledgerRepository.custodyByBranchComplex(root.getId(), REVERSAL_TYPES,
                RevenueLedgerServiceImpl.CASH_SOURCES, fromDt, toDt);

        Map<Integer, List<Object[]>> custodyByBranch = custodyRows.stream()
                .collect(Collectors.groupingBy(r -> (Integer) r[0], LinkedHashMap::new, Collectors.toList()));

        // WHY union 2 tập khoá: một chi nhánh có thể chỉ xuất hiện ở một bên — bán rồi huỷ
        // hết (còn dòng hoa hồng = 0, không còn dòng custody) hoặc ngược lại. Thiếu khoá
        // nào thì dòng đó biến mất khỏi bảng đối soát, đúng kiểu lỗi khó thấy nhất.
        var branchIds = new java.util.LinkedHashSet<Integer>();
        commissionRows.forEach(r -> branchIds.add((Integer) r[0]));
        branchIds.addAll(custodyByBranch.keySet());
        currencyGroups.stream().filter(r -> r[0] != null).forEach(r -> branchIds.add((Integer) r[0]));

        // Kỳ ĐÃ CHỐT: số đóng băng thắng số tính lại. Thêm cả chi nhánh chỉ có dòng đã chốt
        // mà tháng này không phát sinh gì — nếu bỏ, kỳ đã chốt biến mất khỏi bảng.
        Map<Integer, BranchSettlementPeriod> closed = settlementPeriodRepository
                .findAllByRootIdAndPeriod(root.getId(), ym.toString()).stream()
                .collect(Collectors.toMap(BranchSettlementPeriod::getBranchId, r -> r, (a, b) -> a));
        branchIds.addAll(closed.keySet());

        Map<Integer, Partner> branches = partnerRepository.findAllById(branchIds).stream()
                .collect(Collectors.toMap(Partner::getId, p -> p, (a, b) -> a));
        // P4.3 (§11.3 luật 2 + 5): khu tự vận hành không phải đơn vị vận hành — tiền của khu là
        //   tiền của tổ hợp, nên không có công nợ nội bộ nào để đối soát. Giữ nó lại là hiện
        //   "tổ hợp đang giữ hộ khu X đồng" — tổ hợp nợ chính mình. Doanh thu của khu vẫn đủ ở
        //   trang Doanh thu (theo khu).
        branchIds.removeIf(id -> branches.get(id) != null
                && OperatingUnitService.isSelfOperatedZone(branches.get(id), root));
        RevenueLedgerServiceImpl.requireCashClassified(custodyRows.stream()
                .filter(r -> branchIds.contains((Integer) r[0]) && !closed.containsKey((Integer) r[0]))
                .toList(), 3);
        // Frozen money keeps its stored unit even when later ledger evidence changes.
        List<String> currencies = new ArrayList<>();
        currencyGroups.stream()
                .filter(r -> r[0] == null || branchIds.contains((Integer) r[0]) && !closed.containsKey((Integer) r[0]))
                .forEach(r -> currencies.add((String) r[1]));
        branchIds.stream().filter(closed::containsKey).forEach(id -> currencies.add(closed.get(id).getCurrency()));
        String currency = currencies.isEmpty()
                ? com.moovpark.moovparkbackend.utils.CurrencyResolver.fromCountry(root.getCountry())
                : singleSettlementCurrency(currencies);
        Map<Integer, Object[]> commissionByBranch = commissionRows.stream()
                .collect(Collectors.toMap(r -> (Integer) r[0], r -> r, (a, b) -> a));

        List<BranchSettlementRow> rows = new ArrayList<>(branchIds.size());
        for (Integer branchId : branchIds) {
            Partner branch = branches.get(branchId);
            String name = branch != null ? branch.getName() : "Zone #" + branchId;
            BranchSettlementPeriod frozen = closed.get(branchId);
            rows.add(frozen != null
                    ? frozenRow(frozen, name, branch)
                    : buildRow(branchId, name,
                            branch != null ? branch.getCommissionPercent() : BigDecimal.ZERO,
                            commissionByBranch.get(branchId),
                            custodyByBranch.getOrDefault(branchId, List.of()).stream()
                                    .map(g -> new Object[]{g[1], g[2]}).toList(),
                            root.getId()));
        }
        rows.sort(Comparator.comparing((BranchSettlementRow r) -> r.netTransfer().abs()).reversed());

        BigDecimal rootOwnGross = ledgerRepository.rootOwnSalesComplex(root.getId(), fromDt, toDt).stream()
                .map(r -> (BigDecimal) r[1])
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new SettlementReport(
                ym.toString(), from, to, "ROOT", root.getId(), root.getName(),
                currency,
                sum(rows, BranchSettlementRow::sellerGross),
                sum(rows, BranchSettlementRow::commission),
                sum(rows, BranchSettlementRow::heldByRoot),
                sum(rows, BranchSettlementRow::netTransfer),
                rootOwnGross,
                rows
        );
    }

    private SettlementReport branchReport(Partner branch, YearMonth ym, LocalDate from, LocalDate to,
                                          LocalDateTime fromDt, LocalDateTime toDt) {
        if (operatingUnitService.isSelfOperatedZone(branch)) {
            throw new ForbiddenException("A self-operated zone has no settlement with the complex — "
                    + "its money belongs to the complex.");
        }
        Integer rootId = branch.resolveCenterId();
        var frozen = settlementPeriodRepository
                .findByBranchIdAndPeriod(branch.getId(), ym.toString()).orElse(null);
        String currency = frozen != null ? singleSettlementCurrency(java.util.Collections.singletonList(frozen.getCurrency()))
                : liveCurrencyForBranch(branch, fromDt, toDt);
        var row = frozen != null
                ? frozenRow(frozen, branch.getName(), branch)
                : liveRowForBranch(branch, rootId, fromDt, toDt);

        return new SettlementReport(
                ym.toString(), from, to, "BRANCH", branch.getId(), branch.getName(), currency,
                row.sellerGross(), row.commission(), row.heldByRoot(), row.netTransfer(),
                // Chi nhánh không nhìn thấy phần root tự bán — không liên quan công nợ của nó.
                null,
                List.of(row)
        );
    }

    private String liveCurrencyForBranch(Partner branch, LocalDateTime fromDt, LocalDateTime toDt) {
        var currencies = ledgerRepository.currencyGroupsZone(branch.getId(), fromDt, toDt).stream()
                .map(r -> (String) r[0]).toList();
        if (currencies.isEmpty()) {
            Partner currencyOwner = branch.getParentId() == null ? branch
                    : partnerRepository.findById(branch.getParentId()).orElse(branch);
            return com.moovpark.moovparkbackend.utils.CurrencyResolver.fromCountry(currencyOwner.getCountry());
        }
        return singleSettlementCurrency(currencies);
    }

    private String singleSettlementCurrency(List<String> currencies) {
        var units = new java.util.HashSet<>(currencies);
        if (units.contains(null) || units.size() > 1) {
            throw new BusinessException("SETTLEMENT_CURRENCY_REVIEW_REQUIRED",
                    "This settlement period contains multiple or unknown currencies. Reconcile currency evidence before using a single-currency settlement.");
        }
        return units.isEmpty() ? null : units.iterator().next();
    }

    /**
     * Số SỐNG của một chi nhánh trong kỳ — dùng cho cả màn hình của chi nhánh và cho lúc
     * chốt kỳ, nên hai chỗ không thể lệch nhau.
     */
    private BranchSettlementRow liveRowForBranch(Partner branch, Integer rootId,
                                                 LocalDateTime fromDt, LocalDateTime toDt) {
        var commission = ledgerRepository.settlementForBranch(branch.getId(), fromDt, toDt);
        var custody = ledgerRepository.custodyZone(branch.getId(), REVERSAL_TYPES,
                RevenueLedgerServiceImpl.CASH_SOURCES, fromDt, toDt);
        RevenueLedgerServiceImpl.requireCashClassified(custody, 2);

        // settlementForBranch dùng aggregate không GROUP BY → luôn đúng 1 dòng.
        Object[] agg = commission.isEmpty() ? null : commission.get(0);
        // Projection khác rootReport (không có cột zoneId) → chèn id để dùng chung buildRow.
        Object[] aligned = agg == null ? null : new Object[]{branch.getId(), agg[0], agg[1], agg[2]};

        return buildRow(branch.getId(), branch.getName(), branch.getCommissionPercent(),
                aligned, custody, rootId);
    }

    /**
     * Dòng của kỳ ĐÃ CHỐT: mọi cột tiền lấy từ snapshot, không tính lại. Chỉ
     * {@code currentRatePercent} đọc tỷ lệ hiện hành — nó là thông tin đối chiếu, không
     * phải số tiền.
     */
    private BranchSettlementRow frozenRow(BranchSettlementPeriod p, String branchName, Partner branch) {
        // C12 đóng băng cả ba cột tiền giữ; kỳ cũ thiếu snapshot vẫn đọc theo
        // phép suy gross đã dùng trước đây, không tự sửa dữ liệu lịch sử.
        BigDecimal heldByBranch = p.getSellerGross().subtract(p.getHeldByRoot()).max(BigDecimal.ZERO);
        BigDecimal collected = p.getCollectedCash() != null ? p.getCollectedCash() : p.getSellerGross();
        if (p.getHeldByBranchCash() != null) heldByBranch = p.getHeldByBranchCash();
        BigDecimal unknownCustody = p.getUnknownCustodyCash() != null ? p.getUnknownCustodyCash() : BigDecimal.ZERO;
        return new BranchSettlementRow(
                p.getBranchId(), branchName,
                p.getSellerGross(), p.getCommission(),
                branch != null && branch.getCommissionPercent() != null
                        ? branch.getCommissionPercent() : BigDecimal.ZERO,
                collected, heldByBranch,
                p.getHeldByRootCash() != null ? p.getHeldByRootCash() : p.getHeldByRoot(), unknownCustody,
                p.getNetTransfer(), p.getDirection(), 0L,
                p.getStatus() == BranchSettlementPeriod.Status.SETTLED
                        ? SettlementStatus.SETTLED : SettlementStatus.CLOSED,
                p.getId(), p.getClosedAt(), p.getSettledAt(), p.getProofUrl());
    }

    /**
     * @param commissionRow [zoneId, sumGross, sumComplexNet, count] hoặc {@code null} nếu
     *                      chi nhánh không có dòng sổ nào trong kỳ
     * @param custodyGroups [custodianNodeId (nullable), sumCash] của chi nhánh
     */
    private BranchSettlementRow buildRow(Integer branchId, String branchName, BigDecimal currentPercent,
                                         Object[] commissionRow, List<Object[]> custodyGroups, Integer rootId) {
        BigDecimal sellerGross = commissionRow != null ? (BigDecimal) commissionRow[1] : BigDecimal.ZERO;
        BigDecimal commission = commissionRow != null ? (BigDecimal) commissionRow[2] : BigDecimal.ZERO;
        long entryCount = commissionRow != null ? ((Number) commissionRow[3]).longValue() : 0L;

        // Tái dùng đúng phép chia 3 cột giữ tiền của L5 — một luật, một chỗ.
        var custody = RevenueLedgerServiceImpl.toCustodyRow(branchId, branchName, rootId, custodyGroups);

        BigDecimal net = custody.heldByRoot().subtract(commission);
        SettlementDirection direction = net.signum() > 0
                ? SettlementDirection.ROOT_PAYS_BRANCH
                : net.signum() < 0 ? SettlementDirection.BRANCH_PAYS_ROOT : SettlementDirection.SETTLED;

        return new BranchSettlementRow(
                branchId, branchName, sellerGross, commission,
                currentPercent != null ? currentPercent : BigDecimal.ZERO,
                custody.collected(), custody.heldByBranch(), custody.heldByRoot(), custody.unknown(),
                net, direction, entryCount,
                SettlementStatus.OPEN, null, null, null, null);
    }

    // ──────────────────── Chốt kỳ / đã chuyển tiền ────────────────────

    @Override
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ,
            propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public SettlementReport closePeriod(User caller, Integer branchId, String period) {
        var ctx = requireRootActor(caller);
        YearMonth ym = parsePeriod(period);

        // Chốt một kỳ CHƯA XẢY RA là chốt một bảng rỗng rồi tưởng đã đối soát xong.
        // TC-M-24: the current month is still moving; only a fully elapsed month can close.
        if (!ym.isBefore(YearMonth.now())) {
            throw new BusinessException("SETTLEMENT_PERIOD_NOT_ENDED",
                    "Only a fully elapsed month can be closed. Current/future period: " + period);
        }
        if (branchId == null) {
            throw new BusinessException("branchId is required");
        }

        Integer rootId = ctx.partnerId();
        Partner branch = partnerRepository.findById(branchId)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found: " + branchId));
        // Guard quan hệ cha-con: không chốt kỳ của chi nhánh thuộc chuỗi khác.
        if (!rootId.equals(branch.getParentId())) {
            throw new ForbiddenException("The branch is not under your management.");
        }
        if (operatingUnitService.isSelfOperatedZone(branch)) {
            throw new BusinessException("A self-operated zone has no settlement period — its money belongs to the complex.");
        }
        settlementPeriodRepository.findByBranchIdAndPeriod(branchId, ym.toString()).ifPresent(existing -> {
            throw new BusinessException("Period " + period + " for this branch is already "
                    + existing.getStatus() + ".");
        });

        LocalDateTime fromDt = ym.atDay(1).atStartOfDay();
        LocalDateTime toDt = ym.atEndOfMonth().atTime(LocalTime.MAX);
        String currency = liveCurrencyForBranch(branch, fromDt, toDt);
        // Đóng băng ĐÚNG số mà màn hình đang hiện — cùng một hàm, không tính lại theo cách khác.
        var live = liveRowForBranch(branch, rootId, fromDt, toDt);

        Partner root = partnerRepository.findById(rootId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + rootId));
        settlementPeriodRepository.save(BranchSettlementPeriod.builder()
                .rootId(rootId)
                .branchId(branchId)
                .period(ym.toString())
                .sellerGross(live.sellerGross())
                .commission(live.commission())
                .heldByRoot(live.heldByRoot())
                .collectedCash(live.collected())
                .heldByBranchCash(live.heldByBranch())
                .heldByRootCash(live.heldByRoot())
                .unknownCustodyCash(live.unknownCustody())
                .netTransfer(live.netTransfer())
                .direction(live.direction())
                .currency(currency != null ? currency : CurrencyResolver.fromCountry(root.getCountry()))
                .status(BranchSettlementPeriod.Status.CLOSED)
                .closedByUserId(caller.getId())
                .closedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .build());

        log.info("Settlement period closed: root={}, branch={}, period={}, net={}",
                rootId, branchId, ym, live.netTransfer());
        return getBranchSettlement(caller, ym.toString());
    }

    @Override
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ,
            propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public SettlementReport markSettled(User caller, Long periodId, String proofUrl) {
        var ctx = requireRootActor(caller);
        BranchSettlementPeriod row = settlementPeriodRepository.findById(periodId)
                .orElseThrow(() -> new ResourceNotFoundException("Settlement period not found: " + periodId));
        if (!ctx.partnerId().equals(row.getRootId())) {
            throw new ForbiddenException("The settlement period belongs to another chain.");
        }
        if (row.getStatus() != BranchSettlementPeriod.Status.CLOSED) {
            throw new BusinessException("Only a CLOSED period can be marked as transferred (current: "
                    + row.getStatus() + ").");
        }
        if (proofUrl != null && !proofUrl.isBlank()) {
            String trimmed = proofUrl.trim();
            if (!trimmed.startsWith("https://") || trimmed.length() > 2000) {
                throw new BusinessException("SETTLEMENT_PROOF_INVALID",
                        "Settlement proof must be an https URL of at most 2000 characters.");
            }
        }
        row.setStatus(BranchSettlementPeriod.Status.SETTLED);
        row.setSettledAt(LocalDateTime.now());
        row.setProofUrl(proofUrl != null && !proofUrl.isBlank() ? proofUrl.trim() : null);
        settlementPeriodRepository.save(row);

        log.info("Settlement period settled: id={}, branch={}, period={}",
                periodId, row.getBranchId(), row.getPeriod());
        return getBranchSettlement(caller, row.getPeriod());
    }

    /**
     * Chốt kỳ và ghi nhận chuyển tiền là việc của BÊN GIỮ SỔ CHUỖI. Chi nhánh chỉ xem (§4),
     * nên người gọi phải đứng ở node root — chủ root hoặc kế toán gắn root.
     *
     * <p>Route đã giới hạn vai trò (SETTLEMENT_ROUTES) nhưng tập đó CÓ chủ chi nhánh, vì
     * họ cần đọc. Rào chắn thật cho hành động ghi nằm ở đây.</p>
     */
    private com.moovpark.moovparkbackend.services.CallerContext requireRootActor(User caller) {
        var ctx = callerContextService.resolve(caller);
        if (!ctx.isRootNode()) {
            throw new ForbiddenException("Only the chain owner or a chain accountant can close a settlement period.");
        }
        return ctx;
    }

    // ──────────────────── Với MoovPark (royalty, chỉ xem) ────────────────────

    @Override
    @Transactional(readOnly = true)
    public RoyaltyReport getRoyaltySettlement(User caller, String period) {
        var ctx = callerContextService.resolve(caller);
        YearMonth ym = parsePeriod(period);

        // Royalty là quan hệ MoovPark ↔ ROOT. Chi nhánh xem qua root của mình, không có
        // kỳ riêng — nhưng cũng không được thấy: tab này chỉ có ở menu root (§4).
        if (!ctx.isRootNode()) {
            return new RoyaltyReport(false, null, List.of());
        }
        Integer rootId = ctx.partnerId();
        Partner root = partnerRepository.findById(rootId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + rootId));

        // PlatformFeeCalculator.chargesPlatformFee là nguồn chân lý duy nhất cho "ai chịu
        // phí nền tảng" — không tự suy lại theo type/plan ở đây (bài học R2, xem
        // RoyaltyServiceImpl.getOrRefreshDraft).
        if (!PlatformFeeCalculator.chargesPlatformFee(root)) {
            return new RoyaltyReport(false, null, List.of());
        }

        var existing = royaltyPeriodRepository.findByPartnerIdAndPeriod(rootId, ym.toString()).orElse(null);
        RoyaltyPeriodView current = existing != null
                ? toView(existing)
                : estimate(rootId, ym);

        // Lịch sử: chỉ các kỳ MoovPark ĐÃ mở, không tạm tính thêm kỳ nào.
        List<RoyaltyPeriodView> history = royaltyPeriodRepository
                .findAllByPartnerIdOrderByPeriodDesc(rootId).stream()
                .map(this::toView)
                .toList();

        return new RoyaltyReport(true, current, history);
    }

    /**
     * Kỳ MoovPark chưa mở → tạm tính từ CÙNG nguồn MoovPark sẽ dùng khi chốt
     * ({@link PlatformFeeCalculator#computeForPartner}), để hai bên không bao giờ nhìn hai
     * con số khác nhau. Trạng thái {@code ESTIMATED} nói rõ đây chưa phải số đã chốt.
     *
     * <p><b>WHY không gọi {@code RoyaltyService.getOrRefreshDraft}:</b> hàm đó GHI (tạo
     * kỳ DRAFT). Tenant mở trang xem không được phép tạo kỳ đối soát của MoovPark.</p>
     */
    private RoyaltyPeriodView estimate(Integer rootId, YearMonth ym) {
        LocalDateTime from = ym.atDay(1).atStartOfDay();
        LocalDateTime to = ym.plusMonths(1).atDay(1).atStartOfDay();

        var accruals = platformFeeCalculator.computeForPartner(rootId, from, to);
        boolean reviewRequired = accruals.stream().anyMatch(PlatformFeeCalculator.FeeAccrual::reviewRequired);
        String currency = reviewRequired
                ? partnerRepository.findById(rootId).map(p -> CurrencyResolver.fromCountry(p.getCountry())).orElse(null)
                : PlatformFeeCalculator.currencyOf(accruals);
        BigDecimal gross = accruals.stream()
                .map(PlatformFeeCalculator.FeeAccrual::base)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(0, RoundingMode.HALF_UP);
        BigDecimal ratePercent = royaltyService.resolveFeeRate(rootId, LocalDateTime.now());
        // Cùng phép tính với RoyaltyServiceImpl.recompute: kẹp cơ sở về >= 0 (kỳ mà dòng đảo
        // vượt doanh thu thì phí là 0, không phải MoovPark nợ lại tenant) và làm tròn DOWN —
        // số tạm tính không được cao hơn số sẽ chốt.
        BigDecimal base = gross.max(BigDecimal.ZERO);
        BigDecimal fee = base.multiply(ratePercent).divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN);

        return new RoyaltyPeriodView(ym.toString(), true, "ESTIMATED", gross, BigDecimal.ZERO,
                ratePercent, fee, currency, null, null, null, reviewRequired);
    }

    private RoyaltyPeriodView toView(RoyaltyPeriod p) {
        return new RoyaltyPeriodView(
                p.getPeriod(), true, p.getStatus().name(),
                BigDecimal.valueOf(p.getGrossSnapshot()),
                BigDecimal.valueOf(p.getAdjustmentTotal()),
                p.getFeeRateSnapshot(),
                BigDecimal.valueOf(p.getFeeAmount()),
                p.getCurrency(), p.getClosedAt(), p.getCollectedAt(), p.getProofUrl(), p.isReviewRequired());
    }

    // ──────────────────── helpers ────────────────────

    private YearMonth parsePeriod(String period) {
        if (period == null || period.isBlank()) {
            throw new BusinessException("period is required, format YYYY-MM");
        }
        try {
            return YearMonth.parse(period);
        } catch (DateTimeParseException ex) {
            throw new BusinessException("period must be in YYYY-MM format, received: " + period);
        }
    }

    private BigDecimal sum(List<BranchSettlementRow> rows,
                           java.util.function.Function<BranchSettlementRow, BigDecimal> field) {
        return rows.stream().map(field).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
