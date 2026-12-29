package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.AppClassResponses.ClassPlanPrice;
import com.moovpark.moovparkbackend.dto.response.AppClassResponses.OpenClass;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassTuitionPlan;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TuitionPlan;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassTuitionPlanRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.services.AppClassBrowseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Danh sách lớp đang mở cho phụ huynh tự chọn (docs/TUITION_PLAN.md Pha 3).
 *
 * <p><b>WHY service riêng thay vì thêm method vào ClassServiceImpl?</b> ClassService
 * phục vụ staff: đầy đủ mọi lớp trong quyền quản lý, kể cả lớp đã đóng, kèm dữ liệu
 * vận hành. Ở đây là màn bán hàng cho phụ huynh — phạm vi hẹp hơn hẳn (chỉ lớp mở,
 * chỉ trong tenant của chính con họ) và cần giá. Trộn hai mục đích vào một service
 * là đường ngắn nhất tới việc lộ nhầm lớp của trung tâm khác ra app.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AppClassBrowseServiceImpl implements AppClassBrowseService {

    private final StudentRepository studentRepository;
    private final ClassRepository classRepository;
    private final ClassTuitionPlanRepository classTuitionPlanRepository;
    private final StudentClassRepository studentClassRepository;
    private final RegistrationRequestRepository registrationRepository;
    private final com.moovpark.moovparkbackend.services.TenantClock clock;

    /**
     * <p><b>WHY lọc theo {@code student.rootTenantId} chứ không theo partner của phụ
     * huynh?</b> Học viên mới là thứ neo vào một cây tenant (xem
     * {@code RegistrationServiceImpl.registerClass} — nó chặn đúng bằng điều kiện này
     * lúc ghi). Lấy phạm vi ở đây khác với lúc ghi thì app sẽ hiện những lớp mà bấm
     * vào là bị server từ chối.</p>
     *
     * <p><b>WHY vẫn trả lớp đã đăng ký thay vì lọc bỏ?</b> Ẩn đi thì phụ huynh tìm
     * mãi không thấy lớp mình vừa đăng ký và tưởng thao tác trước bị mất. Trả kèm cờ
     * {@code alreadyApplied} để app hiện rõ "Đã đăng ký".</p>
     *
     * <p><b>WHY vẫn trả lớp đã kín chỗ?</b> Cùng lý do — biết lớp tồn tại nhưng hết
     * chỗ là thông tin hữu ích. Chặn thật nằm ở server lúc đăng ký.</p>
     */
    @Override
    @Transactional(readOnly = true)
    public List<OpenClass> listOpenClassesForStudent(Integer studentId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: #" + studentId));
        if (student.getRootTenantId() == null) {
            // Học viên chưa gắn cây tenant nào — không có lớp nào hợp lệ để hiện.
            return List.of();
        }

        List<ClassEntity> open = classRepository.findByPartnerId(student.getRootTenantId()).stream()
                .filter(c -> c.isAcceptingEnrollments())
                .toList();
        if (open.isEmpty()) {
            return List.of();
        }

        // Đơn đã bị từ chối / huỷ / hết hạn không phải "đã đăng ký": app phải cho đăng ký lại (khớp luật kiểm trùng ở
        // RegistrationServiceImpl — nếu không, app chặn nút còn backend thì cho).
        Map<Integer, RegistrationRequest> liveByClass = new HashMap<>();
        for (RegistrationRequest r : registrationRepository.findByStudentId(studentId)) {
            if (!com.moovpark.moovparkbackend.models.enums.RegistrationStatus.WITHOUT_SEAT.contains(r.getStatus())) {
                liveByClass.putIfAbsent(r.getClassId(), r);
            }
        }

        // TC-C-08: lớp đã qua ngày kết thúc không mời đăng ký nữa; lớp học viên đã có đơn thì vẫn hiện.
        java.time.LocalDate today = clock.today(student.getRootTenantId());
        List<ClassEntity> classes = open.stream()
                .filter(c -> c.getEndDate() == null || !c.getEndDate().isBefore(today)
                        || liveByClass.containsKey(c.getId()))
                .toList();
        if (classes.isEmpty()) {
            return List.of();
        }

        List<Integer> classIds = classes.stream().map(ClassEntity::getId).toList();

        // Đếm sĩ số 1 lần cho tất cả lớp — vòng lặp gọi countActiveByClassId từng lớp
        // là N+1 ngay trên màn đầu tiên phụ huynh mở.
        Map<Integer, Long> enrolledByClass = new HashMap<>();
        for (Object[] row : studentClassRepository.countActiveGroupedByClassIdIn(classIds)) {
            enrolledByClass.put((Integer) row[0], ((Number) row[1]).longValue());
        }

        // Chỗ đang giữ (đã duyệt chờ tiền + lời mời còn hạn) cũng tính vào "đầy", nếu không app báo còn chỗ trong khi
        // duyệt đơn sẽ bị chặn.
        LocalDateTime now = LocalDateTime.now();
        Map<Integer, Long> heldByClass = new HashMap<>();
        for (Object[] row : registrationRepository.countHeldGroupedByClassIdIn(classIds, now)) {
            heldByClass.put((Integer) row[0], ((Number) row[1]).longValue());
        }

        // Gói học phí của mọi lớp: 1 câu (trước: 1 câu mỗi lớp — docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.9).
        Map<Integer, List<ClassTuitionPlan>> plansByClass = classTuitionPlanRepository.findActiveByClassIdIn(classIds)
                .stream().collect(Collectors.groupingBy(ClassTuitionPlan::getClassId));

        return classes.stream()
                .map(c -> toOpenClass(c, plansByClass.getOrDefault(c.getId(), List.of()),
                        enrolledByClass.getOrDefault(c.getId(), 0L),
                        heldByClass.getOrDefault(c.getId(), 0L),
                        liveByClass.get(c.getId()), now))
                .toList();
    }

    /** Vị trí 1-based của đơn trong hàng chờ đã sắp theo thứ tự mời (đến trước ra trước); null nếu không còn trong hàng. */
    static Integer waitlistPosition(List<RegistrationRequest> queue, Integer registrationId) {
        for (int i = 0; i < queue.size(); i++) {
            if (java.util.Objects.equals(queue.get(i).getId(), registrationId)) return i + 1;
        }
        return null;
    }

    private OpenClass toOpenClass(ClassEntity c, List<ClassTuitionPlan> plans, long enrolled, long held,
                                  RegistrationRequest live, LocalDateTime now) {
        boolean full = c.getCapacity() != null && c.getCapacity() > 0 && enrolled + held >= c.getCapacity();
        return new OpenClass(
                c.getId(),
                c.getClassName(),
                c.getNote(),
                c.getTeacher() != null ? c.getTeacher().getFullName() : null,
                c.getNumberOfSessions(),
                c.getCapacity(),
                enrolled,
                full,
                live != null,
                resolvePlans(c, plans),
                live == null ? null : live.getId(),
                live == null ? null : live.getStatus().name(),
                live != null && live.hasLiveOffer(now) ? live.getWaitlistOfferExpiresAt() : null,
                live != null && live.isPaid() ? live.getHoldExpiresAt() : null,
                live != null && live.getStatus() == com.moovpark.moovparkbackend.models.enums.RegistrationStatus.WAITLISTED
                        && !live.hasLiveOffer(now)
                        ? waitlistPosition(registrationRepository.findQueuedByClassId(c.getId()), live.getId())
                        : null);
    }

    /**
     * Giá hiển thị phải khớp CHÍNH XÁC công thức lúc sinh khoản thu
     * ({@code TuitionChargeServiceImpl.generateForRegistration}): override của lớp
     * thắng, không thì {@code plan.resolveAmount(class.numberOfSessions)}. Lệch công
     * thức giữa hai chỗ là báo giá một đằng thu một nẻo.
     */
    private List<ClassPlanPrice> resolvePlans(ClassEntity c, List<ClassTuitionPlan> plans) {
        return plans.stream()
                .map(ctp -> toPlanPrice(ctp, c))
                .toList();
    }

    private ClassPlanPrice toPlanPrice(ClassTuitionPlan ctp, ClassEntity c) {
        TuitionPlan plan = ctp.getTuitionPlan();
        var amount = ctp.getPriceOverride() != null
                ? ctp.getPriceOverride()
                : plan.resolveAmount(c.getNumberOfSessions());
        return new ClassPlanPrice(
                plan.getId(),
                plan.getName(),
                plan.getChargeType() != null ? plan.getChargeType().name() : null,
                amount,
                plan.getCurrencyCode());
    }
}
