package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.dto.request.PointRequests.AdjustWalletRequest;
import com.moovpark.moovparkbackend.dto.response.PointResponses.CustomerView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.LedgerEntryView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.ItemSoldRow;
import com.moovpark.moovparkbackend.dto.response.PointResponses.OrderPage;
import com.moovpark.moovparkbackend.dto.response.PointResponses.SalesDayRow;
import com.moovpark.moovparkbackend.dto.response.PointResponses.SalesReportView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.SalesStaffRow;
import com.moovpark.moovparkbackend.dto.response.PointResponses.StaffDayRow;
import com.moovpark.moovparkbackend.dto.response.PointResponses.StaffReportView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.PointsSummaryView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.SellerSummary;
import com.moovpark.moovparkbackend.dto.response.PointResponses.TopupPage;
import com.moovpark.moovparkbackend.dto.response.PointResponses.TopupView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.WalletDetailView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointLedgerEntry;
import com.moovpark.moovparkbackend.models.PointLedgerLotUse;
import com.moovpark.moovparkbackend.models.PointBonusLot;
import com.moovpark.moovparkbackend.models.PointRewardGrant;
import com.moovpark.moovparkbackend.models.PointRewardRule;
import com.moovpark.moovparkbackend.models.PointOrder;
import com.moovpark.moovparkbackend.models.PointOrderItem;
import com.moovpark.moovparkbackend.models.PointProgram;
import com.moovpark.moovparkbackend.models.PointTopup;
import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType;
import com.moovpark.moovparkbackend.models.enums.PointOrderStatus;
import com.moovpark.moovparkbackend.models.enums.PointType;
import com.moovpark.moovparkbackend.models.enums.PointTopupStatus;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.PointWalletStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PointBonusLotRepository;
import com.moovpark.moovparkbackend.repositories.PointLedgerEntryRepository;
import com.moovpark.moovparkbackend.repositories.PointLedgerLotUseRepository;
import com.moovpark.moovparkbackend.repositories.PointOrderItemRepository;
import com.moovpark.moovparkbackend.repositories.PointOrderRepository;
import com.moovpark.moovparkbackend.repositories.PointTopupRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.TenantClock;
import com.moovpark.moovparkbackend.services.points.PointWalletService.Credit;
import com.moovpark.moovparkbackend.services.points.PointWalletService.Debit;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import com.moovpark.moovparkbackend.utils.PhoneBlindIndex;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Quản lý ví điểm của tổ hợp — đợt W4 (docs/WALLET_POINTS_PLAN.md §5.1, §5.2, §4.3): tìm khách, xem / khoá ví,
 * điều chỉnh, huỷ lần nạp nhầm, danh sách đơn và lần nạp, tổng quan, bảng kê lần nạp (xuất hoá đơn, §7.17) và bảng kê
 * đơn tiêu điểm (đối soát khu).
 *
 * <p><b>Ai làm gì (§5.2):</b></p>
 * <ul>
 *   <li><b>Quầy tổ hợp</b> (chủ tổ hợp, kế toán, lễ tân gắn tổ hợp): tìm khách kèm số dư, khoá / mở ví.</li>
 *   <li><b>Tài chính</b> (chủ tổ hợp, kế toán gắn tổ hợp): lịch sử ví, điều chỉnh, huỷ lần nạp nhầm, tổng quan,
 *       mọi đơn và lần nạp. Tặng điểm thưởng: riêng chủ tổ hợp.</li>
 *   <li><b>Chủ khu</b>: đơn và bảng kê của RIÊNG khu mình — để xuất hoá đơn cho tổ hợp (§2.6). Không thấy ví
 *       khách.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PointAdminService {

    private static final int SEARCH_LIMIT = 20;

    private final PointsAccessGuard accessGuard;
    private final PointProgramService programService;
    private final PointWalletService walletService;
    private final PointRedemptionService redemptionService;
    private final PointTopupService topupService;
    private final PointWalletRepository walletRepository;
    private final PointLedgerEntryRepository ledgerRepository;
    private final PointOrderRepository orderRepository;
    private final PointOrderItemRepository orderItemRepository;
    private final PointTopupRepository topupRepository;
    private final InvoiceRepository invoiceRepository;
    private final PointBonusLotRepository lotRepository;
    private final PointLedgerLotUseRepository lotUseRepository;
    private final com.moovpark.moovparkbackend.repositories.PointRewardGrantRepository rewardGrantRepository;
    private final com.moovpark.moovparkbackend.repositories.PointRewardRuleRepository rewardRuleRepository;
    private final ParentRepository parentRepository;
    private final TeacherRepository teacherRepository;
    private final PartnerRepository partnerRepository;
    private final com.moovpark.moovparkbackend.repositories.UserRepository userRepository;
    private final PhoneBlindIndex phoneBlindIndex;
    private final EntityManager entityManager;
    private final TenantClock tenantClock;
    private final PointOwnerNotificationService ownerNotificationService;

    // ═════════════════════════════ khách & ví ═════════════════════════════

    /**
     * Tìm phụ huynh và giáo viên của tổ hợp theo tên / SĐT / email, kèm số dư (§4.1 nạp tại quầy). Khách chưa
     * nạp lần nào vẫn hiện, {@code walletId} null — nạp tại quầy sẽ tạo ví.
     */
    @Transactional(readOnly = true)
    public List<CustomerView> searchCustomers(CallerContext ctx, String q) {
        // Lễ tân chi nhánh trực thuộc của chuỗi trung tâm cũng tìm khách — để nạp tại quầy của mình.
        Partner root = accessGuard.requirePointsRoot(ctx);
        if (!accessGuard.isCenterBranchDesk(ctx, root)) requireRootDesk(ctx);
        String needle = q == null ? "" : q.trim();
        if (needle.length() < 2) return List.of();

        var phone = phoneBlindIndex.searchTerms(needle);
        List<Parent> parents = parentRepository.searchByPartnerId(root.getId(), needle, phone.phoneHash(),
                phone.phoneTail(), IdentityBlindIndex.searchHash(needle), PageRequest.of(0, SEARCH_LIMIT));
        String lower = needle.toLowerCase(Locale.ROOT);
        String digits = needle.replaceAll("\\D", "");
        List<Teacher> teachers = teacherRepository.findByRootTenantId(root.getId()).stream()
                .filter(t -> (t.getFullName() != null && t.getFullName().toLowerCase(Locale.ROOT).contains(lower))
                        || (digits.length() >= 4 && t.getPhoneNumber() != null
                            && t.getPhoneNumber().replaceAll("\\D", "").contains(digits)))
                .limit(SEARCH_LIMIT)
                .toList();

        Map<Integer, PointWallet> parentWallets = walletsOf(root.getId(), PointWalletOwnerType.PARENT,
                parents.stream().map(Parent::getId).toList());
        Map<Integer, PointWallet> teacherWallets = walletsOf(root.getId(), PointWalletOwnerType.TEACHER,
                teachers.stream().map(Teacher::getId).toList());
        List<CustomerView> out = new ArrayList<>();
        parents.forEach(p -> out.add(customer(PointWalletOwnerType.PARENT, p.getId(), p.getFullName(), p.getPhone(),
                parentWallets.get(p.getId()))));
        teachers.forEach(t -> out.add(customer(PointWalletOwnerType.TEACHER, t.getId(), t.getFullName(),
                t.getPhoneNumber(), teacherWallets.get(t.getId()))));
        return out;
    }

    /** Chi tiết ví: 100 dòng sổ gần nhất + 20 đơn gần nhất. Chỉ tài chính — lễ tân chỉ thấy số dư lúc tìm / quét. */
    @Transactional(readOnly = true)
    public WalletDetailView walletDetail(CallerContext ctx, Integer walletId) {
        Partner root = requireFinance(ctx);
        PointWallet wallet = ownedWallet(root, walletId);
        PointProgram program = programService.requireProgram(root.getId());
        List<LedgerEntryView> ledger = ledgerRepository.findTop100ByWalletIdOrderByIdDesc(walletId).stream()
                .map(e -> new LedgerEntryView(e.getId(), e.getEntryType(), e.getRefId(), e.getPaidDelta(), e.getBonusDelta(),
                        e.getPaidAfter(), e.getBonusAfter(), e.getNote(), e.getCreatedAt()))
                .toList();
        return new WalletDetailView(customerOf(wallet), program.getUnitName(), program.getFaceValue(),
                program.getCurrencyCode(), wallet.getPinHash() != null, ledger,
                redemptionService.toViews(orderRepository.findTop20ByWalletIdOrderByCreatedAtDesc(walletId)));
    }

    /**
     * Khoá / mở ví (§4.3). Khoá: mọi QR mới bị từ chối, quầy không trừ được, khách không nạp được. Hoàn tiền,
     * điều chỉnh, huỷ đơn vẫn chạy — đó là lúc cần chúng.
     */
    @Transactional
    public CustomerView setLocked(CallerContext ctx, Integer actorUserId, Integer walletId, boolean locked, String reason) {
        Partner root = requireRootDesk(ctx);
        PointWallet wallet = ownedWallet(root, walletId);
        entityManager.refresh(wallet, LockModeType.PESSIMISTIC_WRITE);
        wallet.setStatus(locked ? PointWalletStatus.LOCKED : PointWalletStatus.ACTIVE);
        wallet.setLockReason(locked ? reason.trim() : null);
        wallet.setLockedAt(locked ? LocalDateTime.now() : null);
        wallet.setLockedByUserId(locked ? actorUserId : null);
        walletRepository.save(wallet);
        ownerNotificationService.notify(wallet,
                locked ? ParentNotificationI18n.Key.POINTS_WALLET_LOCKED_TITLE
                        : ParentNotificationI18n.Key.POINTS_WALLET_UNLOCKED_TITLE,
                locked ? ParentNotificationI18n.Key.POINTS_WALLET_LOCKED_BODY
                        : ParentNotificationI18n.Key.POINTS_WALLET_UNLOCKED_BODY,
                reason.trim());
        log.info("Points wallet {}: wallet={}, root={}, reason={}", locked ? "locked" : "unlocked",
                walletId, root.getId(), reason);
        return customerOf(wallet);
    }

    /**
     * Điều chỉnh (§4.1, §4.3). Điểm nạp ±: sửa sai của quầy, dòng {@code ADJUST}. Điểm thưởng +: tặng điểm
     * (khuyến mãi, bồi thường) — dòng {@code BONUS_GRANT}, riêng chủ tổ hợp, có hạn theo chương trình.
     *
     * <p>WHY không cho trừ điểm thưởng bằng tay: lõi trừ thưởng theo lô sắp hết hạn trước; muốn bỏ thưởng của
     * khách thì dùng hoàn tiền (huỷ cả thưởng) hoặc để lô tự hết hạn — tránh thêm một đường làm lệch lô.</p>
     */
    @Transactional
    public CustomerView adjust(CallerContext ctx, Integer actorUserId, Integer walletId, AdjustWalletRequest req) {
        Partner root = requireFinance(ctx);
        PointWallet wallet = ownedWallet(root, walletId);
        int points = req.points();
        if (points == 0) {
            throw new BusinessException("POINT_ADJUST_ZERO", "Enter a non-zero number of points.");
        }
        String note = "Điều chỉnh: " + req.reason().trim();
        String key = "adjust-" + UUID.randomUUID();
        if (req.bonus()) {
            if (points < 0) {
                throw new BusinessException("POINT_ADJUST_BONUS_NEGATIVE",
                        "Bonus points can only be granted. Use a refund to cancel them.");
            }
            walletService.credit(new Credit(walletId, PointLedgerEntryType.BONUS_GRANT, 0, points, null, null,
                    actorUserId, key, note));
        } else if (points > 0) {
            // UAT 9.8: kế toán trung tâm được sửa sai số dư điểm nạp, có lý do + audit.
            if (!isFinance(ctx)) {
                throw new ForbiddenException("Only the owner or the accountant can add paid points manually.");
            }
            walletService.credit(new Credit(walletId, PointLedgerEntryType.ADJUST, points, 0, null, null,
                    actorUserId, key, note));
        } else {
            walletService.debit(new Debit(walletId, PointLedgerEntryType.ADJUST, -points, false, null,
                    actorUserId, key, note));
        }
        PointWallet fresh = walletRepository.findById(walletId).orElseThrow();
        String unit = programService.requireProgram(root.getId()).getUnitName();
        ownerNotificationService.notify(fresh,
                ParentNotificationI18n.Key.POINTS_ADJUSTED_TITLE,
                ParentNotificationI18n.Key.POINTS_ADJUSTED_BODY,
                points > 0 ? "+" : "", points, unit, req.reason().trim(),
                fresh.getPaidBalance() + fresh.getBonusBalance(), unit);
        return customerOf(fresh);
    }

    /**
     * Huỷ lần nạp nhầm (§7.17). Khách KHÔNG được hoàn tiền nạp; đây là sửa sai của nhân viên (nạp sai người, sai gói,
     * thu chưa đủ). Xem {@link PointTopupService#voidPaid}.
     */
    @Transactional
    public TopupView voidTopup(CallerContext ctx, Integer actorUserId, Integer topupId, String reason) {
        Partner root = requireFinance(ctx);
        return topupService.voidPaid(root.getId(), topupId, actorUserId, reason);
    }

    // ═════════════════════════════ giao dịch ═════════════════════════════

    /** Đơn tiêu điểm trong kỳ. Chủ khu chỉ thấy đơn của khu mình, tham số {@code sellerNodeId} bị bỏ qua. */
    @Transactional(readOnly = true)
    public OrderPage orders(CallerContext ctx, LocalDate from, LocalDate to, Integer sellerNodeId,
                            PointOrderStatus status, Integer staffUserId, int page, int size) {
        Scope scope = requireOrderScope(ctx, sellerNodeId);
        Page<PointOrder> result = orderRepository.search(scope.root().getId(), startOf(scope.root(), from), endOf(scope.root(), to),
                scope.sellerNodeId(), status, staffUserId, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
        return new OrderPage(redemptionService.toViews(result.getContent()), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public TopupPage topups(CallerContext ctx, LocalDate from, LocalDate to, int page, int size) {
        Partner root = requireFinance(ctx);
        Page<com.moovpark.moovparkbackend.models.PointTopup> result = topupRepository
                .findByRootPartnerIdAndStatusInAndPaidAtBetweenOrderByPaidAtDesc(root.getId(), SOLD,
                        startOf(root, from), endOf(root, to), PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
        return new TopupPage(topupService.toViews(result.getContent()), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    /** Lần nạp đã thu tiền, kể cả lần đã huỷ vì nạp nhầm (hiện để đối chiếu). */
    private static final List<PointTopupStatus> SOLD = List.of(PointTopupStatus.PAID, PointTopupStatus.VOIDED);

    // ═════════════════════════════ báo cáo ═════════════════════════════

    /** Tổng quan (§5.1 tab Tổng quan): điểm đang lưu hành, nạp, tiêu theo người bán, thưởng sắp hết hạn. */
    @Transactional(readOnly = true)
    public PointsSummaryView summary(CallerContext ctx, LocalDate from, LocalDate to) {
        Partner root = requireFinance(ctx);
        PointProgram program = programService.requireProgram(root.getId());
        Object[] outstanding = walletRepository.outstanding(root.getId()).get(0);
        long paid = ((Number) outstanding[0]).longValue();
        long bonus = ((Number) outstanding[1]).longValue();
        long wallets = ((Number) outstanding[2]).longValue();
        Object[] topups = topupRepository.paidTotals(root.getId(), startOf(root, from), endOf(root, to)).get(0);
        LocalDateTime now = LocalDateTime.now();
        long expiring = lotRepository.sumExpiringBetween(root.getId(), now, now.plusDays(7));

        List<PointOrder> orders = orderRepository.findCompleted(root.getId(), startOf(root, from), endOf(root, to), null);
        Map<Integer, Partner> sellers = partnerRepository.findAllById(
                        orders.stream().map(PointOrder::getSellerNodeId).distinct().toList()).stream()
                .collect(Collectors.toMap(Partner::getId, Function.identity()));
        Map<Integer, List<PointOrder>> bySellerId = orders.stream()
                .collect(Collectors.groupingBy(PointOrder::getSellerNodeId, LinkedHashMap::new, Collectors.toList()));
        List<SellerSummary> bySeller = bySellerId.entrySet().stream().map(e -> {
            Partner seller = sellers.get(e.getKey());
            List<PointOrder> list = e.getValue();
            return new SellerSummary(e.getKey(), seller != null ? seller.getName() : null,
                    seller != null && seller.getParentId() != null ? seller.getOperatedBy() : null,
                    list.size(),
                    list.stream().mapToInt(PointOrder::getPaidPoints).sum(),
                    list.stream().mapToInt(PointOrder::getBonusPoints).sum(),
                    list.stream().map(PointOrder::getMoneyValue).reduce(BigDecimal.ZERO, BigDecimal::add));
        }).toList();

        return new PointsSummaryView(from, to, program.getUnitName(), program.getCurrencyCode(), wallets,
                paid, program.getFaceValue().multiply(BigDecimal.valueOf(paid)), bonus, expiring,
                (BigDecimal) topups[0], ((Number) topups[1]).longValue(),
                orders.size(),
                orders.stream().mapToInt(PointOrder::getPaidPoints).sum(),
                orders.stream().mapToInt(PointOrder::getBonusPoints).sum(),
                orders.stream().map(PointOrder::getMoneyValue).reduce(BigDecimal.ZERO, BigDecimal::add),
                bySeller);
    }

    /**
     * Báo cáo bán hàng (§7.18): theo ngày, theo món, theo nhân viên. Chủ tổ hợp / kế toán xem mọi quầy (lọc tuỳ chọn),
     * chủ khu chỉ khu mình — cùng phạm vi với {@link #orders}. Đơn đã huỷ không vào doanh số, chỉ được đếm ở cột "huỷ"
     * của nhân viên đã tạo đơn.
     */
    @Transactional(readOnly = true)
    public SalesReportView salesReport(CallerContext ctx, LocalDate from, LocalDate to, Integer sellerNodeId) {
        Scope scope = requireOrderScope(ctx, sellerNodeId);
        Partner root = scope.root();
        PointProgram program = programService.requireProgram(root.getId());
        List<PointOrder> all = orderRepository.findAllInRange(root.getId(), startOf(root, from), endOf(root, to),
                scope.sellerNodeId());
        List<PointOrder> done = all.stream().filter(o -> o.getStatus() == PointOrderStatus.COMPLETED).toList();
        List<PointOrderItem> lines = done.isEmpty() ? List.of()
                : orderItemRepository.findByOrderIdInOrderByIdAsc(done.stream().map(PointOrder::getId).toList());

        java.util.TreeMap<LocalDate, List<PointOrder>> doneByDay = done.stream().collect(Collectors.groupingBy(
                o -> tenantClock.toLocal(root.getId(), o.getCreatedAt()).toLocalDate(),
                java.util.TreeMap::new, Collectors.toList()));
        List<SalesDayRow> byDay = doneByDay.entrySet().stream().map(e -> new SalesDayRow(e.getKey(), e.getValue().size(),
                e.getValue().stream().mapToInt(PointOrder::getTotalPoints).sum(),
                e.getValue().stream().map(PointOrder::getMoneyValue).reduce(BigDecimal.ZERO, BigDecimal::add))).toList();

        Map<Integer, List<PointOrder>> byStaffId = all.stream().filter(o -> o.getStaffUserId() != null)
                .collect(Collectors.groupingBy(PointOrder::getStaffUserId, LinkedHashMap::new, Collectors.toList()));
        Map<Integer, String> staffNames = userRepository.findAllById(byStaffId.keySet()).stream()
                .collect(Collectors.toMap(com.moovpark.moovparkbackend.models.User::getId,
                        u -> u.getFullName() != null ? u.getFullName() : u.getUsername()));
        List<SalesStaffRow> byStaff = byStaffId.entrySet().stream().map(e -> {
            List<PointOrder> mine = e.getValue();
            List<PointOrder> mineDone = mine.stream().filter(o -> o.getStatus() == PointOrderStatus.COMPLETED).toList();
            return new SalesStaffRow(e.getKey(), staffNames.get(e.getKey()), mineDone.size(), mine.size() - mineDone.size(),
                    mineDone.stream().mapToInt(PointOrder::getTotalPoints).sum(),
                    mineDone.stream().map(PointOrder::getMoneyValue).reduce(BigDecimal.ZERO, BigDecimal::add));
        }).sorted(java.util.Comparator.comparingInt(SalesStaffRow::totalPoints).reversed()).toList();

        return new SalesReportView(from, to, program.getUnitName(), program.getCurrencyCode(),
                done.size(), all.size() - done.size(),
                done.stream().mapToInt(PointOrder::getTotalPoints).sum(),
                done.stream().mapToInt(PointOrder::getPaidPoints).sum(),
                done.stream().mapToInt(PointOrder::getBonusPoints).sum(),
                done.stream().map(PointOrder::getMoneyValue).reduce(BigDecimal.ZERO, BigDecimal::add),
                byDay, PointRedemptionService.aggregateItems(lines), byStaff);
    }

    /** Số đơn tối đa trả về trong chi tiết một nhân viên — đủ cho một kỳ làm việc; muốn xem hết thì thu hẹp kỳ. */
    private static final int STAFF_REPORT_MAX_ORDERS = 300;

    /**
     * Chi tiết bán hàng của một nhân viên (§7.18): theo ngày, theo món, danh sách đơn. Cùng phạm vi với
     * {@link #salesReport}: chủ / kế toán xem mọi quầy, chủ khu chỉ đơn của nhân viên đó ở khu mình. Nhân viên không có đơn
     * nào trong tổ hợp trả về rỗng và không có tên — không lộ người của tổ hợp khác.
     */
    @Transactional(readOnly = true)
    public StaffReportView staffReport(CallerContext ctx, Integer staffUserId, LocalDate from, LocalDate to,
                                       Integer sellerNodeId) {
        Scope scope = requireOrderScope(ctx, sellerNodeId);
        Partner root = scope.root();
        PointProgram program = programService.requireProgram(root.getId());
        List<PointOrder> mine = orderRepository.findAllInRange(root.getId(), startOf(root, from), endOf(root, to),
                scope.sellerNodeId()).stream().filter(o -> Objects.equals(o.getStaffUserId(), staffUserId)).toList();
        List<PointOrder> done = mine.stream().filter(o -> o.getStatus() == PointOrderStatus.COMPLETED).toList();
        List<PointOrderItem> lines = done.isEmpty() ? List.of()
                : orderItemRepository.findByOrderIdInOrderByIdAsc(done.stream().map(PointOrder::getId).toList());

        java.util.TreeMap<LocalDate, List<PointOrder>> byDate = new java.util.TreeMap<>(java.util.Comparator.reverseOrder());
        for (PointOrder o : mine) byDate.computeIfAbsent(
                tenantClock.toLocal(root.getId(), o.getCreatedAt()).toLocalDate(), k -> new ArrayList<>()).add(o);
        List<StaffDayRow> byDay = byDate.entrySet().stream().map(e -> {
            List<PointOrder> d = e.getValue().stream().filter(o -> o.getStatus() == PointOrderStatus.COMPLETED).toList();
            return new StaffDayRow(e.getKey(), d.size(), e.getValue().size() - d.size(),
                    d.stream().mapToInt(PointOrder::getTotalPoints).sum(),
                    d.stream().map(PointOrder::getMoneyValue).reduce(BigDecimal.ZERO, BigDecimal::add));
        }).toList();

        String name = mine.isEmpty() ? null : userRepository.findById(staffUserId)
                .map(u -> u.getFullName() != null ? u.getFullName() : u.getUsername()).orElse(null);
        List<PointOrder> newestFirst = new ArrayList<>(mine);
        java.util.Collections.reverse(newestFirst);
        return new StaffReportView(staffUserId, name, from, to, program.getUnitName(), program.getCurrencyCode(),
                done.size(), mine.size() - done.size(),
                done.stream().mapToInt(PointOrder::getTotalPoints).sum(),
                done.stream().mapToInt(PointOrder::getPaidPoints).sum(),
                done.stream().mapToInt(PointOrder::getBonusPoints).sum(),
                done.stream().map(PointOrder::getMoneyValue).reduce(BigDecimal.ZERO, BigDecimal::add),
                byDay, PointRedemptionService.aggregateItems(lines),
                redemptionService.toViews(newestFirst.stream().limit(STAFF_REPORT_MAX_ORDERS).toList()));
    }

    /**
     * Bảng kê lần nạp (§7.17) dạng CSV: hoá đơn VAT lập lúc NẠP, kế toán xuất ngoài hệ thống theo bảng này và tự chọn
     * thuế suất. Lần nạp đã huỷ vì nạp nhầm vẫn có dòng (status VOIDED) để kế toán huỷ / điều chỉnh hoá đơn đã xuất.
     * Có BOM UTF-8: Excel mở đúng tiếng Việt.
     */
    @Transactional(readOnly = true)
    public byte[] exportTopupsCsv(CallerContext ctx, LocalDate from, LocalDate to) {
        Partner root = requireFinance(ctx);
        List<com.moovpark.moovparkbackend.models.PointTopup> topups = topupRepository
                .findByRootPartnerIdAndStatusInAndPaidAtBetweenOrderByPaidAtDesc(root.getId(), SOLD,
                        startOf(root, from), endOf(root, to), Pageable.unpaged())
                .getContent().stream()
                .filter(t -> t.getChannel()!=com.moovpark.moovparkbackend.models.enums.PointTopupChannel.CREDIT).toList();
        List<TopupView> rows = topupService.toViews(topups);
        Map<Integer, com.moovpark.moovparkbackend.models.PointTopup> topupById = topups.stream()
                .collect(Collectors.toMap(com.moovpark.moovparkbackend.models.PointTopup::getId, Function.identity()));
        Map<Integer, Invoice> invoiceByTopup = invoiceRepository.findByPointTopupIdIn(
                        topups.stream().map(com.moovpark.moovparkbackend.models.PointTopup::getId).toList()).stream()
                .collect(Collectors.toMap(Invoice::getPointTopupId, Function.identity(), (a, b) -> a));
        DateTimeFormatter ts = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        StringBuilder csv = new StringBuilder("﻿");
        csv.append("receipt_no,topup_id,invoice_id,paid_at,payer,payer_type,channel,payment_method,package_name,amount,currency,vat_rate,net,vat_amount,company_invoice,einvoice_status,paid_points,bonus_points,status,voided_at,void_reason\n");
        for (TopupView t : rows) {
            var raw = topupById.get(t.id());
            var invoice = invoiceByTopup.get(t.id());
            BigDecimal vat = invoice != null ? invoice.getVatAmount() : null;
            csv.append(cell(t.receiptNo())).append(',').append(t.id()).append(',')
                    .append(t.invoiceId() != null ? t.invoiceId() : "").append(',')
                    .append(t.paidAt() != null ? tenantClock.toLocal(root.getId(), t.paidAt()).format(ts) : "").append(',')
                    .append(cell(t.payerName())).append(',')
                    .append(t.ownerType() != null ? t.ownerType().name() : "").append(',')
                    .append(t.channel().name()).append(',')
                    .append(raw.getPaymentMethod() != null ? raw.getPaymentMethod().name() : "").append(',')
                    .append(cell(raw.getPackageNameSnapshot())).append(',')
                    .append(t.amount().toPlainString()).append(',')
                    .append(t.currencyCode()).append(',')
                    .append(raw.getVatRateSnapshot() != null ? raw.getVatRateSnapshot().toPlainString() : "").append(',')
                    .append(vat != null ? t.amount().subtract(vat).toPlainString() : "").append(',')
                    .append(vat != null ? vat.toPlainString() : "").append(',')
                    .append(invoice != null && Boolean.TRUE.equals(invoice.getInvoiceRequested())).append(',')
                    .append(invoice != null ? invoice.getEinvoiceStatus() : "").append(',')
                    .append(t.paidPoints()).append(',')
                    .append(t.bonusPoints()).append(',')
                    .append(t.status().name()).append(',')
                    .append(t.voidedAt() != null ? tenantClock.toLocal(root.getId(), t.voidedAt()).format(ts) : "").append(',')
                    .append(cell(t.voidReason())).append('\n');
        }
        return csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    /**
     * Bảng kê món bán bằng điểm nạp: mỗi dòng một món. Quà REWARD có bảng kê riêng.
     * §7.17 hoá đơn cho khách lập lúc nạp, nên bảng này để đối soát: chủ khu cho thuê dùng bảng của khu mình để xuất
     * hoá đơn cho tổ hợp theo kỳ đối soát.
     *
     * <p>Có BOM UTF-8: Excel mở đúng tiếng Việt mà không phải chọn bảng mã.</p>
     */
    @Transactional(readOnly = true)
    public byte[] exportOrdersCsv(CallerContext ctx, LocalDate from, LocalDate to, Integer sellerNodeId) {
        Scope scope = requireOrderScope(ctx, sellerNodeId);
        PointProgram program = programService.requireProgram(scope.root().getId());
        List<PointOrder> orders = orderRepository.findCompletedByType(scope.root().getId(), startOf(scope.root(), from),
                endOf(scope.root(), to), scope.sellerNodeId(), PointType.PAID);
        Map<Integer, List<PointOrderItem>> lines = orders.isEmpty() ? Map.of()
                : orderItemRepository.findByOrderIdInOrderByIdAsc(orders.stream().map(PointOrder::getId).toList())
                        .stream().collect(Collectors.groupingBy(PointOrderItem::getOrderId));
        Map<Integer, String> sellerNames = partnerRepository.findAllById(
                        orders.stream().map(PointOrder::getSellerNodeId).distinct().toList()).stream()
                .collect(Collectors.toMap(Partner::getId, p -> p.getName() != null ? p.getName() : ""));

        DateTimeFormatter ts = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        StringBuilder csv = new StringBuilder("﻿");
        csv.append("receipt_no,order_id,created_at,seller,item,quantity,unit_points,line_points,point_type,options,note,vat_rate,money_value,currency\n");
        for (PointOrder o : orders) {
            List<PointOrderItem> items = lines.getOrDefault(o.getId(), List.of());
            for (PointOrderItem l : items) {
                int linePoints = l.getUnitPoints() * l.getQuantity();
                csv.append(cell(o.getReceiptNo())).append(',').append(o.getId()).append(',')
                        .append(o.getCreatedAt() != null
                                ? tenantClock.toLocal(scope.root().getId(), o.getCreatedAt()).format(ts) : "").append(',')
                        .append(cell(sellerNames.get(o.getSellerNodeId()))).append(',')
                        .append(cell(l.getNameSnapshot())).append(',')
                        .append(l.getQuantity()).append(',')
                        .append(l.getUnitPoints()).append(',')
                        .append(linePoints).append(',')
                        .append(PointType.PAID).append(',')
                        .append(cell(optionsCell(l))).append(',')
                        .append(cell(joinNotes(l.getNote(), o.getNote()))).append(',')
                        .append(l.getVatRateSnapshot() != null ? l.getVatRateSnapshot().toPlainString() : "").append(',')
                        .append(program.getFaceValue().multiply(BigDecimal.valueOf(linePoints)).toPlainString()).append(',')
                        .append(o.getCurrencyCode()).append('\n');
            }
        }
        return csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    private static String optionsCell(PointOrderItem line) {
        List<String> labels = PointReceiptService.optionLabels(line.getOptionsSnapshot());
        return labels.isEmpty() ? null : String.join(" | ", labels);
    }

    /** Ghi chú món (bếp) + ghi chú cả đơn trên cùng một ô; null khi cả hai trống. */
    private static String joinNotes(String lineNote, String orderNote) {
        boolean hasLine = lineNote != null && !lineNote.isBlank();
        boolean hasOrder = orderNote != null && !orderNote.isBlank();
        if (hasLine && hasOrder) return lineNote + " / " + orderNote;
        return hasLine ? lineNote : (hasOrder ? orderNote : null);
    }

    /** Bảng kê quà đã đổi bằng điểm thưởng; không phải hoá đơn, không có giá trị tiền. */
    @Transactional(readOnly = true)
    public byte[] exportGiftsCsv(CallerContext ctx, LocalDate from, LocalDate to, Integer sellerNodeId) {
        Scope scope = requireOrderScope(ctx, sellerNodeId);
        List<PointOrder> orders = orderRepository.findCompletedByType(scope.root().getId(), startOf(scope.root(), from),
                endOf(scope.root(), to), scope.sellerNodeId(), PointType.REWARD);
        Map<Integer, List<PointOrderItem>> lines = orders.isEmpty() ? Map.of()
                : orderItemRepository.findByOrderIdInOrderByIdAsc(orders.stream().map(PointOrder::getId).toList())
                        .stream().collect(Collectors.groupingBy(PointOrderItem::getOrderId));
        Map<Integer, String> sellerNames = partnerRepository.findAllById(
                        orders.stream().map(PointOrder::getSellerNodeId).distinct().toList()).stream()
                .collect(Collectors.toMap(Partner::getId, p -> p.getName() != null ? p.getName() : ""));
        Map<Integer, String> staffNames = userRepository.findAllById(
                        orders.stream().map(PointOrder::getStaffUserId).filter(Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(com.moovpark.moovparkbackend.models.User::getId,
                        u -> u.getFullName() != null ? u.getFullName() : u.getUsername()));
        Map<Integer, String> rewardSources = rewardSourcesByOrder(orders);
        DateTimeFormatter ts = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        StringBuilder csv = new StringBuilder("﻿");
        csv.append("receipt_no,date,order_id,seller,gift,quantity,reward_points,reward_sources,staff\n");
        for (PointOrder order : orders) {
            for (PointOrderItem line : lines.getOrDefault(order.getId(), List.of())) {
                csv.append(cell(order.getReceiptNo())).append(',')
                        .append(tenantClock.toLocal(scope.root().getId(), order.getCreatedAt()).format(ts)).append(',')
                        .append(order.getId()).append(',')
                        .append(cell(sellerNames.get(order.getSellerNodeId()))).append(',')
                        .append(cell(line.getNameSnapshot())).append(',')
                        .append(line.getQuantity()).append(',')
                        .append(line.getUnitPoints() * line.getQuantity()).append(',')
                        .append(cell(rewardSources.get(order.getId()))).append(',')
                        .append(cell(staffNames.get(order.getStaffUserId()))).append('\n');
            }
        }
        return csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    /** Trace every redeemed reward point back to the bonus lot that created it. */
    private Map<Integer, String> rewardSourcesByOrder(List<PointOrder> orders) {
        if (orders.isEmpty()) return Map.of();
        List<PointLedgerEntry> spends = ledgerRepository.findByEntryTypeAndRefIdIn(PointLedgerEntryType.REDEEM,
                orders.stream().map(PointOrder::getId).toList());
        if (spends.isEmpty()) return Map.of();

        Map<Integer, PointLedgerEntry> spendById = spends.stream()
                .collect(Collectors.toMap(PointLedgerEntry::getId, Function.identity()));
        List<PointLedgerLotUse> uses = lotUseRepository.findByLedgerIdIn(spendById.keySet());
        Map<Integer, PointBonusLot> lots = lotRepository.findAllById(
                        uses.stream().map(PointLedgerLotUse::getLotId).distinct().toList()).stream()
                .collect(Collectors.toMap(PointBonusLot::getId, Function.identity()));
        Map<Integer, PointLedgerEntry> grants = ledgerRepository.findAllById(
                        lots.values().stream().map(PointBonusLot::getLedgerId).distinct().toList()).stream()
                .collect(Collectors.toMap(PointLedgerEntry::getId, Function.identity()));

        List<Integer> rewardGrantIds = grants.values().stream()
                .filter(e -> e.getEntryType() == PointLedgerEntryType.BONUS_GRANT && e.getRefId() != null)
                .map(PointLedgerEntry::getRefId).distinct().toList();
        Map<Integer, PointRewardGrant> rewardGrants = rewardGrantRepository.findAllById(rewardGrantIds).stream()
                .collect(Collectors.toMap(PointRewardGrant::getId, Function.identity()));
        Map<Integer, PointRewardRule> rules = rewardRuleRepository.findAllById(
                        rewardGrants.values().stream().map(PointRewardGrant::getRuleId)
                                .filter(Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(PointRewardRule::getId, Function.identity()));

        Map<Integer, LinkedHashMap<String, Integer>> byOrder = new LinkedHashMap<>();
        for (PointLedgerLotUse use : uses) {
            PointLedgerEntry spend = spendById.get(use.getLedgerId());
            PointBonusLot lot = lots.get(use.getLotId());
            PointLedgerEntry grant = lot != null ? grants.get(lot.getLedgerId()) : null;
            if (spend == null || spend.getRefId() == null) continue;
            String source = rewardSource(grant, rewardGrants, rules);
            byOrder.computeIfAbsent(spend.getRefId(), ignored -> new LinkedHashMap<>())
                    .merge(source, use.getPoints(), Integer::sum);
        }
        return byOrder.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                e -> e.getValue().entrySet().stream()
                        .map(source -> source.getKey() + ":" + source.getValue())
                        .collect(Collectors.joining("|"))));
    }

    private static String rewardSource(PointLedgerEntry grant, Map<Integer, PointRewardGrant> rewardGrants,
                                       Map<Integer, PointRewardRule> rules) {
        if (grant == null) return "UNKNOWN";
        return switch (grant.getEntryType()) {
            case TOPUP -> "TOPUP_BONUS";
            case STAFF_GRANT -> "STAFF_GRANT";
            case ADJUST -> "MANUAL_ADJUSTMENT";
            case BONUS_GRANT -> {
                PointRewardGrant reward = grant.getRefId() != null ? rewardGrants.get(grant.getRefId()) : null;
                if (reward == null) yield "MANUAL_BONUS_GRANT";
                if (reward.getGrantedByTeacherId() != null) yield "TEACHER_REWARD";
                PointRewardRule rule = reward.getRuleId() != null ? rules.get(reward.getRuleId()) : null;
                yield rule != null ? "LEARNING_" + rule.getRuleType().name() : "LEARNING_REWARD";
            }
            default -> grant.getEntryType().name();
        };
    }

    // ═════════════════════════════ helpers ═════════════════════════════

    private record Scope(Partner root, Integer sellerNodeId) {}

    /** Tài chính xem mọi quầy (lọc tuỳ chọn); chủ khu bị khoá vào khu mình. Người khác: 403. */
    private Scope requireOrderScope(CallerContext ctx, Integer sellerNodeId) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        if (isFinance(ctx)) return new Scope(root, sellerNodeId);
        if (ctx.isBranchOwner()) return new Scope(root, ctx.partnerId());
        throw new ForbiddenException("Only the owner, the accountant or a unit owner can see point orders.");
    }

    private Partner requireFinance(CallerContext ctx) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        if (!isFinance(ctx)) {
            throw new ForbiddenException("Only the owner or the accountant can do this.");
        }
        return root;
    }

    /** Chủ tổ hợp, kế toán và lễ tân GẮN TỔ HỢP — quầy nạp / tra cứu (§5.2). */
    private Partner requireRootDesk(CallerContext ctx) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        boolean desk = isFinance(ctx)
                || (ctx.persona() == CallerContext.Persona.ROOT_STAFF && ctx.role() == StaffRole.RECEPTION);
        if (!desk) {
            throw new ForbiddenException("Only the head office desk can look up customer wallets.");
        }
        return root;
    }

    private static boolean isFinance(CallerContext ctx) {
        return ctx.isRootOwner()
                || (ctx.persona() == CallerContext.Persona.ROOT_STAFF && ctx.role() == StaffRole.ACCOUNTANT);
    }

    /** Ví của tổ hợp khác coi như không tồn tại — không lộ id chéo tenant. */
    private PointWallet ownedWallet(Partner root, Integer walletId) {
        return walletRepository.findById(walletId)
                .filter(w -> w.getRootPartnerId().equals(root.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Points wallet not found: #" + walletId));
    }

    private Map<Integer, PointWallet> walletsOf(Integer rootId, PointWalletOwnerType type, List<Integer> ownerIds) {
        if (ownerIds.isEmpty()) return Map.of();
        return walletRepository.findByRootPartnerIdAndOwnerTypeAndOwnerIdIn(rootId, type, ownerIds).stream()
                .collect(Collectors.toMap(PointWallet::getOwnerId, Function.identity()));
    }

    private CustomerView customerOf(PointWallet w) {
        String name;
        String phone;
        if (w.getOwnerType() == PointWalletOwnerType.PARENT) {
            Parent p = parentRepository.findById(w.getOwnerId()).orElse(null);
            name = p != null ? p.getFullName() : null;
            phone = p != null ? p.getPhone() : null;
        } else {
            Teacher t = teacherRepository.findById(w.getOwnerId()).orElse(null);
            name = t != null ? t.getFullName() : null;
            phone = t != null ? t.getPhoneNumber() : null;
        }
        return customer(w.getOwnerType(), w.getOwnerId(), name, phone, w);
    }

    private static CustomerView customer(PointWalletOwnerType type, Integer ownerId, String name, String phone,
                                         PointWallet w) {
        return new CustomerView(type, ownerId, name, phone, w != null ? w.getId() : null,
                w != null ? w.getPaidBalance() : 0, w != null ? w.getBonusBalance() : 0,
                w != null ? w.getStatus() : PointWalletStatus.ACTIVE);
    }

    private LocalDateTime startOf(Partner root, LocalDate date) {
        return tenantClock.toServer(root.getId(), date.atStartOfDay());
    }

    private LocalDateTime endOf(Partner root, LocalDate date) {
        return tenantClock.toServer(root.getId(), date.plusDays(1).atStartOfDay()).minusNanos(1);
    }

    /** Ô CSV: bọc ngoặc kép, nhân đôi ngoặc trong; chặn công thức Excel (=, +, -, @) bằng dấu nháy đơn. */
    private static String cell(String v) {
        if (v == null) return "";
        String s = v;
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
