package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.EnrollmentChangeResponses.ClassCancelFailure;
import com.moovpark.moovparkbackend.dto.response.EnrollmentChangeResponses.ClassCancelResult;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Trung tâm huỷ lớp (docs/VONG_DOI_HOC_VIEN_PLAN.md §12.6): ngừng nhận mới, huỷ các buổi sắp tới, dọn đơn chưa ngã ngũ, rồi cho
 * phụ huynh chọn chuyển lớp tương đương hoặc hoàn phần chưa học qua {@link ClassCancellationChoiceService}.
 * Chỉ đóng lớp sau khi không còn học viên ACTIVE/FROZEN hoặc đơn mở; lỗi riêng lẻ giữ lớp ở trạng thái đang huỷ.
 *
 * <p>Cố ý KHÔNG {@code @Transactional}: mỗi đơn chạy trong transaction riêng để lỗi một đơn không kéo cả lớp.
 * Gọi lại chỉ dọn đơn còn mở; không tự quyết định hình thức bù cho học viên. Lựa chọn và quyết toán của từng gia đình
 * chạy trong transaction riêng qua {@link ClassCancellationChoiceService}.</p>
 */
@Service
@Slf4j
public class ClassCancellationService {

    private final EnrollmentChangeService changeService;
    private final EnrollmentNotifier notifier;
    private final RegistrationService registrationService;
    private final ClassRepository classRepository;
    private final ClassScheduleRepository scheduleRepository;
    private final StudentClassRepository studentClassRepository;
    private final RegistrationRequestRepository registrationRepository;
    private final TransactionTemplate tx;
    private final TenantClock clock;
    private final EntityManager entityManager;
    private final MakeupService makeupService;
    private static final List<EnrollmentStatus> LIVE = List.of(EnrollmentStatus.ACTIVE,EnrollmentStatus.FROZEN);
    private static final List<RegistrationStatus> OPEN = List.of(RegistrationStatus.PENDING,RegistrationStatus.PAID,RegistrationStatus.WAITLISTED);

    public ClassCancellationService(EnrollmentChangeService changeService, EnrollmentNotifier notifier,
                                    RegistrationService registrationService, ClassRepository classRepository,
                                    ClassScheduleRepository scheduleRepository,
                                    StudentClassRepository studentClassRepository,
                                    RegistrationRequestRepository registrationRepository,
                                    PlatformTransactionManager transactionManager, TenantClock clock,
                                    EntityManager entityManager, MakeupService makeupService) {
        this.entityManager = entityManager;
        this.makeupService = makeupService;
        this.clock = clock;
        this.changeService = changeService;
        this.notifier = notifier;
        this.registrationService = registrationService;
        this.classRepository = classRepository;
        this.scheduleRepository = scheduleRepository;
        this.studentClassRepository = studentClassRepository;
        this.registrationRepository = registrationRepository;
        this.tx = new TransactionTemplate(transactionManager);
    }

    private record OpenOrder(Integer id, Integer studentId, Integer partnerId, RegistrationStatus status) {}

    private record Prepared(ClassEntity clazz, int sessionsCancelled, List<OpenOrder> openOrders,String reason) {}
    private record Progress(boolean completed,long studentsPending,long openOrdersPending) {}

    @org.springframework.transaction.annotation.Transactional(readOnly=true)
    public com.moovpark.moovparkbackend.dto.response.EnrollmentChangeResponses.ClassCancellationStatus status(
            Integer classId,Integer root,Integer branch) {
        var clazz=changeService.classInScope(classId,root,branch);
        return new com.moovpark.moovparkbackend.dto.response.EnrollmentChangeResponses.ClassCancellationStatus(classId,
                clazz.getCancellationStartedAt(),clazz.getCancellationReason(),clazz.getCancellationStartedAt()!=null && clazz.isClosed(),
                studentClassRepository.countByClassIdAndStatusIn(classId,LIVE),registrationRepository.countByClassIdAndStatusIn(classId,OPEN));
    }

    public ClassCancelResult cancel(Integer classId, String reason, Integer rootTenantId, Integer branchId,
                                    Integer actorUserId) {
        if(reason==null || reason.isBlank() || reason.length()>500 || actorUserId==null) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("CLASS_CANCEL_REASON","Cancellation requires a reason and an authenticated actor.");
        }
        Prepared prepared = tx.execute(status -> prepare(classId, rootTenantId, branchId,reason.strip(),actorUserId));
        String why = prepared.reason();
        List<ClassCancelFailure> failures = new ArrayList<>();

        // Đơn chưa ngã ngũ trước: lớp đã ngừng nhận mới nên huỷ chúng không mời ai từ hàng chờ nữa.
        int ordersCancelled = 0;
        for (OpenOrder order : prepared.openOrders()) {
            try {
                if (order.status() == RegistrationStatus.PAID) {
                    registrationService.cancelAwaitingPayment(order.id(), order.partnerId(), why);
                } else {
                    registrationService.reject(order.id(), order.partnerId(), why);
                }
                ordersCancelled++;
            } catch (Exception ex) {
                if(!registrationRepository.existsByIdAndStatusIn(order.id(),OPEN)) continue;
                log.warn("Không huỷ được đơn {} khi huỷ lớp {}: {}", order.id(), classId, ex.getMessage());
                failures.add(new ClassCancelFailure(order.studentId(), "Order #" + order.id() + ": " + ex.getMessage()));
            }
        }

        Progress progress=tx.execute(status -> finish(classId,rootTenantId,branchId));
        log.info("Class cancellation awaiting choices: class={}, studentsPending={}, openOrders={}, sessions={}, failures={}",
                classId,progress.studentsPending(),ordersCancelled,prepared.sessionsCancelled(),failures.size());
        return new ClassCancelResult(classId, prepared.clazz().getClassName(), 0, 0, BigDecimal.ZERO,
                ordersCancelled, prepared.sessionsCancelled(), failures,progress.completed(),progress.studentsPending(),
                progress.openOrdersPending(),prepared.clazz().getCancellationStartedAt());
    }

    private static boolean notStarted(ClassSchedule s, LocalDateTime now) {
        if (s.getDate() == null) return false;
        if (s.getDate().isAfter(now.toLocalDate())) return true;
        if (s.getDate().isBefore(now.toLocalDate()) || s.getStartTime() == null) return false;
        return s.getDate().atTime(s.getStartTime()).isAfter(now);
    }

    /** Ngừng nhận mới + huỷ buổi sắp tới + liệt kê việc còn lại trong cùng transaction. Chưa đóng lớp ở bước này. */
    private Prepared prepare(Integer classId, Integer rootTenantId, Integer branchId,String reason,Integer actor) {
        ClassEntity clazz = lockedClass(classId, rootTenantId, branchId);
        if(clazz.isClosed() && clazz.getCancellationStartedAt()==null) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("CLASS_ALREADY_CLOSED",
                    "Reconcile a previously closed class separately before starting cancellation.");
        }
        boolean started=clazz.getCancellationStartedAt()==null;
        clazz.beginCancellation(reason,actor);
        classRepository.save(clazz);

        // A5-03: "bây giờ" theo giờ của trung tâm, không theo máy chủ; chỉ huỷ buổi CHƯA bắt đầu. Trước đây huỷ cả buổi
        // hôm nay (kể cả buổi đã dạy) và máy chủ UTC coi 6:30 sáng giờ VN là hôm qua → buổi đã dạy bị đổi thành CANCELLED,
        // giáo viên mất lương buổi đó. Buổi hôm nay không rõ giờ bắt đầu thì giữ nguyên (không đoán).
        LocalDateTime now = clock.now(clazz.getPartnerId());
        List<ClassSchedule> upcoming = scheduleRepository.findByClassId(classId).stream()
                .filter(s -> s.getStatus() != ScheduleStatus.CANCELLED && notStarted(s, now))
                .toList();
        upcoming.forEach(s -> s.setStatus(ScheduleStatus.CANCELLED));
        scheduleRepository.saveAll(upcoming);
        // TC-B-05: a centre-cancelled class gives every enrolled student a makeup right,
        // not just a refund/credit; the family can book another class of the same course.
        for (ClassSchedule s : upcoming) {
            try {
                makeupService.grantForCancelledSchedule(s);
            } catch (RuntimeException ex) {
                log.warn("Could not grant class-cancellation makeup for schedule {}: {}", s.getId(), ex.getMessage());
            }
        }

        List<OpenOrder> openOrders = registrationRepository.findOpenByClassId(classId).stream()
                .map(r -> new OpenOrder(r.getId(), r.getStudentId(), r.getPartnerId(), r.getStatus()))
                .toList();
        List<Integer> studentIds = studentClassRepository.findStudentIdsByClassIdAndStatusIn(classId,LIVE);
        if (started) for (var student:studentIds) notifier.toParentOf(student,rootTenantId,
                com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.CLASS_CANCELLED_TITLE,
                com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.CLASS_CANCELLED_BODY,clazz.getClassName(),reason);
        return new Prepared(clazz, upcoming.size(), openOrders,clazz.getCancellationReason());
    }

    public void finishIfSettled(Integer classId,Integer root) {
        tx.executeWithoutResult(status -> finish(classId,root,null));
    }

    private Progress finish(Integer classId,Integer root,Integer branch) {
        var clazz=lockedClass(classId,root,branch);
        // Count in SQL: entity snapshots retained by an HTTP persistence context may be stale after another caller finishes.
        long students=studentClassRepository.countByClassIdAndStatusIn(classId,LIVE);
        long orders=registrationRepository.countByClassIdAndStatusIn(classId,OPEN);
        if(students==0 && orders==0) {clazz.close();classRepository.save(clazz);}
        return new Progress(students==0 && orders==0,students,orders);
    }

    private ClassEntity lockedClass(Integer classId,Integer root,Integer branch) {
        var clazz=changeService.classInScope(classId,root,branch);
        entityManager.refresh(clazz,LockModeType.PESSIMISTIC_WRITE);
        return changeService.classInScope(classId,root,branch);
    }
}
