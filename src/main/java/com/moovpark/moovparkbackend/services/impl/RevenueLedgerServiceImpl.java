package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.RevenueResponses;
import com.moovpark.moovparkbackend.dto.response.RevenueResponses.DailyPoint;
import com.moovpark.moovparkbackend.dto.response.RevenueResponses.PartnerBreakdown;
import com.moovpark.moovparkbackend.dto.response.RevenueResponses.PartnerRevenueCurrencyGroup;
import com.moovpark.moovparkbackend.dto.response.RevenueResponses.PartnerRevenueCurrencyGroups;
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
import java.math.RoundingMode;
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
 * <b>Quy uoc 2 cot net</b> (P3, docs/ROLE_FUNCTION_MAP.md §10): {@code complex_net} luon
 * la PHAN CUA ROOT, {@code zone_net} la phan cua chi nhanh. Root tu ban → complex_net =
 * gross. Chi nhanh ban → complex_net = hoa hong root duoc nhan, zone_net = phan con lai.
 * Nho vay so hoa hong ky doi soat chi la SUM(complex_net) tren cac dong cua chi nhanh do.
 * <p>
 * Ty le doc tu {@link Partner#getCommissionPercent()} cua CHI NHANH (dieu khoan rieng
 * tung hop dong) va duoc SNAPSHOT vao {@code commission_rate} tung dong — doi ty le
 * khong lam thay doi so lieu qua khu.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RevenueLedgerServiceImpl implements RevenueLedgerService {

    /** Chia gross thanh phan root / phan chi nhanh theo ty le hoa hong da snapshot. */
    private record NetSplit(BigDecimal rate, BigDecimal complexNet, BigDecimal zoneNet) {}

    private static final List<RevenueSourceType> REVERSAL_TYPES =
            java.util.Arrays.stream(RevenueSourceType.values()).filter(RevenueSourceType::isReversal).toList();

    /** Sources that can never reuse tuition credit, so their gross is the cash movement (P4-10). */
    public static final List<RevenueSourceType> CASH_SOURCES = List.of(
            RevenueSourceType.MOOVPASS_STANDALONE,
            RevenueSourceType.GUEST_ORDER,
            RevenueSourceType.EVENT_TICKET,
            RevenueSourceType.POINT_TOPUP,
            RevenueSourceType.POINT_TOPUP_VOID,
            RevenueSourceType.POINT_REFUND,
            RevenueSourceType.POINT_REDEMPTION,
            RevenueSourceType.POINT_REDEMPTION_REVERSAL,
            RevenueSourceType.POINT_SPEND_OFFSET,
            RevenueSourceType.POINT_SPEND_OFFSET_REVERSAL);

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
    private final com.moovpark.moovparkbackend.repositories.SessionLedgerRepository sessionLedgerRepository;
    private final PartnerRepository partnerRepository;
    private final com.moovpark.moovparkbackend.repositories.TuitionCreditEntryRepository tuitionCredits;

    // ──────────────────── REGISTRATION FEE ────────────────────

    /**
     * The part of a mixed tuition receipt that was not paid with credit still needs an audit trail:
     * a counter method (CASH/BANK_TRANSFER) or a verified gateway transaction (PAYOS/VNPAY/STRIPE).
     */
    private static boolean hasMixedRemainderEvidence(Invoice invoice) {
        var method = invoice.getPaymentMethod();
        if (method == null || invoice.getCustodianNodeId() == null) return false;
        if (method.isManual()) return invoice.getTuitionCreditPaymentHash() != null;
        return invoice.getPaymentProvider() != null && invoice.getPaymentReference() != null;
    }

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

        if (invoice.getTuitionCreditChargeId()!=null || invoice.getPaymentMethod()==com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod.TUITION_CREDIT) {
            if (invoice.getTuitionCreditChargeId()==null) throw new BusinessException("Missing tuition credit charge.");
            var portions=tuitionCredits.findByChargeIdOrderByIdAsc(invoice.getTuitionCreditChargeId());
            BigDecimal funded=portions.stream().map(p -> p.getAmount().negate()).reduce(BigDecimal.ZERO,BigDecimal::add);
            BigDecimal expected=invoice.getTuitionCreditAmount()==null?gross:invoice.getTuitionCreditAmount();
            if (portions.isEmpty() || portions.stream().anyMatch(p -> p.getAmount().signum()>=0
                    || !java.util.Objects.equals(p.getStudentId(),registration.getStudentId())) || funded.compareTo(expected)!=0
                    || expected.signum()<=0 || expected.compareTo(gross)>0
                    || expected.compareTo(gross)<0 && !hasMixedRemainderEvidence(invoice)) {
                throw new BusinessException("TUITION_CREDIT_FUNDING_MISMATCH","Credit funding does not match this tuition invoice.");
            }
            for (var portion:portions) {
                var entry=buildEntry(LocalDateTime.now(),partner,
                    RevenueSourceType.REGISTRATION_FEE,registration.getId(),portion.getAmount().negate(),
                    "Applied tuition credit #"+portion.getCreditEntryId(),portion.getCustodianNodeId(),invoice.getCurrencyCode());
                entry.setCashMovementAmount(BigDecimal.ZERO);
                ledgerRepository.save(entry);
            }
            if (funded.compareTo(gross)<0) {
                var entry=buildEntry(LocalDateTime.now(),partner,
                    RevenueSourceType.REGISTRATION_FEE,registration.getId(),gross.subtract(funded),
                    "New money collected with tuition credit",invoice.getCustodianNodeId(),invoice.getCurrencyCode());
                entry.setCashMovementAmount(gross.subtract(funded));
                ledgerRepository.save(entry);
            }
            return;
        }
        var entry = buildEntry(
                LocalDateTime.now(),
                partner,
                RevenueSourceType.REGISTRATION_FEE,
                registration.getId(),
                gross,
                null,
                invoice.getCustodianNodeId(),
                invoice.getCurrencyCode()
        );
        entry.setCashMovementAmount(gross);
        ledgerRepository.save(entry);

        log.info("Ledger recorded REGISTRATION_FEE: registration={}, gross={}, complex={}, zone={}, commission={}",
                registration.getId(), gross, entry.getComplexId(), entry.getZoneId(), entry.getComplexNet());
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

        // WHY zone_id NULL khi partner = Complex root: doanh thu thuan Complex, khong gan
        // voi Zone nao. Zone phat hanh pass standalone → zone_id = partner.id va an phan
        // gross tru hoa hong (P3 — truoc day zone khong an gi, xem splitNet).
        var entry = buildEntry(
                LocalDateTime.now(),
                partner,
                RevenueSourceType.MOOVPASS_STANDALONE,
                pass.getId(),
                gross,
                null,
                // L5: ban le tai quay (khong qua invoice) → node phat hanh la node thu tien.
                pass.getPartnerId(),
                pass.getIssueCurrencyCode()
        );
        ledgerRepository.save(entry);

        log.info("Ledger recorded MOOVPASS_STANDALONE: pass={}, gross={}, complex={}, zone={}",
                pass.getId(), gross, entry.getComplexId(), entry.getZoneId());
    }

    // ──────────────────── MOOVPASS TOP-UP ────────────────────

    @Override
    @Transactional
    public void recordMoovPassTopUp(MoovPassKey pass, BigDecimal amount, String note, Integer custodianNodeId) {
        recordMoovPassTopUp(pass, amount, note, custodianNodeId, null);
    }

    @Override
    @Transactional
    public void recordMoovPassTopUp(MoovPassKey pass, BigDecimal amount, String note, Integer custodianNodeId, String currencyCode) {
        recordMoovPassTopUpWithCashMovement(pass, amount, note, custodianNodeId, currencyCode, amount);
    }

    @Override
    @Transactional
    public void recordMoovPassTopUpCredit(MoovPassKey pass, BigDecimal amount, String note, Integer custodianNodeId, String currencyCode) {
        recordMoovPassTopUpWithCashMovement(pass, amount, note, custodianNodeId, currencyCode, BigDecimal.ZERO);
    }

    private void recordMoovPassTopUpWithCashMovement(MoovPassKey pass, BigDecimal amount, String note,
                                                      Integer custodianNodeId, String currencyCode, BigDecimal cashMovement) {
        // Khong idempotent: moi lan nap them la 1 khoan thu rieng. Guard mem amount.
        if (amount == null || amount.signum() <= 0) {
            log.debug("Skip top-up ledger for non-positive amount: pass={}, amount={}",
                    pass.getId(), amount);
            return;
        }

        var partner = partnerRepository.findById(pass.getPartnerId())
                .orElseThrow(() -> new BusinessException(
                        "Partner not found for pass: " + pass.getId()));

        // WHY KHONG dung buildEntry: chi khac o note mac dinh — nhung note la tham so
        // cua buildEntry, nen tu P3 dung luon buildEntry cho dong nhat luat chia net.
        // sourceType MOOVPASS_TOPUP = nhom rieng "Nap them buoi" tren dashboard.
        var entry = buildEntry(
                LocalDateTime.now(),
                partner,
                RevenueSourceType.MOOVPASS_TOPUP,
                pass.getId(),
                amount,
                note != null && !note.isBlank() ? note : "MoovPass session top-up",
                custodianNodeId,
                currencyCode
        );
        entry.setCashMovementAmount(cashMovement);
        ledgerRepository.save(entry);

        log.info("Ledger recorded MOOVPASS_TOPUP: pass={}, amount={}, zone={}, complex={}",
                pass.getId(), amount, entry.getZoneId(), entry.getComplexId());
    }

    // ──────────────────── REVERSAL ────────────────────

    @Override
    @Transactional
    public void recordRegistrationReversal(RegistrationRequest registration, String reason) {
        reverse(RevenueSourceType.REGISTRATION_FEE, RevenueSourceType.REGISTRATION_REVERSAL,
                registration.getId(), reason);
    }

    private record LotRevenueSource(RevenueSourceType type, Integer refId) {}

    @Override
    @Transactional
    public void recordSessionLotRefund(java.util.List<com.moovpark.moovparkbackend.services.SessionLotAccounting.Slice> sources,
                                       BigDecimal amount, Integer exitId, String reason) {
        recordLotDisposition(sources,amount,exitId,reason,RevenueSourceType.ENROLLMENT_REFUND,true);
    }

    @Override
    @Transactional
    public java.util.List<CreditFunding> recordSessionLotCredit(
            java.util.List<com.moovpark.moovparkbackend.services.SessionLotAccounting.Slice> sources,
            BigDecimal amount, Integer exitId, String reason) {
        return recordLotDisposition(sources,amount,exitId,reason,RevenueSourceType.ENROLLMENT_REFUND,false).stream()
                .map(p -> new CreditFunding(p.original().getId(),p.original().getCustodianNodeId(),p.amount())).toList();
    }

    private record Disposed(RevenueLedger original, BigDecimal amount) {}

    private java.util.List<Disposed> recordLotDisposition(
            java.util.List<com.moovpark.moovparkbackend.services.SessionLotAccounting.Slice> sources,
            BigDecimal amount, Integer exitId, String reason, RevenueSourceType type, boolean cashPayout) {
        if (amount == null || amount.signum() <= 0
                || ledgerRepository.existsBySourceTypeAndSourceRefId(type, exitId)) return java.util.List.of();
        var disposed=new java.util.ArrayList<Disposed>();
        var origins = sessionLedgerRepository.findAllById(sources.stream().map(s -> s.sourceLotId())
                .filter(java.util.Objects::nonNull).distinct().toList()).stream()
                .collect(java.util.stream.Collectors.toMap(e -> e.getId(), e -> e));
        var weights = new java.util.LinkedHashMap<LotRevenueSource, BigDecimal>();
        for (var slice : sources) {
            if (slice.amount() == null || slice.amount().signum() <= 0) continue;
            var origin = origins.get(slice.sourceLotId());
            if (origin == null) throw new BusinessException("SESSION_LOT_SOURCE_MISSING", "The original purchase cannot be found.");
            LotRevenueSource source;
            if ("REGISTRATION".equals(origin.getRefType())) {
                source = new LotRevenueSource(RevenueSourceType.REGISTRATION_FEE, origin.getRefId());
            } else if ("STANDALONE".equals(origin.getRefType())) {
                source = new LotRevenueSource(RevenueSourceType.MOOVPASS_STANDALONE, origin.getMoovPassKeyId());
            } else if ("TRANSFER_PRICED".equals(origin.getRefType())) {
                source = new LotRevenueSource(RevenueSourceType.ENROLLMENT_TRANSFER_IN, origin.getRefId());
            } else if (origin.getRefType() != null && origin.getRefType().startsWith("TOPUP_")) {
                source = new LotRevenueSource(RevenueSourceType.MOOVPASS_TOPUP, origin.getMoovPassKeyId());
            } else throw new BusinessException("SESSION_LOT_SOURCE_MISSING", "This historic purchase needs its revenue source reconciled.");
            if (source.refId() == null) throw new BusinessException("SESSION_LOT_SOURCE_MISSING", "The purchase reference is missing.");
            weights.merge(source, slice.amount(), BigDecimal::add);
        }
        var groups = new java.util.LinkedHashMap<LotRevenueSource, java.util.List<RevenueLedger>>();
        var ids = new java.util.TreeSet<Integer>();
        for (var source : weights.keySet()) {
            var originals = ledgerRepository.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(source.type(), source.refId());
            groups.put(source, originals);
            originals.forEach(r -> ids.add(r.getId()));
        }
        // Stable lock order and cumulative cap prevent refunding the same money twice after carry/transfer.
        for (Integer id : ids) ledgerRepository.findByIdForUpdate(id).orElseThrow();
        if (ledgerRepository.existsBySourceTypeAndSourceRefId(type, exitId)) return java.util.List.of();
        BigDecimal totalWeight = weights.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalWeight.signum() <= 0) throw new BusinessException("SESSION_LOT_SOURCE_MISSING", "No paid purchase source was found.");
        BigDecimal allocated = BigDecimal.ZERO;
        BigDecimal seenWeight = BigDecimal.ZERO;
        int groupIndex = 0;
        for (var group : groups.entrySet()) {
            seenWeight=seenWeight.add(weights.get(group.getKey()));
            BigDecimal cumulative=++groupIndex==groups.size() ? amount : amount.multiply(seenWeight).divide(totalWeight,2,RoundingMode.DOWN);
            BigDecimal share=cumulative.subtract(allocated);
            allocated=cumulative;
            for (RevenueLedger original : group.getValue()) {
                BigDecimal reversed = ledgerRepository.refundedForOriginal(original.getId());
                if (group.getKey().type() == RevenueSourceType.REGISTRATION_FEE
                        && ledgerRepository.existsBySourceTypeAndSourceRefId(RevenueSourceType.REGISTRATION_REVERSAL, group.getKey().refId())) {
                    continue;
                }
                BigDecimal available = original.getGrossAmount().subtract(reversed).max(BigDecimal.ZERO);
                BigDecimal part = share.min(available);
                if (part.signum() > 0) {
                    saveNegativeLine(original,part,exitId,reason,type,cashPayout);
                    disposed.add(new Disposed(original,part));
                    share=share.subtract(part);
                }
                if (share.signum() == 0) break;
            }
            if (share.signum() > 0) throw new BusinessException("REFUND_EXCEEDS_SOURCE_BALANCE", "Part of this purchase has already been refunded or has no revenue evidence.");
        }
        return disposed;
    }

    @Override
    @Transactional
    public java.util.List<CreditFunding> recordSessionLotTransfer(
            java.util.List<com.moovpark.moovparkbackend.services.SessionLotAccounting.Slice> sources,
            com.moovpark.moovparkbackend.models.EnrollmentTransfer transfer, Integer destinationPartnerId, Integer cashCustodianId) {
        return settleSessionLotTransfer(sources,transfer,destinationPartnerId,cashCustodianId,null);
    }

    @Override
    @Transactional
    public java.util.List<CreditFunding> recordSessionLotTransferWithCredit(
            java.util.List<com.moovpark.moovparkbackend.services.SessionLotAccounting.Slice> sources,
            com.moovpark.moovparkbackend.models.EnrollmentTransfer transfer, Integer destinationPartnerId,
            java.util.List<CreditFunding> creditFunding) {
        if (creditFunding==null || transfer.getDifference().signum()<=0
                || creditFunding.stream().anyMatch(f -> f.amount()==null || f.amount().signum()<=0)
                || creditFunding.stream().map(CreditFunding::amount).reduce(BigDecimal.ZERO,BigDecimal::add)
                    .compareTo(transfer.getDifference())!=0) {
            throw new BusinessException("TRANSFER_CREDIT_FUNDING_MISMATCH","Credit funding must equal the positive transfer difference.");
        }
        return settleSessionLotTransfer(sources,transfer,destinationPartnerId,null,creditFunding);
    }

    private java.util.List<CreditFunding> settleSessionLotTransfer(
            java.util.List<com.moovpark.moovparkbackend.services.SessionLotAccounting.Slice> sources,
            com.moovpark.moovparkbackend.models.EnrollmentTransfer transfer, Integer destinationPartnerId, Integer cashCustodianId,
            java.util.List<CreditFunding> creditFunding) {
        if (ledgerRepository.existsBySourceTypeAndSourceRefId(RevenueSourceType.ENROLLMENT_TRANSFER_OUT,transfer.getId())
                || ledgerRepository.existsBySourceTypeAndSourceRefId(RevenueSourceType.ENROLLMENT_TRANSFER_IN,transfer.getId())) {
            throw new BusinessException("TRANSFER_ALREADY_SETTLED","This transfer has already been settled.");
        }
        var seller=partnerRepository.findById(destinationPartnerId).orElseThrow(() -> new BusinessException("Destination seller not found."));
        var portions=recordLotDisposition(sources,transfer.getSourceValue(),transfer.getId(),transfer.getReason(),RevenueSourceType.ENROLLMENT_TRANSFER_OUT,false);
        var credits=new java.util.ArrayList<CreditFunding>();
        BigDecimal carried=transfer.getSourceValue().min(transfer.getDestinationValue());
        BigDecimal allocated=BigDecimal.ZERO,seenSource=BigDecimal.ZERO;
        for (int i=0;i<portions.size();i++) {
            var portion=portions.get(i);
            seenSource=seenSource.add(portion.amount());
            BigDecimal cumulative=i==portions.size()-1 ? carried
                    : carried.multiply(seenSource).divide(transfer.getSourceValue(),2,RoundingMode.DOWN);
            BigDecimal share=cumulative.subtract(allocated);
            allocated=cumulative;
            Integer custodian=portion.original().getCustodianNodeId();
            if (share.signum()>0) {
                var entry=buildEntry(LocalDateTime.now(),seller,RevenueSourceType.ENROLLMENT_TRANSFER_IN,
                    transfer.getId(),share,"Tuition carried in transfer #"+transfer.getId(),custodian,transfer.getCurrencyCode());
                entry.setCashMovementAmount(BigDecimal.ZERO);
                ledgerRepository.save(entry);
            }
            BigDecimal credit=portion.amount().subtract(share);
            if (credit.signum()>0) credits.add(new CreditFunding(portion.original().getId(),custodian,credit));
        }
        BigDecimal cash=transfer.getDestinationValue().subtract(carried);
        if (creditFunding!=null) {
            for (var part:creditFunding) {
                var entry=buildEntry(LocalDateTime.now(),seller,RevenueSourceType.ENROLLMENT_TRANSFER_IN,
                    transfer.getId(),part.amount(),"Tuition credit applied in transfer #"+transfer.getId(),part.custodianNodeId(),transfer.getCurrencyCode());
                entry.setCashMovementAmount(BigDecimal.ZERO);
                ledgerRepository.save(entry);
            }
        } else if (cash.signum()>0) {
            var entry=buildEntry(LocalDateTime.now(),seller,RevenueSourceType.ENROLLMENT_TRANSFER_IN,
                transfer.getId(),cash,"Additional tuition for transfer #"+transfer.getId(),cashCustodianId,transfer.getCurrencyCode());
            entry.setCashMovementAmount(cash);
            ledgerRepository.save(entry);
        }
        return credits;
    }

    private void saveNegativeLine(RevenueLedger original, BigDecimal amount, Integer exitId, String reason,
                                  RevenueSourceType type, boolean cashPayout) {
        // Round the CUMULATIVE split, then subtract prior refunds. Repeated small refunds must not overdraw either node.
        BigDecimal priorGross = ledgerRepository.refundedForOriginal(original.getId());
        BigDecimal priorComplex = ledgerRepository.refundedComplexForOriginal(original.getId());
        BigDecimal targetComplex = original.getComplexNet().multiply(priorGross.add(amount))
                .divide(original.getGrossAmount(), 2, RoundingMode.HALF_UP);
        BigDecimal complexNet = targetComplex.subtract(priorComplex).max(BigDecimal.ZERO).min(amount);
        BigDecimal zoneNet = amount.subtract(complexNet);
        ledgerRepository.save(RevenueLedger.builder()
                .occurredAt(LocalDateTime.now())
                .complexId(original.getComplexId())
                .zoneId(original.getZoneId())
                .sourceType(type)
                .sourceRefId(exitId)
                .custodianNodeId(original.getCustodianNodeId())
                .currencyCode(original.getCurrencyCode())
                .reversesEntryId(original.getId())
                .grossAmount(amount.negate())
                .cashMovementAmount(cashPayout?amount.negate():BigDecimal.ZERO)
                .commissionRate(original.getCommissionRate())
                .zoneNet(zoneNet.negate())
                .complexNet(complexNet.negate())
                .note((type==RevenueSourceType.ENROLLMENT_REFUND
                        ? "Enrollment exit #%d returned part of ledger #%d. Reason: %s"
                        : "Enrollment transfer #%d moved value from ledger #%d. Reason: %s").formatted(exitId,original.getId(),reason))
                .build());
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

    // ──────────────────── POINTS (vi diem, §7.17: doanh thu luc NAP) ────────────────────

    @Override
    @Transactional
    public void recordPointTopup(com.moovpark.moovparkbackend.models.PointTopup topup) {
        BigDecimal gross = topup.getAmount();
        if (gross == null || gross.signum() <= 0
                || ledgerRepository.existsBySourceTypeAndSourceRefId(RevenueSourceType.POINT_TOPUP, topup.getId())) {
            return;
        }
        var root = partnerRepository.findById(topup.getRootPartnerId())
                .orElseThrow(() -> new BusinessException("Root not found for point top-up: " + topup.getId()));
        var entry = buildEntry(topup.getPaidAt() != null ? topup.getPaidAt() : LocalDateTime.now(), root,
                RevenueSourceType.POINT_TOPUP, topup.getId(), gross, "Point top-up #" + topup.getId(), root.getId(), topup.getCurrencyCode());
        // Legacy withdrawal credit moves tuition value into points without collecting money again.
        if (topup.getChannel() == com.moovpark.moovparkbackend.models.enums.PointTopupChannel.CREDIT) {
            entry.setCashMovementAmount(BigDecimal.ZERO);
        }
        ledgerRepository.save(entry);
        log.info("Ledger recorded POINT_TOPUP: topup={}, gross={}, complex={}", topup.getId(), gross, entry.getComplexId());
    }

    @Override
    @Transactional
    public void recordPointTopupVoid(Integer topupId, String reason) {
        reverse(RevenueSourceType.POINT_TOPUP, RevenueSourceType.POINT_TOPUP_VOID, topupId, reason);
    }

    @Override
    @Transactional
    public void recordPointRefund(Integer rootId, Integer refundLedgerId, BigDecimal amount, String note) {
        recordPointRefund(rootId, refundLedgerId, amount, note, null);
    }

    @Override
    @Transactional
    public void recordPointRefund(Integer rootId, Integer refundLedgerId, BigDecimal amount, String note, String currencyCode) {
        if (amount == null || amount.signum() <= 0
                || ledgerRepository.existsBySourceTypeAndSourceRefId(RevenueSourceType.POINT_REFUND, refundLedgerId)) {
            return;
        }
        var root = partnerRepository.findById(rootId)
                .orElseThrow(() -> new BusinessException("Root not found: " + rootId));
        ledgerRepository.save(buildEntry(LocalDateTime.now(), root, RevenueSourceType.POINT_REFUND, refundLedgerId,
                amount.negate(), note, rootId, currencyCode));
        log.info("Ledger recorded POINT_REFUND: root={}, point ledger #{}, amount=-{}", rootId, refundLedgerId, amount);
    }

    @Override
    @Transactional
    public void recordPointRedemption(com.moovpark.moovparkbackend.models.PointOrder order) {
        BigDecimal gross = order.getMoneyValue();
        if (gross == null || gross.signum() <= 0) {
            // Tra toan bang diem thuong: khuyen mai, gia tri doanh thu 0 (plan §3.3).
            return;
        }
        if (ledgerRepository.existsBySourceTypeAndSourceRefId(RevenueSourceType.POINT_REDEMPTION, order.getId())) {
            return;
        }
        var seller = partnerRepository.findById(order.getSellerNodeId())
                .orElseThrow(() -> new BusinessException("Seller not found for point order: " + order.getId()));
        // Luat 10: nguoi ban = khu (zone_id) hoac to hop; giu tien = to hop (tien nap nam o root).
        var entry = ledgerRepository.save(buildEntry(LocalDateTime.now(), seller, RevenueSourceType.POINT_REDEMPTION,
                order.getId(), gross, "Point order #" + order.getId(), order.getRootPartnerId(), order.getCurrencyCode()));
        recordSpendOffset(entry, order.getRootPartnerId());
        log.info("Ledger recorded POINT_REDEMPTION: order={}, gross={}, complex={}, zone={}, commission={}",
                order.getId(), gross, entry.getComplexId(), entry.getZoneId(), entry.getComplexNet());
    }

    @Override
    @Transactional
    public void recordPointRedemptionReversal(Integer pointOrderId, String reason) {
        var originals = ledgerRepository.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(
                RevenueSourceType.POINT_REDEMPTION, pointOrderId);
        reverse(RevenueSourceType.POINT_REDEMPTION, RevenueSourceType.POINT_REDEMPTION_REVERSAL, pointOrderId, reason);
        if (!originals.isEmpty()) {
            reverse(RevenueSourceType.POINT_SPEND_OFFSET, RevenueSourceType.POINT_SPEND_OFFSET_REVERSAL,
                    originals.get(0).getId(), reason);
        }
    }

    @Override
    @Transactional
    public void recordMoovPassPaidWithPoints(MoovPassKey pass, BigDecimal amount, String note, Integer rootId) {
        recordMoovPassPaidWithPoints(pass, amount, note, rootId, null);
    }

    @Override
    @Transactional
    public void recordMoovPassPaidWithPoints(MoovPassKey pass, BigDecimal amount, String note, Integer rootId, String currencyCode) {
        if (amount == null || amount.signum() <= 0) {
            return;
        }
        var partner = partnerRepository.findById(pass.getPartnerId())
                .orElseThrow(() -> new BusinessException("Partner not found for pass: " + pass.getId()));
        var spend = buildEntry(LocalDateTime.now(), partner, RevenueSourceType.MOOVPASS_TOPUP,
                pass.getId(), amount, note, rootId, currencyCode);
        // C12: the sale row keeps its gross as cash and the POINT_SPEND_OFFSET row below takes it back, so the pair nets to
        // zero new money (the money arrived at point top-up time).
        spend.setCashMovementAmount(amount);
        var entry = ledgerRepository.save(spend);
        recordSpendOffset(entry, rootId);
        log.info("Ledger recorded MOOVPASS_TOPUP paid with points: pass={}, amount={}, zone={}, complex={}",
                pass.getId(), amount, entry.getZoneId(), entry.getComplexId());
    }

    /**
     * Dong bu am o root cho mot khoan ban tra bang diem (§7.17): tien da vao doanh thu luc nap ({@code POINT_TOPUP}),
     * nen dong ban luc tieu phai tru lai, neu khong tong doanh thu cua cay bi dem hai lan. Dong ban van giu nguyen de
     * doi soat: phan cua khu nam o zone_net, to hop tra khu theo ky doi soat.
     */
    private void recordSpendOffset(RevenueLedger spend, Integer rootId) {
        var root = partnerRepository.findById(rootId)
                .orElseThrow(() -> new BusinessException("Root not found: " + rootId));
        ledgerRepository.save(buildEntry(spend.getOccurredAt(), root, RevenueSourceType.POINT_SPEND_OFFSET,
                spend.getId(), spend.getGrossAmount().negate(), "Paid with points, revenue booked at top-up (ledger #"
                        + spend.getId() + ")", rootId, spend.getCurrencyCode()));
    }

    /**
     * Ghi 1 dong cho khoan tien theo luat chia net chung ({@link #splitNet}): chi nhanh ban
     * → zone_net + hoa hong sang complex_net, root ban → complex_net tron. Cung quy uoc
     * voi MOOVPASS_TOPUP.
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
        var entry = buildEntry(
                invoice.getConfirmedAt() != null ? invoice.getConfirmedAt() : LocalDateTime.now(),
                partner,
                type,
                sourceRefId,
                gross,
                note,
                invoice.getCustodianNodeId(),
                invoice.getCurrencyCode()
        );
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
                .currencyCode(original.getCurrencyCode())
                .grossAmount(original.getGrossAmount().negate())
                // C12: reverse the cash evidence that was actually recorded. Using gross turned a credit top-up
                // reversal (cash=0) into a fake cash outflow (P4-7).
                .cashMovementAmount(original.getCashMovementAmount()==null?null:original.getCashMovementAmount().negate())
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
    @Transactional(readOnly = true,
            isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ,
            propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public PartnerRevenueSummary getSummaryForPartner(Integer partnerId, LocalDate from, LocalDate to) {
        return getSummaryForPartner(partnerId, from, to, null);
    }

    /**
     * Same summary restricted to one currency (TC-E-13). {@code currency == null} keeps the strict rule: a period with
     * several currencies or an unknown one is refused. With a currency, a period of several KNOWN currencies is viewed one
     * currency at a time; unknown-currency rows still stop the view, because they cannot be placed in any currency.
     */
    @Override
    @Transactional(readOnly = true,
            isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ,
            propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public PartnerRevenueSummary getSummaryForPartner(Integer partnerId, LocalDate from, LocalDate to, String currencyFilter) {
        String filter = null;
        if (currencyFilter != null && !currencyFilter.isBlank()) {
            filter = currencyFilter.trim().toUpperCase(java.util.Locale.ROOT);
            if (!filter.matches("[A-Z]{3}")) {
                throw new BusinessException("REVENUE_CURRENCY_INVALID", "Use an ISO 4217 currency code such as VND.");
            }
        }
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

        var currencyGroups = isZone
                ? ledgerRepository.currencyGroupsZone(scopeId, fromDt, toDt)
                : ledgerRepository.currencyGroupsComplex(scopeId, fromDt, toDt);
        boolean hasUnknown = currencyGroups.stream().anyMatch(g -> g[0] == null);
        if (filter == null ? currencyGroups.size() > 1 || hasUnknown : hasUnknown) {
            throw new BusinessException("REVENUE_CURRENCY_REVIEW_REQUIRED",
                    "This revenue period contains multiple or unknown currencies. Reconcile currency evidence before using a single-currency summary.");
        }
        // TC-E-13/E-14: an empty period must still carry the tenant's currency, not
        // null (the UI used to turn null into "S$0.00" even for a VND center).
        String currency = filter != null ? filter
                : currencyGroups.isEmpty()
                ? CurrencyResolver.fromCountry(currencyCountryOf(partner))
                : (String) currencyGroups.get(0)[0];

        // WHY 2 nhanh repository: Zone va Complex query 2 cot khac nhau (zone_id vs
        // complex_id), su dung index khac nhau. Tach method o repository -> JPQL
        // tach va planner toi uu rieng cho moi case.
        var breakdownRows = filter == null
                ? (isZone ? ledgerRepository.breakdownZone(scopeId, fromDt, toDt)
                          : ledgerRepository.breakdownComplex(scopeId, fromDt, toDt))
                : (isZone ? ledgerRepository.breakdownZone(scopeId, fromDt, toDt, filter)
                          : ledgerRepository.breakdownComplex(scopeId, fromDt, toDt, filter));

        var trendRows = filter == null
                ? (isZone ? ledgerRepository.dailyTrendZone(scopeId, fromDt, toDt)
                          : ledgerRepository.dailyTrendComplex(scopeId, fromDt, toDt))
                : (isZone ? ledgerRepository.dailyTrendZone(scopeId, fromDt, toDt, filter)
                          : ledgerRepository.dailyTrendComplex(scopeId, fromDt, toDt, filter));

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

        // ─────────────── Platform fee (5%) — COMPLEX + CENTER Hyper License ───────────────
        // WHY theo type chu KHONG theo scope: CENTER co parentId=null nen scope="COMPLEX"
        //   (de query complex_net). CENTER mua goi subscription thuong (Trial/Pro/Plus)
        //   → KHONG chiu phi nen tang. NHUNG CENTER goi Hyper License = full quyen ngang
        //   COMPLEX → cung gach 5% nhu COMPLEX. ZONE → 0. Cung luat voi
        //   PlatformFeeCalculator.chargesPlatformFee.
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
                : buildComplexPartnerBreakdown(partner, fromDt, toDt, filter);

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
                isZone ? buildZoneCustody(partner, fromDt, toDt, filter) : buildComplexCustody(partner, fromDt, toDt, filter),
                isZone ? List.of() : buildRootOwnSales(partner, fromDt, toDt, filter)
        );
    }

    @Override
    @Transactional(readOnly = true,
            isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ,
            propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public PartnerRevenueCurrencyGroups getCurrencyGroupsForPartner(Integer partnerId, LocalDate from, LocalDate to) {
        if (partnerId == null) throw new BusinessException("partnerId is required");
        if (from == null || to == null || from.isAfter(to)) {
            throw new BusinessException("Invalid date range: from=" + from + ", to=" + to);
        }
        var partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new BusinessException("Partner not found: " + partnerId));
        LocalDateTime fromDt = from.atStartOfDay();
        LocalDateTime toDt = to.atTime(LocalTime.MAX);
        boolean isZone = partner.getParentId() != null;
        var rows = isZone
                ? ledgerRepository.currencyTotalsZone(partnerId, fromDt, toDt)
                : ledgerRepository.currencyTotalsComplex(partnerId, fromDt, toDt);
        List<PartnerRevenueCurrencyGroup> groups = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            String currency = (String) row[0];
            groups.add(new PartnerRevenueCurrencyGroup(currency,
                    (BigDecimal) row[1], (BigDecimal) row[2],
                    ((Number) row[3]).longValue(),
                    currency == null || !currency.matches("[A-Z]{3}")));
        }
        return new PartnerRevenueCurrencyGroups(from, to, isZone ? "ZONE" : "COMPLEX",
                partnerId, partner.getName(), groups);
    }

    /**
     * P3 (§5.1) — phần root TỰ BÁN, tách theo nguồn, cho tab "Bán tại tổ hợp".
     * <p>
     * WHY {@code zone_id IS NULL} là đúng định nghĩa "root tự bán": mọi dòng do chi nhánh bán
     * đều mang zone_id (xem {@code splitNet}). Giữ cả dòng đảo trong kết quả và để FE lọc —
     * cùng quy ước với {@code breakdown}, để hai phần trên một trang không lệch luật.
     */
    private List<SourceBreakdown> buildRootOwnSales(Partner root, LocalDateTime fromDt, LocalDateTime toDt, String currency) {
        var rows = currency == null ? ledgerRepository.rootOwnSalesComplex(root.getId(), fromDt, toDt)
                : ledgerRepository.rootOwnSalesComplex(root.getId(), fromDt, toDt, currency);
        List<SourceBreakdown> result = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            RevenueSourceType type = (RevenueSourceType) row[0];
            BigDecimal gross = (BigDecimal) row[1];
            long count = ((Number) row[2]).longValue();
            // net = gross: root tự bán thì root giữ trọn, không có commission split.
            result.add(new SourceBreakdown(type.name(), gross, gross, count));
        }
        result.sort(Comparator.comparing(SourceBreakdown::sourceType));
        return result;
    }

    /**
     * L5 — root dang giu ho tung chi nhanh bao nhieu. Moi (chi nhanh, node giu) la 1
     * nhom trong query; gom lai thanh 1 dong / chi nhanh.
     */
    private List<RevenueResponses.CustodyRow> buildComplexCustody(
            Partner root, LocalDateTime fromDt, LocalDateTime toDt, String currency) {
        var rows = currency == null
                ? ledgerRepository.custodyByBranchComplex(root.getId(), REVERSAL_TYPES, CASH_SOURCES, fromDt, toDt)
                : ledgerRepository.custodyByBranchComplex(root.getId(), REVERSAL_TYPES, CASH_SOURCES, fromDt, toDt, currency);
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Integer, List<Object[]>> byBranch = rows.stream()
                .collect(Collectors.groupingBy(r -> (Integer) r[0], java.util.LinkedHashMap::new, Collectors.toList()));
        Map<Integer, Partner> nodes = partnerRepository.findAllById(byBranch.keySet()).stream()
                .collect(Collectors.toMap(Partner::getId, p -> p, (a, b) -> a));

        List<RevenueResponses.CustodyRow> result = new ArrayList<>(byBranch.size());
        byBranch.forEach((branchId, groups) -> {
            Partner node = nodes.get(branchId);
            // P4.3 (§11.3 luật 2): tổ hợp không "giữ hộ" khu tự vận hành — tiền đó là của tổ hợp.
            if (node != null && com.moovpark.moovparkbackend.services.OperatingUnitService.isSelfOperatedZone(node, root)) {
                return;
            }
            result.add(toCustodyRow(
                    branchId, node != null ? node.getName() : "Zone #" + branchId, root.getId(),
                    groups.stream().map(g -> new Object[]{g[1], g[2]}).toList()));
        });
        result.sort(Comparator.comparing(RevenueResponses.CustodyRow::collected).reversed());
        return result;
    }

    private List<RevenueResponses.CustodyRow> buildZoneCustody(
            Partner zone, LocalDateTime fromDt, LocalDateTime toDt, String currency) {
        Partner root = zone.getParentId() == null ? null : partnerRepository.findById(zone.getParentId()).orElse(null);
        if (com.moovpark.moovparkbackend.services.OperatingUnitService.isSelfOperatedZone(zone, root)) {
            return List.of();
        }
        var rows = currency == null
                ? ledgerRepository.custodyZone(zone.getId(), REVERSAL_TYPES, CASH_SOURCES, fromDt, toDt)
                : ledgerRepository.custodyZone(zone.getId(), REVERSAL_TYPES, CASH_SOURCES, fromDt, toDt, currency);
        if (rows.isEmpty()) {
            return List.of();
        }
        return List.of(toCustodyRow(zone.getId(), zone.getName(), zone.resolveCenterId(), rows));
    }

    /**
     * C12: custody is the evidenced cash movement. A row whose cash meaning is not proved (legacy credit-capable source with no
     * {@code cash_movement_amount}) must stop the reader: summing its gross would count reused credit as new money, and treating
     * it as zero would hide money. Shared by the revenue summary and live settlement so both fail on the same rows.
     *
     * @param unclassifiedIndex position of the unclassified-row count; mocks and older projections without it count as 0
     */
    public static void requireCashClassified(List<Object[]> rows, int unclassifiedIndex) {
        long unclassified = rows.stream()
                .filter(r -> r.length > unclassifiedIndex && r[unclassifiedIndex] instanceof Number)
                .mapToLong(r -> ((Number) r[unclassifiedIndex]).longValue())
                .sum();
        if (unclassified > 0) {
            throw new BusinessException("CUSTODY_CASH_REVIEW_REQUIRED",
                    unclassified + " ledger row(s) in this period have no cash-movement evidence. Reconcile them before relying on held money.");
        }
    }

    /**
     * @param groups [custodianNodeId (nullable), sumCash] cua 1 chi nhanh. Node giu khac
     *               ca chi nhanh lan root (khong xay ra theo luat hien tai) tinh vao unknown
     *               de tong 3 cot luon bang collected.
     */
    static RevenueResponses.CustodyRow toCustodyRow(
            Integer branchId, String branchName, Integer rootId, List<Object[]> groups) {
        BigDecimal self = BigDecimal.ZERO;
        BigDecimal root = BigDecimal.ZERO;
        BigDecimal unknown = BigDecimal.ZERO;
        boolean reviewRequired = false;
        for (Object[] g : groups) {
            Integer custodian = (Integer) g[0];
            BigDecimal amount = (BigDecimal) g[1];
            if (g.length > 2 && g[2] instanceof Number n && n.longValue() > 0) reviewRequired = true;
            if (branchId.equals(custodian)) {
                self = self.add(amount);
            } else if (custodian != null && custodian.equals(rootId)) {
                root = root.add(amount);
            } else {
                unknown = unknown.add(amount);
            }
        }
        return new RevenueResponses.CustodyRow(branchId, branchName,
                self.add(root).add(unknown), self, root, unknown, reviewRequired);
    }

    /** Currency belongs to the root brand; a branch inherits its parent's country. */
    private String currencyCountryOf(Partner partner) {
        if (partner.getCountry() != null && !partner.getCountry().isBlank()) return partner.getCountry();
        if (partner.getParentId() != null) {
            return partnerRepository.findById(partner.getParentId())
                    .map(Partner::getCountry).orElse(partner.getCountry());
        }
        return partner.getCountry();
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
            Partner complex, LocalDateTime fromDt, LocalDateTime toDt, String currency) {

        var rows = currency == null
                ? ledgerRepository.partnerBreakdownComplex(complex.getId(), fromDt, toDt)
                : ledgerRepository.partnerBreakdownComplex(complex.getId(), fromDt, toDt, currency);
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
     * Chia gross theo NGUOI BAN — luat duy nhat cho ca 6 nguon tien.
     * <p>
     * Root ban ({@code zone_id IS NULL}): khong co hoa hong, complex_net = gross.
     * Chi nhanh ban: complex_net = gross x ty le hoa hong cua CHI NHANH DO, phan con lai
     * la zone_net. Ty le tra ve de snapshot vao dong so.
     * <p>
     * <b>Doi so voi truoc P3:</b> MoovPass ban le do CHI NHANH phat hanh truoc day ghi
     * complex_net = gross (chi nhanh khong an gi) — lech voi §2.2 ("nguoi ban = node phat
     * hanh") va lech voi chinh hoc phi. Nay moi nguon dung 1 luat.
     */
    private NetSplit splitNet(Partner seller, BigDecimal gross) {
        if (seller.getParentId() == null) {
            return new NetSplit(BigDecimal.ZERO, gross, BigDecimal.ZERO);
        }
        BigDecimal rate = resolveCommissionRate(seller);
        BigDecimal complexCut = gross.multiply(rate).setScale(2, java.math.RoundingMode.HALF_UP);
        return new NetSplit(rate, complexCut, gross.subtract(complexCut));
    }

    /**
     * % hoa hong cua chi nhanh doi sang PHAN SO (7.50 → 0.075), scale 4 = do chinh xac
     * cua cot {@code revenue_ledger.commission_rate}. NULL (du lieu cu) → 0.
     */
    private BigDecimal resolveCommissionRate(Partner branch) {
        BigDecimal percent = branch.getCommissionPercent();
        if (percent == null || percent.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        return percent.divide(BigDecimal.valueOf(100), 4, java.math.RoundingMode.HALF_UP);
    }

    /**
     * WHY tach helper: 3 method record deu build cau truc giong nhau,
     * khac biet chi o sourceType/sourceRefId/note. Tap trung logic split
     * gross -> zone_net + complex_net o 1 cho.
     */
    private RevenueLedger buildEntry(
            LocalDateTime occurredAt,
            Partner seller,
            RevenueSourceType sourceType,
            Integer sourceRefId,
            BigDecimal gross,
            String note,
            Integer custodianNodeId
    ) {
        return buildEntry(occurredAt, seller, sourceType, sourceRefId, gross, note, custodianNodeId, null);
    }

    private RevenueLedger buildEntry(LocalDateTime occurredAt, Partner seller, RevenueSourceType sourceType,
                                     Integer sourceRefId, BigDecimal gross, String note, Integer custodianNodeId,
                                     String currencyCode) {
        var split = splitNet(seller, gross);
        return RevenueLedger.builder()
                .occurredAt(occurredAt)
                .complexId(seller.resolveCenterId())
                .zoneId(seller.getParentId() != null ? seller.getId() : null)
                .sourceType(sourceType)
                .sourceRefId(sourceRefId)
                .custodianNodeId(custodianNodeId)
                .grossAmount(gross)
                // C12: sources that cannot reuse credit move exactly their gross; credit-capable sources set it explicitly.
                .cashMovementAmount(sourceType.cashEqualsGross() ? gross : null)
                // TC-E-13: no ledger row without a currency. Zero-amount enrolments and legacy callers pass none,
                // so fall back to the seller tenant's currency instead of writing NULL.
                .currencyCode(currencyCode == null || currencyCode.isBlank()
                        ? CurrencyResolver.fromCountry(currencyCountryOf(seller))
                        : CurrencyResolver.snapshotCode(currencyCode))
                .commissionRate(split.rate())
                .zoneNet(split.zoneNet())
                .complexNet(split.complexNet())
                .note(note)
                .build();
    }
}
