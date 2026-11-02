package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.utils.CurrencyResolver;

import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/** C8: settle an approved education-session top-up without collecting new money. */
@Service @RequiredArgsConstructor
public class TuitionCreditTopUpService {
    private final MoovPassTopUpRequestRepository requests;
    private final MoovPassKeyRepository keys;
    private final ClassRepository classes;
    private final StudentClassRepository enrollments;
    private final PartnerRepository partners;
    private final CallerContextService callers;
    private final GuardianAccessService guardians;
    private final FinanceSettingsService finance;
    private final TuitionCreditAccountRepository accounts;
    private final TuitionCreditEntryRepository credits;
    private final TuitionCreditHoldService tuitionCreditHolds;
    private final TuitionPaymentIntentRepository intents;
    private final ManualPaymentProofRepository proofs;
    private final InvoiceRepository invoices;
    private final SessionLedgerService sessions;
    private final RevenueLedgerService revenue;
    private final EntityManager entityManager;

    public record Result(Integer requestId,Integer invoiceId,Integer moovPassKeyId,int sessions,
                         BigDecimal amount,String currencyCode,String status) {}

    @Transactional
    public Result pay(Integer requestId,User actor) {
        // The request also serializes external intent/proof insertion through V102's writer guard.
        var request=requests.findByIdForUpdate(requestId).orElseThrow(() -> new ResourceNotFoundException("Top-up request not found."));
        var ctx=callers.resolve(actor);
        var student=callers.requireStudent(ctx,request.getStudentId());
        if (ctx.isParent()) {
            if (!guardians.has(ctx.parentId(),student,GuardianAccessService.Right.PAY))
                throw new ForbiddenException("The guardian does not have payment permission.");
        } else {
            if (!ctx.persona().isTenant()) throw new ForbiddenException("A tenant or guardian account is required.");
            callers.requireNodeInScope(ctx,request.getPartnerId());
            finance.assertCanConfirmPayments(actor);
        }
        Integer root=student.getRootTenantId();
        if (root==null || !root.equals(partners.findById(request.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null)))
            throw new ForbiddenException("The top-up seller is outside the student's tenant.");
        if (request.getStatus()==MoovPassTopUpRequestStatus.PAID) {
            var receipt=invoices.findByTuitionCreditTopupId(requestId)
                    .orElseThrow(() -> new BusinessException("TOPUP_ALREADY_PAID","This request was already paid by another method."));
            return result(request,receipt);
        }
        if (request.getStatus()!=MoovPassTopUpRequestStatus.APPROVED)
            throw new BusinessException("TOPUP_NOT_APPROVED","Only an approved top-up can use tuition credit.");
        var amount=request.getTotalAmount();
        if (request.getApprovedSessions()==null || request.getApprovedSessions()<=0 || amount==null || amount.signum()<=0
                || request.getCurrencyCode()==null || EnrollmentExitPolicy.roundMoney(amount,request.getCurrencyCode()).compareTo(amount)!=0)
            throw new BusinessException("TOPUP_CREDIT_PRICE_INVALID","Reconcile the approved sessions, price and currency before paying.");
        if (intents.existsBySourceTypeAndSourceRefId(TuitionPaymentSourceType.MOOVPASS_TOPUP,requestId)
                || proofs.existsBySourceTypeAndSourceRefId(TuitionPaymentSourceType.MOOVPASS_TOPUP,requestId))
            throw new BusinessException("TOPUP_EXTERNAL_PAYMENT_HISTORY","Reconcile this request's external payment records before using credit.");
        accounts.ensureAccount(student.getId(),root);
        var account=accounts.lockAccount(student.getId()).orElseThrow();
        if (!Objects.equals(account.getRootTenantId(),root)) throw new BusinessException("Tuition credit tenant mismatch.");
        // Lock and refresh the card before reading its balance, as attendance/withdrawal do.
        var key=keys.findByIdForUpdate(request.getMoovPassKeyId()).orElseThrow(() -> new ResourceNotFoundException("MoovPass card not found."));
        entityManager.refresh(key,LockModeType.PESSIMISTIC_WRITE);
        var clazz=key.getClassId()==null?null:classes.findById(key.getClassId()).orElse(null);
        boolean active=key.getClassId()!=null && enrollments.findByStudentIdAndClassId(student.getId(),key.getClassId())
                .map(e -> e.getStatus()==EnrollmentStatus.ACTIVE).orElse(false);
        if (key.getPassType()!=3 || key.isRevoked() || !Objects.equals(key.getStudentId(),student.getId())
                || !Objects.equals(key.getPartnerId(),request.getPartnerId()) || !active || clazz==null
                || !clazz.isAcceptingEnrollments() || !Objects.equals(clazz.getPartnerId(),request.getPartnerId()))
            throw new BusinessException("TOPUP_CREDIT_CARD_INVALID","Use an active education-session card in an open class.");
        int count=request.getApprovedSessions();
        try {Math.addExact(key.getTotalSessions(),count);Math.addExact(key.getRemainingSessions(),count);}
        catch (ArithmeticException overflow) {throw new BusinessException("TOPUP_SESSION_LIMIT","The card session balance is too large.");}
        var portions=TuitionCreditService.allocate(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(root,student.getId()),
                request.getCurrencyCode(),amount,
                tuitionCreditHolds.activeHeldByCreditEntry(root,student.getId(),request.getCurrencyCode()));
        for (var portion:portions) credits.save(TuitionCreditEntry.builder().rootTenantId(root).studentId(student.getId())
                .topupRequestId(requestId).creditEntryId(portion.credit().getId()).sourceRevenueId(portion.credit().getSourceRevenueId())
                .custodianNodeId(portion.credit().getCustodianNodeId()).currencyCode(request.getCurrencyCode())
                .entryType("TOPUP_APPLICATION").amount(portion.amount().negate()).actorUserId(actor.getId()).build());
        credits.flush();
        key.addSessions(count);keys.save(key);
        sessions.recordPurchase(key,count,"TOPUP_TUITION_CREDIT",requestId,actor.getId(),amount,request.getCurrencyCode());
        for (var portion:portions) revenue.recordMoovPassTopUpCredit(key,portion.amount(),
                "Applied tuition credit #"+portion.credit().getId()+" for top-up #"+requestId,portion.credit().getCustodianNodeId(),request.getCurrencyCode());
        var receipt=invoices.save(Invoice.builder().moovPassKeyId(key.getId()).partnerId(request.getPartnerId())
                .tuitionCreditTopupId(requestId).currencyCode(CurrencyResolver.snapshotCode(request.getCurrencyCode())).amount(amount).status(InvoiceStatus.CONFIRMED)
                .paymentMethod(InvoicePaymentMethod.TUITION_CREDIT).confirmedBy(actor.getId())
                .createdAt(LocalDateTime.now()).confirmedAt(LocalDateTime.now()).note("Tuition credit for top-up #"+requestId).build());
        request.setStatus(MoovPassTopUpRequestStatus.PAID);request.setPaidAt(LocalDateTime.now());requests.save(request);
        return result(request,receipt);
    }

    private Result result(MoovPassTopUpRequest request,Invoice receipt) {
        return new Result(request.getId(),receipt.getId(),request.getMoovPassKeyId(),request.getApprovedSessions(),
                receipt.getAmount(),request.getCurrencyCode(),"PAID");
    }
}
