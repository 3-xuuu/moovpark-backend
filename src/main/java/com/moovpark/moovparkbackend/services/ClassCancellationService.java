package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.EnrollmentChangeResponses.ClassCancelFailure;
import com.moovpark.moovparkbackend.dto.response.EnrollmentChangeResponses.ClassCancelResult;
import com.moovpark.moovparkbackend.dto.response.EnrollmentChangeResponses.ExitResult;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.StudentClass;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Trung tâm huỷ lớp (docs/VONG_DOI_HOC_VIEN_PLAN.md §12.6): đóng lớp, huỷ các buổi sắp tới, dọn đơn chưa ngã ngũ, rồi cho
 * từng học viên rời lớp với tín dụng 100% phần chưa học ({@link EnrollmentExitService#exitForCenterCancellation}).
 *
 * <p>Cố ý KHÔNG {@code @Transactional}: mỗi học viên và mỗi đơn chạy trong transaction riêng, nên một người lỗi — thường là
 * trung tâm chưa bật ví điểm nên không tạo được tín dụng — chỉ làm người đó nằm lại trong danh sách {@code failures}, không
 * kéo cả lớp. Gọi lại sau khi sửa nguyên nhân sẽ chỉ xử lý những học viên còn đang học.</p>
 */
@Service
@Slf4j
public class ClassCancellationService {

    private final EnrollmentChangeService changeService;
    private final EnrollmentExitService exitService;
    private final RegistrationService registrationService;
    private final ClassRepository classRepository;
    private final ClassScheduleRepository scheduleRepository;
    private final StudentClassRepository studentClassRepository;
    private final RegistrationRequestRepository registrationRepository;
    private final TransactionTemplate tx;
    private final TenantClock clock;

    public ClassCancellationService(EnrollmentChangeService changeService, EnrollmentExitService exitService,
                                    RegistrationService registrationService, ClassRepository classRepository,
                                    ClassScheduleRepository scheduleRepository,
                                    StudentClassRepository studentClassRepository,
                                    RegistrationRequestRepository registrationRepository,
                                    PlatformTransactionManager transactionManager, TenantClock clock) {
        this.clock = clock;
        this.changeService = changeService;
        this.exitService = exitService;
        this.registrationService = registrationService;
        this.classRepository = classRepository;
        this.scheduleRepository = scheduleRepository;
        this.studentClassRepository = studentClassRepository;
        this.registrationRepository = registrationRepository;
        this.tx = new TransactionTemplate(transactionManager);
    }

    private record OpenOrder(Integer id, Integer studentId, Integer partnerId, RegistrationStatus status) {}

    private record Prepared(ClassEntity clazz, int sessionsCancelled, List<OpenOrder> openOrders, List<Integer> studentIds) {}

    public ClassCancelResult cancel(Integer classId, String reason, Integer rootTenantId, Integer branchId,
                                    Integer actorUserId) {
        String why = reason.strip();
        Prepared prepared = tx.execute(status -> prepare(classId, rootTenantId, branchId));
        List<ClassCancelFailure> failures = new ArrayList<>();

        // Đơn chưa ngã ngũ trước: lớp đã đóng nên huỷ chúng không mời ai từ hàng chờ nữa.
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
                log.warn("Không huỷ được đơn {} khi huỷ lớp {}: {}", order.id(), classId, ex.getMessage());
                failures.add(new ClassCancelFailure(order.studentId(), "Order #" + order.id() + ": " + ex.getMessage()));
            }
        }

        int exited = 0;
        int credited = 0;
        BigDecimal totalCredited = BigDecimal.ZERO;
        for (Integer studentId : prepared.studentIds()) {
            try {
                ExitResult result = exitService.exitForCenterCancellation(studentId, classId, rootTenantId, actorUserId, why);
                exited++;
                if (result.amountReturned().signum() > 0) {
                    credited++;
                    totalCredited = totalCredited.add(result.amountReturned());
                }
            } catch (Exception ex) {
                log.warn("Không xử lý được học viên {} khi huỷ lớp {}: {}", studentId, classId, ex.getMessage());
                failures.add(new ClassCancelFailure(studentId, ex.getMessage()));
            }
        }

        log.info("Class cancelled by center: class={}, exited={}, credited={} ({}), openOrders={}, sessions={}, failures={}",
                classId, exited, credited, totalCredited, ordersCancelled, prepared.sessionsCancelled(), failures.size());
        return new ClassCancelResult(classId, prepared.clazz().getClassName(), exited, credited, totalCredited,
                ordersCancelled, prepared.sessionsCancelled(), failures);
    }

    private static boolean notStarted(ClassSchedule s, LocalDateTime now) {
        if (s.getDate() == null) return false;
        if (s.getDate().isAfter(now.toLocalDate())) return true;
        if (s.getDate().isBefore(now.toLocalDate()) || s.getStartTime() == null) return false;
        return s.getDate().atTime(s.getStartTime()).isAfter(now);
    }

    /** Đóng lớp + huỷ buổi sắp tới + liệt kê việc còn lại, trong một transaction để lớp không đóng dở. */
    private Prepared prepare(Integer classId, Integer rootTenantId, Integer branchId) {
        ClassEntity clazz = changeService.classInScope(classId, rootTenantId, branchId);
        clazz.close();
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

        List<OpenOrder> openOrders = registrationRepository.findOpenByClassId(classId).stream()
                .map(r -> new OpenOrder(r.getId(), r.getStudentId(), r.getPartnerId(), r.getStatus()))
                .toList();
        List<Integer> studentIds = studentClassRepository.findByClassId(classId).stream()
                .filter(sc -> sc.getStatus() == EnrollmentStatus.ACTIVE || sc.getStatus() == EnrollmentStatus.FROZEN)
                .map(StudentClass::getStudentId)
                .toList();
        return new Prepared(clazz, upcoming.size(), openOrders, studentIds);
    }
}
