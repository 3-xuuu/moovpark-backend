package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.CollectionHubResponses.ReceivableItem;
import com.moovpark.moovparkbackend.dto.response.CollectionHubResponses.ReceivablePage;
import com.moovpark.moovparkbackend.dto.response.CollectionHubResponses.ReceivableSummary;
import com.moovpark.moovparkbackend.dto.response.CollectionHubResponses.TransactionItem;
import com.moovpark.moovparkbackend.dto.response.CollectionHubResponses.TransactionPage;
import com.moovpark.moovparkbackend.models.GuestOrder;
import com.moovpark.moovparkbackend.models.ManualPaymentProof;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.MoovPassTopUpRequest;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.ManualPaymentProofStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.GuestOrderRepository;
import com.moovpark.moovparkbackend.repositories.ManualPaymentProofRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassTopUpRequestRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.services.CollectionHubService;
import com.moovpark.moovparkbackend.models.PointTopup;
import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.repositories.PointTopupRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Xem {@link CollectionHubService}. Lọc/tìm/phân trang IN-MEMORY sau khi batch-enrich —
 * cùng lý do với PartnerInvoiceController và ManualPaymentProofServiceImpl.listForStaff:
 * số dòng/cây nhỏ và tiêu chí tìm nằm ở bảng khác (tên HV/PH). Đổi sang query khi cần.
 */
@Service
@RequiredArgsConstructor
public class CollectionHubServiceImpl implements CollectionHubService {

    private final TuitionChargeRepository chargeRepository;
    private final TuitionPaymentIntentRepository intentRepository;
    private final ManualPaymentProofRepository proofRepository;
    private final RegistrationRequestRepository registrationRepository;
    private final GuestOrderRepository guestOrderRepository;
    private final MoovPassTopUpRequestRepository topUpRequestRepository;
    private final MoovPassKeyRepository keyRepository;
    private final PointTopupRepository pointTopupRepository;
    private final PointWalletRepository pointWalletRepository;
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final PartnerRepository partnerRepository;

    // ──────────────────────────────────────────────────────────────────────────
    // KHOẢN PHẢI THU
    // ──────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public ReceivablePage listReceivables(Collection<Integer> partnerIds, String status, String q, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        List<TuitionCharge> all = chargeRepository.findByPartnerIdInOrderByCreatedAtDesc(partnerIds);
        LocalDate today = LocalDate.now();

        // Tổng theo SCOPE (không theo filter) — số trên đầu trang không đổi khi chuyển tab.
        String currency = resolveCurrency(partnerIds);
        long dueCount = 0, overdueCount = 0, paidCount = 0;
        BigDecimal dueTotal = BigDecimal.ZERO, overdueTotal = BigDecimal.ZERO, paidTotal = BigDecimal.ZERO;
        BigDecimal aging1To30 = BigDecimal.ZERO, aging31To60 = BigDecimal.ZERO;
        BigDecimal aging61To90 = BigDecimal.ZERO, aging90Plus = BigDecimal.ZERO;
        for (TuitionCharge c : all) {
            BigDecimal amt = c.getTotalAmount() == null ? BigDecimal.ZERO : c.getTotalAmount();
            if (c.getStatus() == TuitionChargeStatus.DUE) {
                if (isOverdue(c, today)) {
                    overdueCount++; overdueTotal = overdueTotal.add(amt);
                    switch (agingBucket(agingDays(c, today))) {
                        case "1-30" -> aging1To30 = aging1To30.add(amt);
                        case "31-60" -> aging31To60 = aging31To60.add(amt);
                        case "61-90" -> aging61To90 = aging61To90.add(amt);
                        default -> aging90Plus = aging90Plus.add(amt);
                    }
                }
                else { dueCount++; dueTotal = dueTotal.add(amt); }
            } else if (c.getStatus() == TuitionChargeStatus.PAID) {
                paidCount++; paidTotal = paidTotal.add(amt);
            }
        }
        ReceivableSummary summary = new ReceivableSummary(dueCount, dueTotal, overdueCount, overdueTotal,
                paidCount, paidTotal, aging1To30, aging31To60, aging61To90, aging90Plus, currency);

        // Enrich (batch): tên HV/PH/chi nhánh + cờ đang có ảnh chờ / link chưa hết hạn.
        Map<Integer, String> studentNames = names(studentRepository.findAllById(ids(all, TuitionCharge::getStudentId)),
                st -> st.getId(), st -> st.getFullName());
        Map<Integer, String> parentNames = names(parentRepository.findAllById(ids(all, TuitionCharge::getParentId)),
                pa -> pa.getId(), pa -> pa.getFullName());
        Map<Integer, String> branchNames = names(partnerRepository.findAllById(ids(all, TuitionCharge::getPartnerId)),
                Partner::getId, Partner::getName);
        List<Integer> chargeIds = ids(all, TuitionCharge::getId);
        Set<Integer> withPendingProof = new HashSet<>();
        Set<Integer> withPendingIntent = new HashSet<>();
        if (!chargeIds.isEmpty()) {
            proofRepository.findBySourceTypeAndSourceRefIdInAndStatus(
                            TuitionPaymentSourceType.TUITION_CHARGE, chargeIds, ManualPaymentProofStatus.PENDING)
                    .forEach(p -> withPendingProof.add(p.getSourceRefId()));
            LocalDateTime now = LocalDateTime.now();
            intentRepository.findBySourceTypeAndSourceRefIdInAndStatus(
                            TuitionPaymentSourceType.TUITION_CHARGE, chargeIds, TuitionPaymentIntentStatus.PENDING)
                    .stream()
                    .filter(i -> i.getExpiresAt() == null || i.getExpiresAt().isAfter(now))
                    .forEach(i -> withPendingIntent.add(i.getSourceRefId()));
        }

        String st = status == null ? "" : status.trim().toUpperCase();
        String needle = q == null ? "" : q.trim().toLowerCase();
        List<ReceivableItem> filtered = new ArrayList<>();
        for (TuitionCharge c : all) {
            boolean overdue = c.getStatus() == TuitionChargeStatus.DUE && isOverdue(c, today);
            if (!st.isEmpty()) {
                if ("OVERDUE".equals(st)) { if (!overdue) continue; }
                else if (!st.equals(c.getStatus().name())) continue;
            }
            long days = agingDays(c, today);
            ReceivableItem item = new ReceivableItem(
                    c.getId(), c.getPartnerId(), branchNames.get(c.getPartnerId()),
                    c.getRegistrationRequestId(),
                    c.getStudentId(), studentNames.get(c.getStudentId()),
                    c.getParentId(), parentNames.get(c.getParentId()),
                    c.getClassNameSnapshot(), c.getPlanNameSnapshot(), c.getSessions(),
                    c.getBaseAmount(), c.getDiscountAmount(), c.getTotalAmount(), c.getCurrencyCode(),
                    c.getDueDate(), c.getStatus().name(), overdue, overdue ? days : 0,
                    overdue ? agingBucket(days) : "CURRENT",
                    c.getPaidAt(), c.getInvoiceId(), c.getCreatedAt(),
                    withPendingProof.contains(c.getId()), withPendingIntent.contains(c.getId()));
            if (!needle.isEmpty() && !matches(needle, item.studentName(), item.parentName(), item.className(),
                    item.planName(), item.branchName(), plain(item.totalAmount()), "hp" + item.id())) {
                continue;
            }
            filtered.add(item);
        }
        long total = filtered.size();
        int totalPages = (int) Math.ceil((double) total / safeSize);
        List<ReceivableItem> items = filtered.stream().skip((long) safePage * safeSize).limit(safeSize).toList();
        return new ReceivablePage(items, safePage, safeSize, total, totalPages, summary);
    }

    private static boolean isOverdue(TuitionCharge c, LocalDate today) {
        return c.getDueDate() != null && c.getDueDate().isBefore(today);
    }

    private static long agingDays(TuitionCharge c, LocalDate today) {
        if (!isOverdue(c, today)) return 0;
        return java.time.temporal.ChronoUnit.DAYS.between(c.getDueDate(), today);
    }

    static String agingBucket(long days) {
        if (days <= 0) return "CURRENT";
        if (days <= 30) return "1-30";
        if (days <= 60) return "31-60";
        if (days <= 90) return "61-90";
        return "90+";
    }

    // ──────────────────────────────────────────────────────────────────────────
    // GIAO DỊCH
    // ──────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public TransactionPage listTransactions(Collection<Integer> partnerIds, String kind, String status, String q,
                                            int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        String k = kind == null ? "" : kind.trim().toUpperCase();
        List<TuitionPaymentIntent> intents = "MANUAL".equals(k) ? List.of()
                : intentRepository.findByPartnerIdInOrderByCreatedAtDesc(partnerIds);
        List<ManualPaymentProof> proofs = "ONLINE".equals(k) ? List.of()
                : proofRepository.findByPartnerIdInOrderBySubmittedAtDesc(partnerIds);

        // Gom nguồn của cả 2 loại rồi batch-load 1 lần theo sourceType.
        Map<TuitionPaymentSourceType, Set<Integer>> refs = new HashMap<>();
        intents.forEach(i -> refs.computeIfAbsent(i.getSourceType(), x -> new HashSet<>()).add(i.getSourceRefId()));
        proofs.forEach(p -> refs.computeIfAbsent(p.getSourceType(), x -> new HashSet<>()).add(p.getSourceRefId()));
        SourceIndex idx = loadSources(refs);
        Set<Integer> partnerSet = new HashSet<>();
        intents.forEach(i -> partnerSet.add(i.getPartnerId()));
        proofs.forEach(p -> partnerSet.add(p.getPartnerId()));
        Map<Integer, String> branchNames = names(partnerRepository.findAllById(partnerSet), Partner::getId, Partner::getName);
        Map<Integer, String> parentNames = names(parentRepository.findAllById(ids(proofs, ManualPaymentProof::getParentId)),
                pa -> pa.getId(), pa -> pa.getFullName());

        LocalDateTime now = LocalDateTime.now();
        List<TransactionItem> rows = new ArrayList<>();
        for (TuitionPaymentIntent i : intents) {
            Source src = idx.describe(i.getSourceType(), i.getSourceRefId());
            String st = switch (i.getStatus()) {
                case PAID -> "SUCCEEDED";
                case CANCELLED -> "CANCELLED";
                case FAILED -> "FAILED";
                case PENDING -> i.getExpiresAt() != null && i.getExpiresAt().isBefore(now) ? "EXPIRED" : "PENDING";
            };
            rows.add(new TransactionItem("ONLINE", i.getId(), i.getSourceType().name(), i.getSourceRefId(),
                    src.label(), i.getPartnerId(), branchNames.get(i.getPartnerId()), src.studentName(), src.parentName(),
                    i.getAmount(), i.getCurrencyCode(),
                    i.getProvider() != null ? i.getProvider().name() : null, st,
                    i.getPaidTransactionId(), null, i.getNote(),
                    i.getCreatedAt(), i.getPaidAt() != null ? i.getPaidAt() : i.getCreatedAt()));
        }
        for (ManualPaymentProof p : proofs) {
            Source src = idx.describe(p.getSourceType(), p.getSourceRefId());
            String st = switch (p.getStatus()) {
                case CONFIRMED -> "SUCCEEDED";
                case REJECTED -> "REJECTED";
                case PENDING -> "PENDING";
            };
            String parentName = p.getParentId() != null ? parentNames.get(p.getParentId()) : src.parentName();
            rows.add(new TransactionItem("MANUAL", p.getId() == null ? null : p.getId().longValue(),
                    p.getSourceType().name(), p.getSourceRefId(),
                    src.label(), p.getPartnerId(), branchNames.get(p.getPartnerId()), src.studentName(), parentName,
                    p.getAmount(), p.getCurrencyCode(), "BANK_TRANSFER", st,
                    p.getSender() != null ? p.getSender().getTransferRef() : null, p.getProofUrl(), p.getNote(),
                    p.getSubmittedAt(), p.getReviewedAt() != null ? p.getReviewedAt() : p.getSubmittedAt()));
        }
        rows.sort((a, b) -> {
            LocalDateTime x = a.createdAt(), y = b.createdAt();
            if (x == null) return 1;
            if (y == null) return -1;
            return y.compareTo(x);
        });

        String stFilter = status == null ? "" : status.trim().toUpperCase();
        String needle = q == null ? "" : q.trim().toLowerCase();
        List<TransactionItem> filtered = rows.stream()
                .filter(r -> stFilter.isEmpty() || stFilter.equals(r.status()))
                .filter(r -> needle.isEmpty() || matches(needle, r.studentName(), r.parentName(), r.sourceLabel(),
                        r.branchName(), r.reference(), r.method(), plain(r.amount())))
                .toList();
        long total = filtered.size();
        int totalPages = (int) Math.ceil((double) total / safeSize);
        List<TransactionItem> items = filtered.stream().skip((long) safePage * safeSize).limit(safeSize).toList();
        return new TransactionPage(items, safePage, safeSize, total, totalPages);
    }

    /** Mô tả 1 nguồn tiền (label + HV + PH) — cùng câu chữ với ManualPaymentProofServiceImpl. */
    private record Source(String label, String studentName, String parentName) {
        static final Source UNKNOWN = new Source(null, null, null);
    }

    private record SourceIndex(Map<Integer, RegistrationRequest> registrations,
                               Map<Integer, TuitionCharge> charges,
                               Map<Integer, GuestOrder> guestOrders,
                               Map<Integer, MoovPassTopUpRequest> topUps,
                               Map<Integer, MoovPassKey> keys,
                               Map<Integer, PointTopup> pointTopups,
                               Map<Integer, String> pointPayers,
                               Map<Integer, String> studentNames,
                               Map<Integer, String> parentNames) {
        Source describe(TuitionPaymentSourceType type, Integer refId) {
            if (type == null || refId == null) return Source.UNKNOWN;
            switch (type) {
                case REGISTRATION -> {
                    RegistrationRequest r = registrations.get(refId);
                    if (r == null) return new Source("Đăng ký #" + refId, null, null);
                    String cls = r.getClassEntity() != null ? r.getClassEntity().getClassName() : null;
                    return new Source("Học phí" + (cls != null ? " — " + cls : ""),
                            r.getStudent() != null ? r.getStudent().getFullName() : null,
                            r.getParent() != null ? r.getParent().getFullName() : null);
                }
                case TUITION_CHARGE -> {
                    TuitionCharge c = charges.get(refId);
                    if (c == null) return new Source("Học phí #" + refId, null, null);
                    return new Source("Học phí" + (c.getClassNameSnapshot() != null ? " — " + c.getClassNameSnapshot() : ""),
                            studentNames.get(c.getStudentId()), parentNames.get(c.getParentId()));
                }
                case GUEST_ORDER -> {
                    GuestOrder o = guestOrders.get(refId);
                    if (o == null) return new Source("Vé khách lẻ #" + refId, null, null);
                    return new Source("Vé khách lẻ " + o.getOrderCode(), o.getGuestName(), null);
                }
                case MOOVPASS_TOPUP -> {
                    MoovPassTopUpRequest r = topUps.get(refId);
                    if (r == null) return new Source("Nạp buổi #" + refId, null, null);
                    MoovPassKey key = keys.get(r.getMoovPassKeyId());
                    return new Source("Nạp " + r.getApprovedSessions() + " buổi"
                            + (key != null ? " — thẻ #" + key.getKeyCode() : ""),
                            key != null && key.getStudent() != null ? key.getStudent().getFullName() : null,
                            parentNames.get(r.getParentId()));
                }
                case POINT_TOPUP -> {
                    // Ví điểm W2: người trả là chủ ví — phụ huynh hoặc giáo viên (không có học viên).
                    PointTopup t = pointTopups.get(refId);
                    if (t == null) return new Source("Nạp điểm #" + refId, null, null);
                    return new Source("Nạp " + (t.getPaidPoints() + t.getBonusPoints()) + " điểm",
                            null, pointPayers.get(t.getWalletId()));
                }
                default -> { return new Source(type.name() + " #" + refId, null, null); }
            }
        }
    }

    private SourceIndex loadSources(Map<TuitionPaymentSourceType, Set<Integer>> refs) {
        List<Integer> regIds = new ArrayList<>(refs.getOrDefault(TuitionPaymentSourceType.REGISTRATION, Set.of()));
        Map<Integer, RegistrationRequest> registrations = regIds.isEmpty() ? Map.of()
                : byId(registrationRepository.findWithDetailsByIdIn(regIds), RegistrationRequest::getId);
        Map<Integer, TuitionCharge> charges = byId(chargeRepository.findAllById(
                refs.getOrDefault(TuitionPaymentSourceType.TUITION_CHARGE, Set.of())), TuitionCharge::getId);
        Map<Integer, GuestOrder> guestOrders = byId(guestOrderRepository.findAllById(
                refs.getOrDefault(TuitionPaymentSourceType.GUEST_ORDER, Set.of())), GuestOrder::getId);
        Map<Integer, MoovPassTopUpRequest> topUps = byId(topUpRequestRepository.findAllById(
                refs.getOrDefault(TuitionPaymentSourceType.MOOVPASS_TOPUP, Set.of())), MoovPassTopUpRequest::getId);
        Map<Integer, MoovPassKey> keys = byId(keyRepository.findAllById(
                topUps.values().stream().map(MoovPassTopUpRequest::getMoovPassKeyId).filter(Objects::nonNull).distinct().toList()),
                MoovPassKey::getId);
        Map<Integer, PointTopup> pointTopups = byId(pointTopupRepository.findAllById(
                refs.getOrDefault(TuitionPaymentSourceType.POINT_TOPUP, Set.of())), PointTopup::getId);
        Map<Integer, String> pointPayers = pointPayers(pointTopups.values());
        Set<Integer> studentIds = new HashSet<>();
        Set<Integer> parentIds = new HashSet<>();
        charges.values().forEach(c -> { if (c.getStudentId() != null) studentIds.add(c.getStudentId());
                                        if (c.getParentId() != null) parentIds.add(c.getParentId()); });
        topUps.values().forEach(r -> { if (r.getParentId() != null) parentIds.add(r.getParentId()); });
        Map<Integer, String> studentNames = names(studentRepository.findAllById(studentIds), st -> st.getId(), st -> st.getFullName());
        Map<Integer, String> parentNames = names(parentRepository.findAllById(parentIds), pa -> pa.getId(), pa -> pa.getFullName());
        return new SourceIndex(registrations, charges, guestOrders, topUps, keys, pointTopups, pointPayers,
                studentNames, parentNames);
    }

    /** walletId → tên người trả; giáo viên gắn nhãn để không nhầm với phụ huynh. Batch, không N+1. */
    private Map<Integer, String> pointPayers(Collection<PointTopup> topups) {
        if (topups.isEmpty()) return Map.of();
        List<PointWallet> wallets = pointWalletRepository.findAllById(
                topups.stream().map(PointTopup::getWalletId).distinct().toList());
        Map<Integer, String> parents = names(parentRepository.findAllById(wallets.stream()
                        .filter(w -> w.getOwnerType() == PointWalletOwnerType.PARENT).map(PointWallet::getOwnerId).toList()),
                pa -> pa.getId(), pa -> pa.getFullName());
        Map<Integer, String> teachers = names(teacherRepository.findAllById(wallets.stream()
                        .filter(w -> w.getOwnerType() == PointWalletOwnerType.TEACHER).map(PointWallet::getOwnerId).toList()),
                t -> t.getId(), t -> t.getFullName());
        Map<Integer, String> out = new HashMap<>();
        for (PointWallet w : wallets) {
            String name = w.getOwnerType() == PointWalletOwnerType.TEACHER
                    ? (teachers.get(w.getOwnerId()) != null ? teachers.get(w.getOwnerId()) + " (giáo viên)" : null)
                    : parents.get(w.getOwnerId());
            if (name != null) out.put(w.getId(), name);
        }
        return out;
    }

    // ──────────────────────────────────────────────────────────────────────────
    // helpers
    // ──────────────────────────────────────────────────────────────────────────

    private String resolveCurrency(Collection<Integer> partnerIds) {
        return partnerIds.stream().findFirst()
                .flatMap(partnerRepository::findById)
                .map(p -> {
                    Integer rootId = p.resolveTenantRootId();
                    Partner root = rootId != null && !rootId.equals(p.getId())
                            ? partnerRepository.findById(rootId).orElse(p) : p;
                    return CurrencyResolver.fromCountry(root.getCountry());
                })
                .orElse("VND");
    }

    private static <T> List<Integer> ids(List<T> items, Function<T, Integer> fn) {
        return items.stream().map(fn).filter(Objects::nonNull).distinct().toList();
    }

    private static <T> Map<Integer, T> byId(Iterable<T> items, Function<T, Integer> idFn) {
        Map<Integer, T> m = new HashMap<>();
        for (T t : items) m.put(idFn.apply(t), t);
        return m;
    }

    private static <T> Map<Integer, String> names(Iterable<T> items, Function<T, Integer> idFn, Function<T, String> nameFn) {
        Map<Integer, String> m = new HashMap<>();
        for (T t : items) m.put(idFn.apply(t), nameFn.apply(t));
        return m;
    }

    private static String plain(BigDecimal v) {
        return v == null ? null : v.stripTrailingZeros().toPlainString();
    }

    private static boolean matches(String needle, String... values) {
        for (String v : values) {
            if (v != null && v.toLowerCase().contains(needle)) return true;
        }
        return false;
    }
}
