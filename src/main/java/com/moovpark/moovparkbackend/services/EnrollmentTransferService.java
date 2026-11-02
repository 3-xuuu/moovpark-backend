package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.utils.CurrencyResolver;

import com.moovpark.moovparkbackend.dto.request.EnrollmentChangeRequests.TransferRequest;
import com.moovpark.moovparkbackend.dto.response.EnrollmentChangeResponses.*;
import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

/** A5-04: confirmed quote -> receipt/tuition credit -> revalued lots -> enrollment, in one transaction. */
@Service @RequiredArgsConstructor
public class EnrollmentTransferService {
    private final ClassRepository classes;
    private final StudentRepository students;
    private final PartnerRepository partners;
    private final StudentClassRepository enrollments;
    private final MoovPassKeyRepository keys;
    private final ClassTuitionPlanRepository plans;
    private final EnrollmentTransferRepository transfers;
    private final TuitionCreditEntryRepository credits;
    private final TuitionCreditHoldService tuitionCreditHolds;
    private final InvoiceRepository invoices;
    private final UserRepository users;
    private final SessionLedgerService sessions;
    private final EnrollmentService enrollmentService;
    private final EnrollmentTerms terms;
    private final SeatWaitlistService seats;
    private final MakeupService makeup;
    private final EnrollmentNotifier notifier;
    private final RevenueLedgerService revenues;
    private final BankAccountService banks;
    private final FinanceSettingsService finance;
    private final jakarta.persistence.EntityManager entityManager;
    private final TuitionCreditAccountRepository accounts;

    private record Quote(TransferPreview view, ClassEntity from, ClassEntity to, List<MoovPassKey> keys,
                         SessionLotAccounting.Valuation value, EnrollmentTerms.View terms) {}

    @Transactional(readOnly=true)
    public TransferPreview preview(Integer studentId,Integer fromClassId,Integer toClassId,Integer planId,
                                   Integer rootId,Integer branchId) {
        var from=scopedClass(fromClassId,rootId,branchId);
        var to=scopedClass(toClassId,rootId,null);
        var live=keys.findByStudentId(studentId).stream()
                .filter(k -> fromClassId.equals(k.getClassId()) && k.getPassType()==3 && !k.isRevoked())
                .sorted(Comparator.comparing(MoovPassKey::getId)).toList();
        return quote(studentId,from,to,planId,rootId,live,false).view();
    }

    @Transactional(readOnly=true)
    public TransferPreview cancellationPreview(Integer student,Integer fromId,Integer toId,Integer root) {
        var from=scopedClass(fromId,root,null);
        var to=scopedClass(toId,root,null);
        return quote(student,from,to,null,root,cancellationKeys(student,fromId,false),true).view();
    }

    @Transactional
    public EnrollmentChangeResult executeCancellation(TransferRequest request,Integer root,Integer actor,Integer choiceId) {
        var result=execute(request,root,null,actor,false,choiceId);
        transfers.flush();
        return result;
    }

    private List<MoovPassKey> cancellationKeys(Integer student,Integer clazz,boolean lock) {
        var cards=(lock?keys.findCancellationSessionKeysForUpdate(student,clazz):keys.findByStudentId(student)).stream()
                .filter(k -> clazz.equals(k.getClassId()) && k.getPassType()==3
                        && (!k.isRevoked() || MoovPassKey.REVOKE_REASON_FROZEN.equals(k.getRevokedReason())))
                .toList();
        if (lock) cards.forEach(k -> entityManager.refresh(k,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE));
        return cards.stream().sorted(Comparator.comparing(MoovPassKey::getId)).toList();
    }

    @Transactional
    public EnrollmentChangeResult execute(TransferRequest request,Integer rootId,Integer branchId,Integer actorUserId,boolean owner) {
        return execute(request,rootId,branchId,actorUserId,owner,null);
    }

    private EnrollmentChangeResult execute(TransferRequest request,Integer rootId,Integer branchId,Integer actorUserId,
                                            boolean owner,Integer choiceId) {
        ClassEntity from=scopedClass(request.fromClassId(),rootId,branchId);
        ClassEntity to=scopedClass(request.toClassId(),rootId,null);
        if (from.getId().equals(to.getId())) throw new BusinessException("TRANSFER_SAME_CLASS","Choose a different destination class.");
        boolean usesCredit=request.paymentMethod()==InvoicePaymentMethod.TUITION_CREDIT;
        if (usesCredit) {
            if (request.bankAccountIndex()!=null || request.paymentReference()!=null)
                throw new BusinessException("TRANSFER_CREDIT_EVIDENCE_INVALID","Credit payment must not include bank evidence.");
            finance.assertCanConfirmPayments(paymentActor(actorUserId));
            students.findByIdAndRootTenantId(request.studentId(),rootId)
                    .orElseThrow(() -> new ResourceNotFoundException("Student not found in this center."));
            // Credit top-ups lock account before card; transfers must keep the same order.
            accounts.ensureAccount(request.studentId(),rootId);
            var account=accounts.lockAccount(request.studentId()).orElseThrow();
            if (!rootId.equals(account.getRootTenantId())) throw new BusinessException("Tuition credit tenant mismatch.");
        }
        else assertManualEvidenceValid(request);
        // All transfers lock classes in the same order, before cards and enrollment rows.
        for (Integer id:new TreeSet<>(List.of(from.getId(),to.getId()))) {
            var locked=classes.findByIdForUpdate(id).orElseThrow();
            entityManager.refresh(locked,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        }
        var replay=prior(request,rootId);
        if (replay!=null) return result(replay);
        List<MoovPassKey> live=choiceId==null ? keys.findLiveSessionKeysForUpdate(request.studentId(),from.getId()).stream()
                .sorted(Comparator.comparing(MoovPassKey::getId)).toList() : cancellationKeys(request.studentId(),from.getId(),true);
        if (choiceId==null) live.forEach(k -> entityManager.refresh(k,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE));
        enrollments.findEnrollmentForUpdate(request.studentId(),from.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Student is not enrolled in the source class."));
        replay=prior(request,rootId);
        if (replay!=null) return result(replay);
        Quote quote=quote(request.studentId(),from,to,request.tuitionPlanId(),rootId,live,choiceId!=null);
        var view=quote.view();
        if (view.paidSessions()>0 || request.quoteHash()!=null) {
            if (!Objects.equals(view.quoteHash(),request.quoteHash())) {
                throw new BusinessException("TRANSFER_QUOTE_CHANGED","Review and confirm a fresh transfer quote before proceeding.");
            }
        }
        if (usesCredit && view.difference().signum()<=0)
            throw new BusinessException("TRANSFER_CREDIT_NOT_REQUIRED","Tuition credit requires a positive difference.");
        assertSeat(to,request.capacityOverrideReason(),owner);
        var transfer=transfers.save(EnrollmentTransfer.builder().rootTenantId(rootId).studentId(request.studentId())
                .fromClassId(from.getId()).toClassId(to.getId()).tuitionPlanId(view.tuitionPlanId())
                .cancellationChoiceId(choiceId).quoteHash(view.quoteHash()).currencyCode(view.currencyCode()).sessions(view.sessions()).paidSessions(view.paidSessions())
                .sourceValue(view.sourceValue()).targetUnitPrice(view.targetUnitPrice()).catalogValue(view.catalogValue()).destinationValue(view.destinationValue())
                .difference(view.difference()).actorUserId(actorUserId).reason(request.reason()).capacityOverrideReason(request.capacityOverrideReason()).build());
        Integer custodian=null;
        List<RevenueLedgerService.CreditFunding> appliedFunding=new ArrayList<>();
        if (view.difference().signum()>0) {
            if (!usesCredit) finance.assertCanConfirmPayments(paymentActor(actorUserId));
            if (usesCredit) {
                var portions=TuitionCreditService.allocate(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(rootId,request.studentId()),
                        view.currencyCode(),view.difference(),
                        tuitionCreditHolds.activeHeldByCreditEntry(rootId,request.studentId(),view.currencyCode()));
                for (var part:portions) {
                    credits.save(TuitionCreditEntry.builder().rootTenantId(rootId).studentId(request.studentId())
                            .appliedTransferId(transfer.getId()).creditEntryId(part.credit().getId())
                            .sourceRevenueId(part.credit().getSourceRevenueId()).custodianNodeId(part.credit().getCustodianNodeId())
                            .currencyCode(view.currencyCode()).entryType("TRANSFER_APPLICATION").amount(part.amount().negate())
                            .actorUserId(actorUserId).build());
                    appliedFunding.add(new RevenueLedgerService.CreditFunding(part.credit().getSourceRevenueId(),
                            part.credit().getCustodianNodeId(),part.amount()));
                }
                credits.flush();
            }
            Invoice receipt=receipt(transfer,to,request,actorUserId,branchId==null?rootId:branchId);
            custodian=receipt.getCustodianNodeId();
            transfer.setInvoiceId(receipt.getId());
        }
        var funding=usesCredit ? revenues.recordSessionLotTransferWithCredit(quote.value().remainingLots(),transfer,to.getPartnerId(),appliedFunding)
                : revenues.recordSessionLotTransfer(quote.value().remainingLots(),transfer,to.getPartnerId(),custodian);
        BigDecimal credited=BigDecimal.ZERO;
        for (var credit:funding) {
            credits.save(TuitionCreditEntry.builder().rootTenantId(rootId).studentId(request.studentId()).transferId(transfer.getId())
                    .sourceRevenueId(credit.sourceRevenueId()).custodianNodeId(credit.custodianNodeId())
                    .currencyCode(view.currencyCode()).amount(credit.amount()).actorUserId(actorUserId).build());
            credited=credited.add(credit.amount());
        }
        if (credited.compareTo(view.difference().min(BigDecimal.ZERO).negate())!=0) {
            throw new BusinessException("TRANSFER_CREDIT_MISMATCH","The tuition credit does not match the confirmed quote.");
        }
        if (choiceId!=null) live.forEach(k -> { if (MoovPassKey.REVOKE_REASON_FROZEN.equals(k.getRevokedReason())) k.restore(); });
        sessions.transferPriced(live,to.getId(),transfer.getId(),view.destinationValue(),view.currencyCode(),request.reason(),actorUserId);
        enrollmentService.transferOut(request.studentId(),from.getId(),"Transferred to "+to.getClassName(),actorUserId);
        makeup.cancelLiveRights(request.studentId(),from.getId());
        enrollmentService.enroll(request.studentId(),to.getId(),null,actorUserId);
        StudentClass destination=enrollments.findByStudentIdAndClassId(request.studentId(),to.getId()).orElseThrow();
        // A reactivated destination must not reuse a cancelled registration from a previous enrollment.
        destination.setRegistrationRequestId(null);
        destination.setEnrollmentTransferId(transfer.getId());
        destination.setCompletionResult(null); destination.setCompletedAt(null); destination.setCompletionDetail(null);
        destination.setTransferPolicySnapshot(quote.terms().preContract()?null:quote.terms().policy().deepCopy());
        destination.setTransferTermsVersion(quote.terms().preContract()?null:quote.terms().termsVersion());
        enrollments.save(destination);
        transfers.save(transfer);
        seats.offerFreeSeats(from.getId());
        notifier.toParentOf(request.studentId(),rootId,ParentNotificationI18n.Key.ENROLLMENT_TRANSFERRED_TITLE,
                ParentNotificationI18n.Key.ENROLLMENT_TRANSFERRED_BODY,from.getClassName(),to.getClassName(),view.sessions());
        return result(transfer);
    }

    private Quote quote(Integer studentId,ClassEntity from,ClassEntity to,Integer planId,Integer root,List<MoovPassKey> live,boolean cancellation) {
        if (from.getId().equals(to.getId())) throw new BusinessException("TRANSFER_SAME_CLASS","Choose a different destination class.");
        students.findByIdAndRootTenantId(studentId,root).orElseThrow(() -> new ResourceNotFoundException("Student not found in this center."));
        StudentClass source=enrollments.findByStudentIdAndClassId(studentId,from.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Student is not enrolled in the source class."));
        if (cancellation) {
            if (!from.isCancellationPending()) throw new BusinessException("CLASS_NOT_CANCELLING","The source class is not awaiting cancellation.");
            if (from.getCourseId()==null || !Objects.equals(from.getCourseId(),to.getCourseId())) {
                throw new BusinessException("CANCELLATION_COURSE_MISMATCH","Choose an equivalent class of the same course.");
            }
        } else if (from.getCancellationStartedAt()!=null) {
            throw new BusinessException("CANCELLATION_CHOICE_REQUIRED","The guardian must choose transfer or refund through class cancellation.");
        }
        if (source.getStatus()!=EnrollmentStatus.ACTIVE && !(cancellation && source.getStatus()==EnrollmentStatus.FROZEN)) throw new IllegalStateException("Only active enrollments can transfer."); // 409, like exiting an enrollment that has already ended
        if (!to.isAcceptingEnrollments()) throw new BusinessException("TRANSFER_DESTINATION_CLOSED","The destination class is closed.");
        if (enrollments.findByStudentIdAndClassId(studentId,to.getId())
                .map(e -> e.getStatus()==EnrollmentStatus.ACTIVE || e.getStatus()==EnrollmentStatus.FROZEN).orElse(false)) {
            throw new BusinessException("TRANSFER_DESTINATION_ENROLLED","The student already has an active or frozen enrollment there.");
        }
        if (live.stream().anyMatch(k -> k.getRemainingSessions()<0)) throw new BusinessException("SESSION_DEBT_TRANSFER","Settle owed sessions before transferring.");
        var rows=sessions.lotRows(studentId,from.getId());
        if (rows.stream().filter(e -> e.getMoovPassKeyId()==null).mapToInt(SessionLedgerEntry::getQuantity).sum()!=0) {
            throw new BusinessException("SESSION_LEDGER_MISMATCH","Reconcile session entries without a card before transferring.");
        }
        var ids=live.stream().map(MoovPassKey::getId).toList();
        var value=SessionLotAccounting.value(rows,ids);
        int count=live.stream().mapToInt(MoovPassKey::getRemainingSessions).sum();
        if (!value.complete() || value.balance()!=count || live.isEmpty() && source.getRegistrationRequestId()!=null) {
            throw new BusinessException("SESSION_LOTS_UNPRICED","Reconcile historic session prices and balances before transferring.");
        }
        String currency=value.currency();
        BigDecimal unit=BigDecimal.ZERO;
        Integer selected=null;
        if (value.paidRemaining()>0 && !cancellation) {
            var offered=plans.findActiveByClassId(to.getId());
            ClassTuitionPlan chosen;
            if (planId==null && offered.size()==1) chosen=offered.get(0);
            else chosen=offered.stream().filter(p -> planId!=null && p.getTuitionPlanId()==planId)
                    .findFirst().orElseThrow(() -> new BusinessException("TRANSFER_PLAN_REQUIRED","Choose an active tuition plan of the destination class."));
            var plan=chosen.getTuitionPlan();
            var seller=partners.findById(plan.getPartnerId()).orElseThrow(() -> new BusinessException("TRANSFER_PLAN_INVALID","Plan seller missing."));
            if (!root.equals(seller.resolveTenantRootId())) throw new ForbiddenException("The tuition plan belongs to another center.");
            if (!Objects.equals(currency,plan.getCurrencyCode())) throw new BusinessException("TRANSFER_CURRENCY_MISMATCH","Transfers cannot exchange tuition currencies.");
            unit=ClassTransferPricing.unitPrice(chosen,to); selected=chosen.getTuitionPlanId();
        }
        var amounts=ClassTransferPricing.calculate(value.remainingValue(),value.paidRemaining(),unit,currency);
        if (cancellation && value.paidRemaining()>0) unit=value.remainingValue().divide(BigDecimal.valueOf(value.paidRemaining()),8,java.math.RoundingMode.HALF_UP);
        String signature=(cancellation?"CENTER_CANCEL|":"")+studentId+"|"+from.getId()+"|"+to.getId()+"|"+selected+"|"+count+"|"+value.paidRemaining()
                +"|"+value.remainingValue().toPlainString()+"|"+unit.toPlainString()+"|"+currency+"|"+ids;
        for (var e:rows) if (ids.contains(e.getMoovPassKeyId())) signature+="|"+e.getId()+":"+e.getQuantity()+":"+e.getLotAmount()+":"+e.getLotCurrency();
        var agreed=terms.of(studentId,from.getId(),root,root.equals(from.getPartnerId())?null:from.getPartnerId(),from.getCourseId());
        signature+="|"+agreed.policy().toString()+"|"+agreed.termsVersion();
        String hash=hash(signature);
        return new Quote(new TransferPreview(studentId,from.getId(),to.getId(),selected,count,value.paidRemaining(),
                value.remainingValue(),unit,cancellation?value.remainingValue():amounts.catalogValue(),
                cancellation?value.remainingValue():amounts.destinationValue(),cancellation?BigDecimal.ZERO:amounts.difference(),currency,hash),
                from,to,List.copyOf(live),value,agreed);
    }

    /** Same evidence limits as a mixed tuition payment. The 200-character reference limit is already enforced by {@code @Size} on the request DTO. */
    private static void assertManualEvidenceValid(TransferRequest request) {
        if (request.paymentMethod()==null) return;
        if (request.bankAccountIndex()!=null && request.bankAccountIndex()<0
                || request.paymentMethod()==InvoicePaymentMethod.CASH && request.bankAccountIndex()!=null)
            throw new BusinessException("TRANSFER_PAYMENT_EVIDENCE_INVALID","Use a valid bank index; cash receipts do not use a bank account.");
    }

    private Invoice receipt(EnrollmentTransfer transfer,ClassEntity to,TransferRequest request,Integer actor,Integer collectingNode) {
        var method=request.paymentMethod();
        if (method==InvoicePaymentMethod.TUITION_CREDIT) {
            return invoices.save(Invoice.builder().enrollmentTransferId(transfer.getId()).partnerId(to.getPartnerId()).currencyCode(CurrencyResolver.snapshotCode(transfer.getCurrencyCode()))
                    .amount(transfer.getDifference()).status(InvoiceStatus.CONFIRMED).createdAt(LocalDateTime.now()).confirmedAt(LocalDateTime.now())
                    .paymentMethod(method).confirmedBy(actor).note("Tuition credit for class transfer #"+transfer.getId()).build());
        }
        if (method==null || !method.isManual()) throw new BusinessException("TRANSFER_PAYMENT_REQUIRED","Confirm the additional cash or bank payment before transferring.");
        BankAccount snapshot=null;
        if (method==InvoicePaymentMethod.BANK_TRANSFER) {
            if (request.bankAccountIndex()==null || request.paymentReference()==null || request.paymentReference().isBlank()) {
                throw new BusinessException("TRANSFER_BANK_EVIDENCE_REQUIRED","Choose the receiving bank account and enter the transfer reference.");
            }
            var bank=banks.listActiveForPayment(collectingNode).stream().filter(b -> b.index()==request.bankAccountIndex())
                    .findFirst().orElseThrow(() -> new BusinessException("TRANSFER_BANK_INVALID","The receiving bank account is not active."));
            snapshot=new BankAccount(bank.bankAccountNumber(),bank.bankName(),bank.accountHolder(),bank.qrCodeUrl(),true,bank.bankBin(),bank.id());
        }
        Integer custodian=banks.resolveManualCustodianId(collectingNode,method);
        String reference=request.paymentReference()==null?null:request.paymentReference().trim();
        if (method==InvoicePaymentMethod.BANK_TRANSFER
                && invoices.existsByCustodianNodeIdAndPaymentMethodAndPaymentReferenceAndEnrollmentTransferIdIsNotNull(custodian,method,reference)) {
            throw new BusinessException("TRANSFER_PAYMENT_REFERENCE_USED","This bank transfer reference has already been used for a class transfer.");
        }
        return invoices.save(Invoice.builder().enrollmentTransferId(transfer.getId()).partnerId(to.getPartnerId()).currencyCode(CurrencyResolver.snapshotCode(transfer.getCurrencyCode()))
                .custodianNodeId(custodian)
                .amount(transfer.getDifference()).status(InvoiceStatus.CONFIRMED).createdAt(LocalDateTime.now()).confirmedAt(LocalDateTime.now())
                .paymentMethod(method).paymentReference(reference)
                .bankInfoSnapshot(snapshot).confirmedBy(actor).note("Additional tuition for class transfer #"+transfer.getId()).build());
    }

    private EnrollmentTransfer prior(TransferRequest request,Integer root) {
        if (request.quoteHash()==null) return null;
        var found=transfers.findByRootTenantIdAndQuoteHash(root,request.quoteHash()).orElse(null);
        if (found!=null && (!found.getStudentId().equals(request.studentId()) || !found.getFromClassId().equals(request.fromClassId())
                || !found.getToClassId().equals(request.toClassId()))) throw new ForbiddenException("This quote belongs to another transfer.");
        if (found!=null && found.getInvoiceId()!=null) {
            boolean paidWithCredit=!credits.findByAppliedTransferIdOrderByIdAsc(found.getId()).isEmpty();
            if (paidWithCredit!=(request.paymentMethod()==InvoicePaymentMethod.TUITION_CREDIT))
                throw new BusinessException("TRANSFER_PAYMENT_MISMATCH","This transfer was settled with a different payment method.");
        }
        return found;
    }
    private User paymentActor(Integer id) {
        if (id==null) throw new ForbiddenException("A payment-confirming account is required.");
        return users.findById(id).orElseThrow(() -> new ForbiddenException("A payment-confirming account is required."));
    }
    private EnrollmentChangeResult result(EnrollmentTransfer transfer) {
        return new EnrollmentChangeResult(transfer.getStudentId(),transfer.getToClassId(),EnrollmentStatus.ACTIVE,
                transfer.getSessions(),transfer.getSessions(),transfer.getId(),transfer.getDifference(),transfer.getInvoiceId(),
                transfer.getDifference().min(BigDecimal.ZERO).negate(),transfer.getCurrencyCode());
    }
    private ClassEntity scopedClass(Integer id,Integer root,Integer branch) {
        ClassEntity clazz=classes.findById(id).orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        var seller=partners.findById(clazz.getPartnerId()).orElseThrow(() -> new ResourceNotFoundException("Class seller not found."));
        if (!root.equals(seller.resolveTenantRootId()) || branch!=null && !branch.equals(clazz.getPartnerId())) throw new ResourceNotFoundException("Class not found.");
        return clazz;
    }
    private void assertSeat(ClassEntity clazz,String override,boolean owner) {
        if (clazz.getCapacity()==null || clazz.getCapacity()<=0 || seats.seatsTaken(clazz.getId())<clazz.getCapacity()) return;
        if (override==null || override.isBlank()) throw new BusinessException("CLASS_FULL","The destination class is full.");
        if (!owner) throw new ForbiddenException("Only the school owner can exceed capacity.");
    }
    private String hash(String signature) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(signature.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
