package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.EnrollmentChangeRequests.TransferRequest;
import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.ClassCancellationChoice.Option;
import com.moovpark.moovparkbackend.models.enums.ExitOutcome;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

/** Q13: a guardian chooses; equivalent transfers execute atomically, outside refunds await owner evidence. */
@Service @RequiredArgsConstructor
public class ClassCancellationChoiceService {
    private final ClassCancellationChoiceRepository choices;
    private final EnrollmentExitRepository exitRecords;
    private final StudentRepository students;
    private final StudentClassRepository enrollments;
    private final ClassRepository classes;
    private final SeatWaitlistService seats;
    private final MoovPassKeyRepository keys;
    private final CallerContextService callers;
    private final GuardianAccessService guardians;
    private final EnrollmentChangeService changes;
    private final EnrollmentTransferService transfers;
    private final EnrollmentExitService exits;
    private final ClassCancellationService cancellations;
    private final FinanceSettingsService finance;
    private final DelegationGuard delegation;
    private final PlatformTransactionManager transactions;
    private final EntityManager entityManager;
    private final EnrollmentNotifier notifier;

    public record Quote(Integer studentId,Integer classId,Option choice,Integer destinationClassId,
                        int sessions,BigDecimal amount,String currencyCode,String quoteHash) {}
    public record Decision(Integer id,Integer studentId,Integer classId,Option choice,Integer destinationClassId,
                           int sessions,BigDecimal amount,String currencyCode,LocalDateTime chosenAt,
                           boolean resolved,Integer transferId,Integer exitId,String className,String destinationClassName,
                           String studentName,Integer guardianUserId,LocalDateTime resolvedAt,
                           String refundReference,Integer refundRecordedByUserId) {}
    public record ClassOption(Integer id,String className,String teacherName,String partnerName,boolean full) {}

    @Transactional(readOnly=true)
    public List<Decision> list(Integer student,User user) {
        var child=parentStudent(student,user);
        Map<Integer,ClassCancellationChoice> byClass=choices.findByStudentId(student).stream()
                .collect(java.util.stream.Collectors.toMap(ClassCancellationChoice::getClassId,r -> r,(a,b) -> a));
        Set<Integer> classIds=new TreeSet<>(byClass.keySet());
        byClass.values().stream().map(ClassCancellationChoice::getDestinationClassId)
                .filter(Objects::nonNull).forEach(classIds::add);
        Map<Integer,String> classNames=classNames(classIds,child.getRootTenantId(),null);
        Map<Integer,EnrollmentExit> refunds=refunds(byClass.values());
        List<Decision> result=new ArrayList<>();
        for (var enrollment:enrollments.findByStudentId(student)) {
            var clazz=changes.classInScope(enrollment.getClassId(),child.getRootTenantId(),null);
            if (clazz.getCancellationStartedAt()==null) continue;
            var decision=byClass.get(clazz.getId());
            if (decision!=null) result.add(view(decision,child.getFullName(),false,classNames,refunds));
            else if (clazz.isCancellationPending() && live(enrollment)) result.add(new Decision(null,student,clazz.getId(),null,null,
                    0,null,null,null,false,null,null,clazz.getClassName(),null,child.getFullName(),null,null,null,null));
        }
        return result;
    }

    @Transactional(readOnly=true)
    public List<Decision> staffList(Integer clazz,User user) {
        var ctx=callers.resolve(user);
        if (ctx.branchId()!=null) delegation.assertDelegated(ctx.branchId(),com.moovpark.moovparkbackend.models.enums.DelegatedCapability.MANAGE_STUDENTS);
        var source=changes.classInScope(clazz,ctx.rootId(),ctx.branchId());
        if (source.getCancellationStartedAt()==null) return List.of();
        List<Decision> result=new ArrayList<>();
        var active=enrollments.findByClassId(clazz);
        Map<Integer,ClassCancellationChoice> byStudent=choices.findByClassId(clazz).stream()
                .collect(java.util.stream.Collectors.toMap(ClassCancellationChoice::getStudentId,r -> r,(a,b) -> a));
        // Only students that will be rendered need a name lookup (P5-9).
        var visible=active.stream().filter(e -> byStudent.containsKey(e.getStudentId()) || live(e)).toList();
        var names=new HashMap<Integer,String>();
        students.findAllById(visible.stream().map(StudentClass::getStudentId).toList())
                .forEach(student -> names.put(student.getId(),student.getFullName()));
        Set<Integer> classIds=new TreeSet<>();
        classIds.add(clazz);
        byStudent.values().stream().map(ClassCancellationChoice::getDestinationClassId)
                .filter(Objects::nonNull).forEach(classIds::add);
        Map<Integer,String> classNames=classNames(classIds,ctx.rootId(),ctx.branchId());
        Map<Integer,EnrollmentExit> refunds=refunds(byStudent.values());
        for (var enrollment:visible) {
            var row=byStudent.get(enrollment.getStudentId());
            var studentName=names.get(enrollment.getStudentId());
            if (row!=null) result.add(view(row,studentName,true,classNames,refunds));
            else result.add(new Decision(null,enrollment.getStudentId(),clazz,null,null,0,null,null,null,false,null,null,
                    source.getClassName(),null,studentName,null,null,null,null));
        }
        return result;
    }

    @Transactional(readOnly=true)
    public List<ClassOption> options(Integer student,Integer clazz,User user) {
        var child=parentStudent(student,user);
        requirePending(clazz,child.getRootTenantId());
        var enrollment=enrollments.findByStudentIdAndClassId(student,clazz)
                .orElseThrow(() -> new ResourceNotFoundException("Cancellation enrollment not found."));
        if (!live(enrollment)) throw new BusinessException("CANCELLATION_ENROLLMENT_INACTIVE","Only active or frozen enrollments can choose compensation.");
        if (choices.findByStudentIdAndClassId(student,clazz).isPresent()) return List.of();
        var source=changes.classInScope(clazz,child.getRootTenantId(),null);
        if (source.getCourseId()==null) return List.of();
        var occupied=enrollments.findByStudentId(student).stream().filter(ClassCancellationChoiceService::live)
                .map(StudentClass::getClassId).collect(java.util.stream.Collectors.toSet());
        return classes.findByPartnerIdWithTeacher(child.getRootTenantId()).stream()
                .filter(c -> child.getBranchId()==null || Objects.equals(c.getPartnerId(),child.getBranchId()))
                .filter(c -> c.isAcceptingEnrollments() && !c.getId().equals(clazz)
                        && source.getCourseId().equals(c.getCourseId()) && !occupied.contains(c.getId()))
                .map(c -> new ClassOption(c.getId(),c.getClassName(),c.getTeacher()==null?null:c.getTeacher().getFullName(),
                        c.getPartner()==null?null:c.getPartner().getName(),c.getCapacity()!=null && c.getCapacity()>0 && seats.seatsTaken(c.getId())>=c.getCapacity()))
                .toList();
    }

    @Transactional(readOnly=true)
    public Quote preview(Integer student,Integer clazz,Option option,Integer destination,User user) {
        var child=parentStudent(student,user);
        requirePending(clazz,child.getRootTenantId());
        return quote(student,clazz,option,destination,child.getRootTenantId(),false);
    }

    public Decision choose(Integer student,Integer clazz,Option option,Integer destination,String hash,User user) {
        // {chi nhánh của lớp, root} cần báo — chỉ điền ở lần chọn hoàn tiền ĐẦU TIÊN (replay thì để null, không báo lại).
        Integer[] refundNotify={null,null};
        Decision decision=new TransactionTemplate(transactions).execute(status -> {
            var child=parentStudent(student,user);
            // Serialize the first decision on class rows; use the same ordering as transfer execution.
            Set<Integer> ids=new TreeSet<>(List.of(clazz));
            if (option==Option.TRANSFER && destination!=null) ids.add(destination);
            for (var id:ids) {
                var row=changes.classInScope(id,child.getRootTenantId(),null);
                entityManager.refresh(row,LockModeType.PESSIMISTIC_WRITE);
                changes.classInScope(id,child.getRootTenantId(),null);
            }
            var prior=choices.findByStudentIdAndClassId(student,clazz).orElse(null);
            if (prior!=null) {
                if (prior.getChoice()!=option || !Objects.equals(prior.getDestinationClassId(),destination)
                        || !Objects.equals(prior.getQuoteHash(),hash)) {
                    throw new BusinessException("CANCELLATION_CHOICE_EXISTS","A different guardian choice is already recorded.");
                }
                return view(prior,child.getFullName(),false);
            }
            requirePending(clazz,child.getRootTenantId());
            var quote=quote(student,clazz,option,destination,child.getRootTenantId(),true);
            if (!Objects.equals(hash,quote.quoteHash())) throw new BusinessException("CANCELLATION_QUOTE_CHANGED","Review a fresh cancellation quote.");
            var row=choices.saveAndFlush(ClassCancellationChoice.builder().rootTenantId(child.getRootTenantId())
                    .studentId(student).classId(clazz).choice(option).destinationClassId(destination).quoteHash(hash)
                    .sessions(quote.sessions()).amount(quote.amount()).currencyCode(quote.currencyCode()).guardianUserId(user.getId()).build());
            if (option==Option.TRANSFER) {
                var moved=transfers.executeCancellation(new TransferRequest(student,clazz,destination,
                        "Guardian selected equivalent class after center cancellation",null,null,hash,null,null,null),
                        child.getRootTenantId(),user.getId(),row.getId());
                row.setTransferId(moved.transferId());row.setResolvedAt(LocalDateTime.now());choices.saveAndFlush(row);
            } else if (option==Option.CREDIT) {
                // Tín dụng học phí là sổ nội bộ: chốt ngay trong cùng giao dịch với lựa chọn, không chờ trung tâm.
                // TC-B-05: an unpaid/zero-value enrollment has nothing to credit. Resolve the choice
                // instead of calling the credit ledger with 0 (which used to surface as a 500).
                if (row.getAmount()!=null && row.getAmount().signum()>0) {
                    var credited=exits.creditForCenterCancellation(student,clazz,child.getRootTenantId(),user.getId(),
                            row.getId(),row.getAmount(),row.getSessions());
                    row.setExitId(credited.exitId());
                }
                row.setResolvedAt(LocalDateTime.now());choices.saveAndFlush(row);
            } else if (option==Option.MAKEUP) {
                // TC-B-05: makeup rights were granted when the class was cancelled.
                row.setResolvedAt(LocalDateTime.now());choices.saveAndFlush(row);
            }
            if (option==Option.REFUND) {
                refundNotify[0]=changes.classInScope(clazz,child.getRootTenantId(),null).getPartnerId();
                refundNotify[1]=child.getRootTenantId();
            }
            return view(row,child.getFullName(),false);
        });
        if (refundNotify[0]!=null) notifyRefundPending(decision,refundNotify[0],refundNotify[1]);
        finalizeAfterSettlement(decision);
        return decision;
    }

    public Decision recordRefund(Integer student,Integer clazz,String reference,BigDecimal amount,User user) {
        Decision decision=new TransactionTemplate(transactions).execute(status -> {
            var ctx=callers.resolve(user);
            if (!ctx.isOwner()) throw new ForbiddenException("Only the school owner can record an outside refund.");
            if (ctx.branchId()!=null) delegation.assertDelegated(ctx.branchId(),com.moovpark.moovparkbackend.models.enums.DelegatedCapability.MANAGE_STUDENTS);
            var source=changes.classInScope(clazz,ctx.rootId(),ctx.branchId());
            entityManager.refresh(source,LockModeType.PESSIMISTIC_WRITE);
            changes.classInScope(clazz,ctx.rootId(),ctx.branchId());
            var row=choices.findByStudentIdAndClassId(student,clazz)
                    .orElseThrow(() -> new BusinessException("CANCELLATION_CHOICE_REQUIRED","The guardian must first choose refund."));
            if (!ctx.rootId().equals(row.getRootTenantId())) throw new ResourceNotFoundException("Cancellation choice not found.");
            if (row.getChoice()!=Option.REFUND) throw new BusinessException("CANCELLATION_NOT_REFUND","The guardian chose transfer.");
            if (amount==null || amount.compareTo(row.getAmount())!=0) throw new BusinessException("REFUND_AMOUNT_MISMATCH","Confirm the exact agreed refund amount.");
            finance.assertCanConfirmPayments(user);
            // No second refund is performed or recorded on replay, including after final class closure.
            if (row.getResolvedAt()!=null) {
                var recorded=view(row,studentName(student),true);
                if (recorded.refundReference()==null) {
                    throw new BusinessException("REFUND_EVIDENCE_REVIEW_REQUIRED","The recorded refund has no matching evidence. Reconcile it before replaying.");
                }
                if (!Objects.equals(reference==null?null:reference.strip(),recorded.refundReference())) {
                    throw new BusinessException("REFUND_REFERENCE_MISMATCH","This refund was already recorded with a different reference.");
                }
                return recorded;
            }
            var quote=quote(student,clazz,Option.REFUND,null,ctx.rootId(),true);
            if (!Objects.equals(row.getQuoteHash(),quote.quoteHash())) throw new BusinessException("CANCELLATION_QUOTE_CHANGED","Reconcile session changes before recording the agreed refund.");
            var refund=exits.refundForCenterCancellation(student,clazz,ctx.rootId(),user.getId(),reference,row.getId(),row.getAmount(),row.getSessions());
            row.setExitId(refund.exitId());row.setResolvedAt(LocalDateTime.now());choices.saveAndFlush(row);
            return view(row,studentName(student),true);
        });
        finalizeAfterSettlement(decision);
        return decision;
    }

    /** Hoàn tiền xảy ra ngoài hệ thống nên trung tâm phải được báo; gửi sau commit, lỗi thông báo không làm hỏng lựa chọn. */
    private void notifyRefundPending(Decision decision,Integer partnerId,Integer rootTenantId) {
        String amount=ParentNotificationI18n.formatMoney(decision.amount(),decision.currencyCode(),"en");
        notifier.toStaffAbout(decision.studentId(),partnerId,rootTenantId,"cancellation_refund_pending",
                ParentNotificationI18n.Key.CANCELLATION_REFUND_STAFF_TITLE,ParentNotificationI18n.Key.CANCELLATION_REFUND_STAFF_BODY,
                decision.className(),amount);
    }

    private void finalizeAfterSettlement(Decision decision) {
        if (decision.resolved()) {
            var row=choices.findById(decision.id()).orElseThrow();
            cancellations.finishIfSettled(row.getClassId(),row.getRootTenantId());
        }
    }

    private Student parentStudent(Integer student,User user) {
        var ctx=callers.resolve(user);
        if (!ctx.isParent()) throw new ForbiddenException("A guardian account is required.");
        var child=callers.requireStudent(ctx,student);
        if (!guardians.has(ctx.parentId(),child,GuardianAccessService.Right.PAY)) throw new ForbiddenException("Cancellation choices require the guardian's payment permission.");
        return child;
    }
    private void requirePending(Integer clazz,Integer root) {
        if (!changes.classInScope(clazz,root,null).isCancellationPending()) throw new BusinessException("CLASS_NOT_CANCELLING","The class is not awaiting cancellation.");
    }
    private Quote quote(Integer student,Integer clazz,Option option,Integer destination,Integer root,boolean lock) {
        if (option==null || option!=Option.TRANSFER && destination!=null || option==Option.TRANSFER && destination==null) {
            throw new BusinessException("CANCELLATION_OPTION_INVALID","Choose refund, tuition credit or an equivalent destination class.");
        }
        if (option==Option.TRANSFER) {
            var transfer=transfers.cancellationPreview(student,clazz,destination,root);
            return new Quote(student,clazz,option,destination,transfer.sessions(),transfer.sourceValue(),transfer.currencyCode(),transfer.quoteHash());
        }
        if (lock) keys.findCancellationSessionKeysForUpdate(student,clazz)
                .forEach(k -> entityManager.refresh(k,LockModeType.PESSIMISTIC_WRITE));
        var facts=lock?changes.lockedExitFacts(student,clazz,root,null):changes.exitFacts(student,clazz,root,null);
        if (!live(facts.enrollment())) throw new BusinessException("CANCELLATION_ENROLLMENT_INACTIVE","Only active or frozen enrollments can choose cancellation compensation.");
        if (!facts.lotPricingComplete() || facts.remaining()<0) throw new BusinessException("SESSION_LOTS_UNPRICED","Reconcile historical session prices and balances first.");
        if (option==Option.MAKEUP) {
            String signature=option.name()+"|"+root+"|"+student+"|"+clazz+"|"+facts.remaining();
            try {
                String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(signature.getBytes(StandardCharsets.UTF_8)));
                return new Quote(student,clazz,option,null,facts.remaining(),BigDecimal.ZERO,facts.currency(),hash);
            } catch (java.security.NoSuchAlgorithmException impossible) {throw new IllegalStateException(impossible);}
        }
        var amount=EnrollmentExitPolicy.roundMoney(facts.remainingValue(),facts.currency());
        // Refund và credit cùng số liệu nhưng khác tiền đề (hoàn ngoài hệ thống vs tín dụng nội bộ) nên không dùng chung hash.
        String signature=option.name()+"|"+root+"|"+student+"|"+clazz+"|"+facts.remaining()+"|"+amount+"|"+facts.currency()+"|"+facts.remainingLots();
        try {
            String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(signature.getBytes(StandardCharsets.UTF_8)));
            return new Quote(student,clazz,option,null,facts.remaining(),amount,facts.currency(),hash);
        } catch (java.security.NoSuchAlgorithmException impossible) {throw new IllegalStateException(impossible);}
    }
    private static boolean live(StudentClass enrollment) {
        return enrollment.getStatus()==com.moovpark.moovparkbackend.models.enums.EnrollmentStatus.ACTIVE
                || enrollment.getStatus()==com.moovpark.moovparkbackend.models.enums.EnrollmentStatus.FROZEN;
    }
    private String studentName(Integer studentId) {
        return students.findById(studentId).map(Student::getFullName).orElse(null);
    }
    private Decision view(ClassCancellationChoice row,String studentName,boolean includeInternalIds) {
        Set<Integer> ids=new TreeSet<>(List.of(row.getClassId()));
        if (row.getDestinationClassId()!=null) ids.add(row.getDestinationClassId());
        Map<Integer,String> classNames=classNames(ids,row.getRootTenantId(),null);
        Map<Integer,EnrollmentExit> refundMap=row.getExitId()==null?Map.of():exitRecords.findById(row.getExitId())
                .map(exit -> Map.of(exit.getId(),exit)).orElse(Map.of());
        return view(row,studentName,includeInternalIds,classNames,refundMap);
    }

    private Decision view(ClassCancellationChoice row,String studentName,boolean includeInternalIds,
                          Map<Integer,String> classNames,Map<Integer,EnrollmentExit> refunds) {
        EnrollmentExit refund = null;
        if (row.getChoice()==Option.REFUND && row.getExitId()!=null) {
            refund=refunds.get(row.getExitId());
            if (refund!=null && !(Objects.equals(refund.getCancellationChoiceId(),row.getId())
                    && Objects.equals(refund.getStudentId(),row.getStudentId())
                    && Objects.equals(refund.getClassId(),row.getClassId())
                    && refund.getOutcome()==ExitOutcome.REFUNDED_OUTSIDE)) refund=null;
        }
        return new Decision(row.getId(),row.getStudentId(),row.getClassId(),row.getChoice(),row.getDestinationClassId(),
                row.getSessions(),row.getAmount(),row.getCurrencyCode(),row.getChosenAt(),row.getResolvedAt()!=null,row.getTransferId(),row.getExitId(),
                classNames.get(row.getClassId()),
                row.getDestinationClassId()==null?null:classNames.get(row.getDestinationClassId()),
                studentName,includeInternalIds?row.getGuardianUserId():null,row.getResolvedAt(),
                refund==null?null:refund.getExternalRef(),
                includeInternalIds&&refund!=null?refund.getActorUserId():null);
    }

    private Map<Integer,String> classNames(Set<Integer> ids,Integer root,Integer branch) {
        Map<Integer,String> names=new HashMap<>();
        for (Integer id : ids) {
            if (id==null) continue;
            try {
                names.put(id,changes.classInScope(id,root,branch).getClassName());
            } catch (ResourceNotFoundException ignored) {
                // A destination outside the caller's branch stays unnamed instead of failing the whole
                // list (P5-7); the id itself already came from the scoped choice row.
            }
        }
        return names;
    }

    private Map<Integer,EnrollmentExit> refunds(java.util.Collection<ClassCancellationChoice> rows) {
        List<Integer> ids=rows.stream().map(ClassCancellationChoice::getExitId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        Map<Integer,EnrollmentExit> result=new HashMap<>();
        exitRecords.findAllById(ids).forEach(exit -> result.put(exit.getId(),exit));
        return result;
    }
}
