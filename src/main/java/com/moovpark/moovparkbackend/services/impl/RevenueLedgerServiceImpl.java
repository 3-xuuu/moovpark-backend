package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.RevenueResponses;
import com.moovpark.moovparkbackend.dto.response.RevenueResponses.DailyPoint;
import com.moovpark.moovparkbackend.dto.response.RevenueResponses.PartnerBreakdown;
import com.moovpark.moovparkbackend.dto.response.RevenueResponses.PartnerRevenueSummary;
import com.moovpark.moovparkbackend.dto.response.RevenueResponses.SourceBreakdown;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.RevenueLedger;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.royalty.RoyaltyService;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * RevenueLedgerServiceImpl — Implementation cua so cai doanh thu.
 * <p>
 * <b>Commission model hien tai = 0%</b> (theo quyet dinh nghiep vu).
 * Khi nao bat commission: thay {@link #COMMISSION_RATE} bang lookup
 * Partner.commissionRate (hoac config table) — moi entry tu thoi diem do
 * tu dong dung rate moi, entry cu khong bi anh huong (snapshot).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RevenueLedgerServiceImpl implements RevenueLedgerService {

    /**
     * WHY hardcode 0 thay vi enable ngay: nghiep vu chua chot ty le commission.
     * Khi bat: chuyen sang resolve tu Partner.commissionRate hoac config.
     * Snapshot value vao tung entry — bao cao lich su luon dung rate cu.
     */
    private static final BigDecimal COMMISSION_RATE = BigDecimal.ZERO;

    private static final List<RevenueSourceType> REVERSAL_TYPES =
            java.util.Arrays.stream(RevenueSourceType.values()).filter(RevenueSourceType::isReversal).toList();

    /**
     * WHY chuyen tu hang so PLATFORM_FEE_RATE sang RoyaltyService.resolveFeeRate?
     * -> Truoc day 2 noi (day + StatisticsServiceImpl) hardcode DOC LAP cung 0.05,
     *    phai tu nho dong bo tay khi doi %. RoyaltyService doc tu platform_fee_rules
     *    (nguon chan ly duy nhat, admin sua qua /admin/system/royalty) — fallback
     *    5% neu DB chua co row nao (giu nguyen hanh vi cu, khong vo dashboard).
     *    StatisticsServiceImpl.PLATFORM_FEE_RATE VAN con hardcode rieng — chua
     *    refactor trong dot nay (xem ghi chu trong PR).
     */
    private final RoyaltyService royaltyService;

    private final RevenueLedgerRepository ledgerRepository;
    private final PartnerRepository partnerRepository;

    // ──────────────────── REGISTRATION FEE ────────────────────

    @Override
    @Transactional
    public void recordRegistrationRevenue(RegistrationRequest registration, Invoice invoice) {
        // Idempotent guard — neu da co entry REGISTRATION_FEE cho registration nay thi skip.
        // Tranh double-ghi khi confirmInvoice bi replay (retry, replay queue, manual rerun).
        if (ledgerRepository.existsBySourceTypeAndSourceRefId(
                RevenueSourceType.REGISTRATION_FEE, registration.getId())) {
            log.info("Ledger entry already exists for REGISTRATION_FEE, registration={}, skip.",
                    registration.getId());
            return;
        }

        BigDecimal gross = invoice.getAmount();
        if (gross == null || gross.signum() < 0) {
            throw new BusinessException(
                    "Invoice amount must be non-negative for ledger entry, got: " + gross);
        }

        var partner = findPartnerForRegistration(registration);
        Integer complexId = partner.resolveCenterId();
        Integer zoneId = partner.getParentId() != null ? partner.getId() : null;

        var entry = buildEntry(
                LocalDateTime.now(),
                complexId,
                zoneId,
                RevenueSourceType.REGISTRATION_FEE,
                registration.getId(),
                gross,
                null,
                invoice.getCustodianNodeId()
        );
        ledgerRepository.save(entry);

        log.info("Ledger recorded REGISTRATION_FEE: registration={}, gross={}, complex={}, zone={}",
                registration.getId(), gross, complexId, zoneId);
    }

    // ──────────────────── MOOVPASS STANDALONE ────────────────────

    @Override
    @Transactional
    public void recordMoovPassStandaloneRevenue(MoovPassKey pass) {
        // Idempotent
        if (ledgerRepository.existsBySourceTypeAndSourceRefId(
                RevenueSourceType.MOOVPASS_STANDALONE, pass.getId())) {
            return;
        }

        BigDecimal gross = pass.getIssuePrice();
        if (gross == null || gross.signum() <= 0) {
            // Bundled pass (gross=0) hoac legacy (null) khong duoc record vao ledger
            // — day la guard mem cho phong khi caller goi nham, khong throw.
            log.debug("Skip ledger for non-revenue pass: id={}, source={}, price={}",
                    pass.getId(), pass.getSource(), gross);
            return;
        }

        var partner = partnerRepository.findById(pass.getPartnerId())
                .orElseThrow(() -> new BusinessException(
                        "Partner not found for pass: " + pass.getId()));

        Integer complexId = partner.resolveCenterId();
        // WHY zone_id NULL khi partner = Complex root: doanh thu thuan Complex,
        // khong gan voi Zone nao. Neu Zone phat hanh pass standalone -> set zoneId = partner.id.
        Integer zoneId = partner.getParentId() != null ? partner.getId() : null;

        var entry = buildEntry(
                LocalDateTime.now(),
                complexId,
                zoneId,
                RevenueSourceType.MOOVPASS_STANDALONE,
                pass.getId(),
                gross,
                null,
                // L5: ban le tai quay (khong qua invoice) → node phat hanh la node thu tien.
                pass.getPartnerId()
        );
        ledgerRepository.save(entry);

        log.info("Ledger recorded MOOVPASS_STANDALONE: pass={}, gross={}, complex={}",
                pass.getId(), gross, complexId);
    }

    // ──────────────────── MOOVPASS TOP-UP ────────────────────

    @Override
    @Transactional
    public void recordMoovPassTopUp(MoovPassKey pass, BigDecimal amount, String note, Integer custodianNodeId) {
        // Khong idempotent: moi lan nap them la 1 khoan thu rieng. Guard mem amount.
        if (amount == null || amount.signum() <= 0) {
            log.debug("Skip top-up ledger for non-positive amount: pass={}, amount={}",
                    pass.getId(), amount);
            return;
        }

        var partner = partnerRepository.findById(pass.getPartnerId())
                .orElseThrow(() -> new BusinessException(
                        "Partner not found for pass: " + pass.getId()));

        Integer complexId = partner.resolveCenterId();
        boolean isZone = partner.getParentId() != null;
        Integer zoneId = isZone ? partner.getId() : null;

        // WHY KHONG dung buildEntry: cac nhanh switch khong xu ly MOOVPASS_TOPUP +
        // top-up credit cho ZONE CON (zoneNet=gross), khac standalone (100% Complex).
        // Top-up la tien Zone thu truc tiep tu phu huynh -> giong REGISTRATION_FEE
        // (rate 0). Neu root tu phat hanh (khong co zone) -> complexNet=gross.
        // sourceType MOOVPASS_TOPUP = nhom rieng "Nap them buoi" tren dashboard.
        BigDecimal zoneNet = isZone ? amount : BigDecimal.ZERO;
        BigDecimal complexNet = isZone ? BigDecimal.ZERO : amount;

        var entry = RevenueLedger.builder()
                .occurredAt(LocalDateTime.now())
                .complexId(complexId)
                .zoneId(zoneId)
                .sourceType(RevenueSourceType.MOOVPASS_TOPUP)
                .sourceRefId(pass.getId())
                .custodianNodeId(custodianNodeId)
                .grossAmount(amount)
                .commissionRate(COMMISSION_RATE)
                .zoneNet(zoneNet)
                .complexNet(complexNet)
                .note(note != null && !note.isBlank() ? note : "MoovPass session top-up")
                .build();
        ledgerRepository.save(entry);

        log.info("Ledger recorded MOOVPASS_TOPUP: pass={}, amount={}, zone={}, complex={}",
                pass.getId(), amount, zoneId, complexId);
    }

    // ──────────────────── REVERSAL ────────────────────

    @Override
    @Transactional
    public void recordRegistrationReversal(RegistrationRequest registration, String reason) {
        reverse(RevenueSourceType.REGISTRATION_FEE, RevenueSourceType.REGISTRATION_REVERSAL,
                registration.getId(), reason);
    }

    // ──────────────────── GUEST ORDER + EVENT TICKET (L3) ────────────────────
    //
    // WHY 2 nguon nay: truoc L3 guest order va dang ky su kien tao invoice CONFIRMED
    // nhung KHONG ghi ledger → trang Doanh thu cua tenant thap hon con so MoovPark
    // dung tinh phi nen tang (PlatformFeeCalculator doc invoice). Luat: moi invoice
    // CONFIRMED co tien phai co dung 1 dong ledger.

    @Override
    @Transactional
    public void recordGuestOrderRevenue(Invoice invoice) {
        recordSellerRevenue(RevenueSourceType.GUEST_ORDER, invoice.getGuestOrderId(), invoice,
                "Guest order " + invoice.getGuestOrderId());
    }

    @Override
    @Transactional
    public void recordEventTicketRevenue(Invoice invoice) {
        recordSellerRevenue(RevenueSourceType.EVENT_TICKET, invoice.getEventRegistrationId(), invoice,
                "Event registration " + invoice.getEventRegistrationId());
    }

    @Override
    @Transactional
    public void recordEventTicketReversal(Integer eventRegistrationId, String reason) {
        reverse(RevenueSourceType.EVENT_TICKET, RevenueSourceType.EVENT_TICKET_REVERSAL,
                eventRegistrationId, reason);
    }

    /**
     * Ghi 1 dong cho khoan tien ma NGUOI BAN nhan tron (commission 0): chi nhanh ban
     * → zone_net, root ban → complex_net. Cung quy uoc voi MOOVPASS_TOPUP.
     */
    private void recordSellerRevenue(RevenueSourceType type, Integer sourceRefId, Invoice invoice, String note) {
        BigDecimal gross = invoice.getAmount();
        if (sourceRefId == null || gross == null || gross.signum() <= 0) {
            // Su kien mien phi van tao invoice 0d — khong phai doanh thu.
            log.debug("Skip {} ledger: ref={}, amount={}", type, sourceRefId, gross);
            return;
        }
        if (ledgerRepository.existsBySourceTypeAndSourceRefId(type, sourceRefId)) {
            log.info("Ledger entry already exists for {}, ref={}, skip.", type, sourceRefId);
            return;
        }

        var partner = partnerRepository.findById(invoice.getPartnerId())
                .orElseThrow(() -> new BusinessException(
                        "Partner not found for invoice: " + invoice.getId()));
        Integer complexId = partner.resolveCenterId();
        if (complexId == null) {
            // Partner khong thuoc cay root nao — khong co so de ghi. Khong throw: that
            // bai o day se rollback ca viec xac nhan thanh toan cua khach.
            log.warn("Skip {} ledger: partner {} has no root tenant (ref={})", type, partner.getId(), sourceRefId);
            return;
        }
        boolean isZone = partner.getParentId() != null;

        var entry = RevenueLedger.builder()
                .occurredAt(invoice.getConfirmedAt() != null ? invoice.getConfirmedAt() : LocalDateTime.now())
                .complexId(complexId)
                .zoneId(isZone ? partner.getId() : null)
                .sourceType(type)
                .sourceRefId(sourceRefId)
                .custodianNodeId(invoice.getCustodianNodeId())
                .grossAmount(gross)
                .commissionRate(COMMISSION_RATE)
                .zoneNet(isZone ? gross : BigDecimal.ZERO)
                .complexNet(isZone ? BigDecimal.ZERO : gross)
                .note(note)
                .build();
        ledgerRepository.save(entry);

        log.info("Ledger recorded {}: ref={}, gross={}, complex={}, zone={}",
                type, sourceRefId, gross, complexId, entry.getZoneId());
    }

    /**
     * Ghi dong doi dau cho entry goc {@code originalType} cua {@code sourceRefId}.
     * Khong sua entry goc — chi insert dong moi voi grossAmount/zoneNet/complexNet AM.
     */
    private void reverse(RevenueSourceType originalType, RevenueSourceType reversalType,
                         Integer sourceRefId, String reason) {
        // Tim entry goc de doi dau chinh xac (so tien co the khac voi invoice neu
        // co commission, vi entry goc da snapshot zoneNet/complexNet theo rate cu).
        var originals = ledgerRepository.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(
                originalType, sourceRefId);
        if (originals.isEmpty()) {
            log.warn("No {} entry found for ref={}, skip reversal.", originalType, sourceRefId);
            return;
        }

        // Idempotent: neu da co reversal cho ref nay thi thoi.
        if (ledgerRepository.existsBySourceTypeAndSourceRefId(reversalType, sourceRefId)) {
            log.info("{} already exists for ref={}, skip.", reversalType, sourceRefId);
            return;
        }

        // WHY chi reverse entry goc dau tien: theo invariant, 1 ref chi co dung 1
        // entry goc (idempotent luc ghi da chan duplicate). Neu nhieu hon, day la
        // data corruption — log warn.
        var original = originals.get(0);
        if (originals.size() > 1) {
            log.warn("Found {} {} entries for ref={}, expected 1. Reversing first one only.",
                    originals.size(), originalType, sourceRefId);
        }

        var reversal = RevenueLedger.builder()
                .occurredAt(LocalDateTime.now())
                .complexId(original.getComplexId())
                .zoneId(original.getZoneId())
                .sourceType(reversalType)
                .sourceRefId(sourceRefId)
                .custodianNodeId(original.getCustodianNodeId())
                .grossAmount(original.getGrossAmount().negate())
                .commissionRate(original.getCommissionRate())
                .zoneNet(original.getZoneNet().negate())
                .complexNet(original.getComplexNet().negate())
                .note("Reversal of ledger #%d. Reason: %s".formatted(original.getId(), reason))
                .build();
        ledgerRepository.save(reversal);

        log.info("Ledger {} recorded: ref={}, reversed={} from ledger #{}",
                reversalType, sourceRefId, original.getGrossAmount(), original.getId());
    }

    // ──────────────────── ROLL-UP SUMMARY ────────────────────

    /**
     * Implementation note: dung readOnly transaction de hint cho JPA bo write
     * flush/dirty check — query thuan tuy, khong dong vao state.
     */
    @Override
    @Transactional(readOnly = true)
    public PartnerRevenueSummary getSummaryForPartner(Integer partnerId, LocalDate from, LocalDate to) {
        if (partnerId == null) {
            throw new BusinessException("partnerId is required");
        }
        if (from == null || to == null || from.isAfter(to)) {
            throw new BusinessException("Invalid date range: from=" + from + ", to=" + to);
        }

        var partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new BusinessException("Partner not found: " + partnerId));

        // WHY end-of-day (23:59:59.999...): user pass "to" la 1 ngay (vd 2026-05-17),
        // expectation la INCLUSIVE entire day. Neu chi atStartOfDay() thi loi mat
        // het entry sau 00:00:00.
        LocalDateTime fromDt = from.atStartOfDay();
        LocalDateTime toDt = to.atTime(LocalTime.MAX);

        boolean isZone = partner.getParentId() != null;
        Integer scopeId = isZone ? partner.getId() : partner.getId();
        String scope = isZone ? "ZONE" : "COMPLEX";

        // WHY 2 nhanh repository: Zone va Complex query 2 cot khac nhau (zone_id vs
        // complex_id), su dung index khac nhau. Tach method o repository -> JPQL
        // tach va planner toi uu rieng cho moi case.
        var breakdownRows = isZone
                ? ledgerRepository.breakdownZone(scopeId, fromDt, toDt)
                : ledgerRepository.breakdownComplex(scopeId, fromDt, toDt);

        var trendRows = isZone
                ? ledgerRepository.dailyTrendZone(scopeId, fromDt, toDt)
                : ledgerRepository.dailyTrendComplex(scopeId, fromDt, toDt);

        List<SourceBreakdown> breakdown = new ArrayList<>();
        BigDecimal grossTotal = BigDecimal.ZERO;
        BigDecimal netTotal = BigDecimal.ZERO;
        for (Object[] row : breakdownRows) {
            RevenueSourceType type = (RevenueSourceType) row[0];
            BigDecimal gross = (BigDecimal) row[1];
            BigDecimal net = (BigDecimal) row[2];
            long count = ((Number) row[3]).longValue();

            breakdown.add(new SourceBreakdown(type.name(), gross, net, count));
            grossTotal = grossTotal.add(gross);
            netTotal = netTotal.add(net);
        }
        // WHY sort theo enum.name() o app layer (khong phai DB): bao dam thu tu
        // hien thi UI on dinh khi reversal entry chen vao giua dataset, khong phu
        // thuoc collation cua SQL Server.
        breakdown.sort(Comparator.comparing(SourceBreakdown::sourceType));

        // Daily trend: convert tu java.sql.Date (native query) -> LocalDate
        List<DailyPoint> trend = new ArrayList<>(trendRows.size());
        for (Object[] row : trendRows) {
            LocalDate day = ((Date) row[0]).toLocalDate();
            BigDecimal net = (BigDecimal) row[1];
            BigDecimal grossDay = (BigDecimal) row[2];
            trend.add(new DailyPoint(day, net, grossDay));
        }

        String currency = CurrencyResolver.fromCountry(partner.getCountry());

        // ─────────────── Platform fee (5%) — COMPLEX + CENTER Hyper License ───────────────
        // WHY theo type chu KHONG theo scope: CENTER co parentId=null nen scope="COMPLEX"
        //   (de query complex_net). CENTER mua goi subscription thuong (Trial/Pro/Plus)
        //   → KHONG chiu phi nen tang. NHUNG CENTER goi Hyper License = full quyen ngang
        //   COMPLEX → cung gach 5% nhu COMPLEX. ZONE → 0. Khop voi rule cua
        //   StatisticsServiceImpl.getCenterRevenueReport de 3 view doanh thu cung 1 con so.
        // WHY tinh tren grossTotal (khong netTotal): netTotal la commission split noi bo
        //   (Complex↜Zone), con phi nen tang la MoovPark↜Complex tren tong dong tien chuoi.
        boolean isHyperLicenseCenter = partner.getType() == PartnerType.CENTER
                && PlanType.fromDisplayName(partner.getPlanName()) == PlanType.HYPER_LICENSE;
        boolean chargesPlatformFee = partner.getType() == PartnerType.COMPLEX || isHyperLicenseCenter;
        // resolveFeeRate tra ve PERCENT (vd 5.00), khac PLATFORM_FEE_RATE cu la FRACTION
        // (0.05) — chia 100 de giu nguyen cong thuc multiply ben duoi.
        BigDecimal platformFeeRate = chargesPlatformFee
                ? royaltyService.resolveFeeRate(partnerId, LocalDateTime.now())
                        .divide(BigDecimal.valueOf(100), 6, java.math.RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        BigDecimal platformFee = grossTotal.multiply(platformFeeRate)
                .setScale(2, java.math.RoundingMode.HALF_UP);
        BigDecimal netAfterPlatformFee = grossTotal.subtract(platformFee);

        // Per-partner breakdown (chieu khac voi breakdown theo source). Chi COMPLEX
        // moi co partner con — ZONE tra list rong.
        List<PartnerBreakdown> partnerBreakdown = isZone
                ? List.of()
                : buildComplexPartnerBreakdown(partner, fromDt, toDt);

        return new RevenueResponses.PartnerRevenueSummary(
                from,
                to,
                scope,
                scopeId,
                partner.getName(),
                grossTotal,
                netTotal,
                platformFeeRate,
                platformFee,
                netAfterPlatformFee,
                breakdown,
                partnerBreakdown,
                trend,
                currency,
                isZone ? buildZoneCustody(partner, fromDt, toDt) : buildComplexCustody(partner, fromDt, toDt)
        );
    }

    /**
     * L5 — root dang giu ho tung chi nhanh bao nhieu. Moi (chi nhanh, node giu) la 1
     * nhom trong query; gom lai thanh 1 dong / chi nhanh.
     */
    private List<RevenueResponses.CustodyRow> buildComplexCustody(
            Partner root, LocalDateTime fromDt, LocalDateTime toDt) {
        var rows = ledgerRepository.custodyByBranchComplex(root.getId(), REVERSAL_TYPES, fromDt, toDt);
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Integer, List<Object[]>> byBranch = rows.stream()
                .collect(Collectors.groupingBy(r -> (Integer) r[0], java.util.LinkedHashMap::new, Collectors.toList()));
        Map<Integer, String> names = partnerRepository.findAllById(byBranch.keySet()).stream()
                .collect(Collectors.toMap(Partner::getId, Partner::getName, (a, b) -> a));

        List<RevenueResponses.CustodyRow> result = new ArrayList<>(byBranch.size());
        byBranch.forEach((branchId, groups) -> result.add(toCustodyRow(
                branchId, names.getOrDefault(branchId, "Zone #" + branchId), root.getId(),
                groups.stream().map(g -> new Object[]{g[1], g[2]}).toList())));
        result.sort(Comparator.comparing(RevenueResponses.CustodyRow::collected).reversed());
        return result;
    }

    private List<RevenueResponses.CustodyRow> buildZoneCustody(
            Partner zone, LocalDateTime fromDt, LocalDateTime toDt) {
        var rows = ledgerRepository.custodyZone(zone.getId(), REVERSAL_TYPES, fromDt, toDt);
        if (rows.isEmpty()) {
            return List.of();
        }
        return List.of(toCustodyRow(zone.getId(), zone.getName(), zone.resolveCenterId(), rows));
    }

    /**
     * @param groups [custodianNodeId (nullable), sumGross] cua 1 chi nhanh. Node giu khac
     *               ca chi nhanh lan root (khong xay ra theo luat hien tai) tinh vao unknown
     *               de tong 3 cot luon bang collected.
     */
    static RevenueResponses.CustodyRow toCustodyRow(
            Integer branchId, String branchName, Integer rootId, List<Object[]> groups) {
        BigDecimal self = BigDecimal.ZERO;
        BigDecimal root = BigDecimal.ZERO;
        BigDecimal unknown = BigDecimal.ZERO;
        for (Object[] g : groups) {
            Integer custodian = (Integer) g[0];
            BigDecimal amount = (BigDecimal) g[1];
            if (branchId.equals(custodian)) {
                self = self.add(amount);
            } else if (custodian != null && custodian.equals(rootId)) {
                root = root.add(amount);
            } else {
                unknown = unknown.add(amount);
            }
        }
        return new RevenueResponses.CustodyRow(branchId, branchName,
                self.add(root).add(unknown), self, root, unknown);
    }

    /**
     * Build danh sach doanh thu theo tung Zone con + dong "root" cua Complex.
     * <p>
     * <b>WHY tach helper:</b> getSummaryForPartner da dai; logic resolve ten partner
     * + tinh % dong gop la 1 concern doc lap, tach ra de doc va test rieng.
     * <p>
     * <b>WHY batch findAllById (khong findById trong vong lap):</b> tranh N+1 query —
     * gom het zoneId roi fetch 1 lan, map id -> name trong memory.
     */
    private List<PartnerBreakdown> buildComplexPartnerBreakdown(
            Partner complex, LocalDateTime fromDt, LocalDateTime toDt) {

        var rows = ledgerRepository.partnerBreakdownComplex(
                complex.getId(), REVERSAL_TYPES, fromDt, toDt);
        if (rows.isEmpty()) {
            return List.of();
        }

        // Tong gross de tinh % dong gop. Tinh truoc khi build tung dong.
        BigDecimal total = rows.stream()
                .map(r -> (BigDecimal) r[1])
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Batch-fetch ten cac Zone con (zone_id NOT NULL) -> tranh N+1.
        List<Integer> zoneIds = rows.stream()
                .map(r -> (Integer) r[0])
                .filter(java.util.Objects::nonNull)
                .toList();
        Map<Integer, String> zoneNames = zoneIds.isEmpty()
                ? Map.of()
                : partnerRepository.findAllById(zoneIds).stream()
                    .collect(Collectors.toMap(Partner::getId, Partner::getName, (a, b) -> a));

        List<PartnerBreakdown> result = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            Integer zoneId = (Integer) row[0];
            BigDecimal revenue = (BigDecimal) row[1];
            long count = ((Number) row[2]).longValue();

            boolean isRoot = zoneId == null;
            Integer partnerId = isRoot ? complex.getId() : zoneId;
            // Zone bi xoa giua chung -> fallback ten generic thay vi nem loi.
            String name = isRoot
                    ? complex.getName()
                    : zoneNames.getOrDefault(zoneId, "Zone #" + zoneId);

            double pct = total.signum() > 0
                    ? revenue.multiply(BigDecimal.valueOf(100))
                        .divide(total, 1, java.math.RoundingMode.HALF_UP)
                        .doubleValue()
                    : 0.0;

            result.add(new PartnerBreakdown(partnerId, name, isRoot, revenue, count, pct));
        }
        return result;
    }

    // ══════════════════════════════════════════════════════════
    //                    PRIVATE HELPERS
    // ══════════════════════════════════════════════════════════

    private Partner findPartnerForRegistration(RegistrationRequest registration) {
        if (registration.getPartnerId() == null) {
            throw new BusinessException(
                    "Registration must have partnerId for ledger entry: " + registration.getId());
        }
        return partnerRepository.findById(registration.getPartnerId())
                .orElseThrow(() -> new BusinessException(
                        "Partner not found for registration: " + registration.getId()));
    }

    /**
     * WHY tach helper: 3 method record deu build cau truc giong nhau,
     * khac biet chi o sourceType/sourceRefId/note. Tap trung logic split
     * gross -> zone_net + complex_net o 1 cho de bao trì khi enable commission.
     */
    private RevenueLedger buildEntry(
            LocalDateTime occurredAt,
            Integer complexId,
            Integer zoneId,
            RevenueSourceType sourceType,
            Integer sourceRefId,
            BigDecimal gross,
            String note,
            Integer custodianNodeId
    ) {
        BigDecimal rate = COMMISSION_RATE;
        BigDecimal complexCut;
        BigDecimal zoneCut;

        switch (sourceType) {
            case MOOVPASS_STANDALONE -> {
                // MoovPass standalone -> 100% ve Complex, Zone khong an phan tram.
                complexCut = gross;
                zoneCut = BigDecimal.ZERO;
            }
            case REGISTRATION_FEE, REGISTRATION_REVERSAL -> {
                // Hoc phi: split theo commission rate. Reversal dao dau o tang goi method.
                complexCut = gross.multiply(rate).setScale(2, java.math.RoundingMode.HALF_UP);
                zoneCut = gross.subtract(complexCut);
            }
            default -> throw new BusinessException("Unsupported source type: " + sourceType);
        }

        return RevenueLedger.builder()
                .occurredAt(occurredAt)
                .complexId(complexId)
                .zoneId(zoneId)
                .sourceType(sourceType)
                .sourceRefId(sourceRefId)
                .custodianNodeId(custodianNodeId)
                .grossAmount(gross)
                .commissionRate(rate)
                .zoneNet(zoneCut)
                .complexNet(complexCut)
                .note(note)
                .build();
    }
}
