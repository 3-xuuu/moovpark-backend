package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.MakeupResponses.MakeupOption;
import com.moovpark.moovparkbackend.dto.response.MakeupResponses.MakeupRightDto;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.LeaveRequest;
import com.moovpark.moovparkbackend.models.MakeupRight;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.MakeupRightSource;
import com.moovpark.moovparkbackend.models.enums.MakeupRightStatus;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.MakeupRightRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Học bù (docs/VONG_DOI_HOC_VIEN_PLAN.md L2, §3.5, §4.3).
 *
 * <p>Quyền học bù sinh khi (1) nghỉ có phép và đơn xin nghỉ được gửi trước giờ học ít nhất {@code excused-notice-hours},
 * hoặc (2) trung tâm huỷ một buổi. Quyền có hạn dùng (hết khoá nếu lớp có ngày bế giảng, ngược lại {@code expiry-days} ngày
 * sau buổi nghỉ). Dùng quyền = đặt vào một buổi CÙNG KHOÁ của lớp khác còn chỗ; điểm danh có mặt ở buổi đó tiêu một buổi từ
 * thẻ của lớp gốc (sổ buổi học ghi theo lớp gốc). Học bù không tạo ghi danh ở lớp đến.</p>
 *
 * <p>Tham số theo code cho tới khi có chính sách học vụ theo trung tâm (H3). Đang bảo lưu thì chưa dừng đồng hồ hạn dùng.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MakeupService {

    private final MakeupRightRepository rightRepository;
    private final ClassScheduleRepository scheduleRepository;
    private final ClassRepository classRepository;
    private final StudentClassRepository studentClassRepository;
    private final StudentRepository studentRepository;
    private final PartnerRepository partnerRepository;
    private final SessionLedgerService sessionLedgerService;
    private final EnrollmentNotifier notifier;
    private final TenantClock clock;
    private final AcademicPolicyService academicPolicies;
    private final ClassOccupancyService classOccupancy;
    private final EnrollmentTerms enrollmentTerms;

    @Value("${app.makeup.enabled:true}")
    private boolean enabled;

    /** Phải gửi đơn xin nghỉ trước giờ học ngần này giờ thì nghỉ có phép mới sinh quyền học bù. */
    @Value("${app.makeup.excused-notice-hours:24}")
    private int excusedNoticeHours;

    /** Hạn dùng khi lớp không có ngày bế giảng: ngần này ngày sau buổi nghỉ. */
    @Value("${app.makeup.expiry-days:30}")
    private int expiryDays;

    /** Số quyền học bù do nghỉ có phép tối đa mỗi ghi danh (buổi trung tâm huỷ không tính). */
    @Value("${app.makeup.max-per-enrollment:2}")
    private int maxPerEnrollment;

    // ───────────────────────────── sinh quyền ─────────────────────────────

    /** Đơn xin nghỉ vừa được duyệt: sinh quyền nếu báo trước đủ hạn. */
    @Transactional
    public Optional<MakeupRight> grantForExcusedLeave(LeaveRequest leave) {
        if (leave == null) return Optional.empty();
        ClassSchedule schedule = scheduleRepository.findById(leave.getClassScheduleId()).orElse(null);
        if (schedule == null || schedule.getClassId() == null) return Optional.empty();
        ClassEntity clazz = classRepository.findById(schedule.getClassId()).orElse(null);
        if (clazz == null) return Optional.empty();
        MakeupPolicy policy = policyFor(clazz, leave.getStudentId());
        if (!policy.enabled()) return Optional.empty();
        // createdAt do máy chủ ghi (UTC); giờ học là giờ treo tường của trung tâm → đổi cùng một hệ trước khi so.
        Integer node = schedule.getPartnerId();
        LocalDateTime requestedAt = leave.effectiveSubmittedAt() != null ? clock.toLocal(node, leave.effectiveSubmittedAt()) : clock.now(node);
        if (requestedAt.plusHours(policy.noticeHours()).isAfter(startOf(schedule))) {
            log.info("Makeup: leave {} sent too late (needs {}h notice)", leave.getId(), policy.noticeHours());
            return Optional.empty();
        }
        if (policy.maxPerEnrollment() > 0
                && rightRepository.countExcusedGrants(leave.getStudentId(), schedule.getClassId()) >= policy.maxPerEnrollment()) {
            return Optional.empty();
        }
        return grant(leave.getStudentId(), schedule, clazz, policy.expiryDays(), MakeupRightSource.EXCUSED_ABSENCE);
    }

    /**
     * Học vụ cấp tay quyền học bù cho một buổi nghỉ (UAT 5.2.4): dùng khi đơn gửi sát buổi
     * nhưng trung tâm vẫn đồng ý cho học bù. Vẫn tuân thủ hạn dùng + số quyền tối đa của policy.
     */
    @Transactional
    public MakeupRightDto grantManual(Integer studentId, Integer scheduleId, Integer rootTenantId, Integer branchId) {
        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Session not found."));
        ClassEntity clazz = classRepository.findById(schedule.getClassId())
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        Integer root = partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
        if (!rootTenantId.equals(root) || (branchId != null && !branchId.equals(clazz.getPartnerId()))) {
            throw new ResourceNotFoundException("Session not found.");
        }
        MakeupPolicy policy = policyFor(clazz, studentId);
        if (!policy.enabled()) {
            throw new BusinessException("MAKEUP_DISABLED", "Make-up is disabled for this center.");
        }
        Optional<MakeupRight> granted = grant(studentId, schedule, clazz, policy.expiryDays(), MakeupRightSource.MANUAL);
        if (granted.isPresent()) return toDto(granted.get());
        return rightRepository.findByStudentIdOrderByExpiresOnAscIdAsc(studentId).stream()
                .filter(r -> scheduleId.equals(r.getSourceScheduleId()))
                .findFirst().map(this::toDto)
                .orElseThrow(() -> new BusinessException("MAKEUP_NOT_GRANTED", "Could not grant a make-up right for this student."));
    }

    /**
     * Trung tâm huỷ một buổi: mọi học viên đang học của lớp nhận một quyền (không giới hạn số lần, lỗi không phải của học viên).
     *
     * @return số quyền đã cấp
     */
    @Transactional
    public int grantForCancelledSchedule(ClassSchedule schedule) {
        if (schedule == null || schedule.getClassId() == null) return 0;
        ClassEntity clazz = classRepository.findById(schedule.getClassId()).orElse(null);
        if (clazz == null) return 0;
        int granted = 0;
        for (StudentClass sc : studentClassRepository.findByClassId(schedule.getClassId())) {
            if (sc.getStatus() != EnrollmentStatus.ACTIVE) continue;
            // C3: mỗi học viên theo điều khoản lúc đăng ký của chính mình.
            MakeupPolicy policy = policyFor(clazz, sc.getStudentId());
            if (policy.enabled()
                    && grant(sc.getStudentId(), schedule, clazz, policy.expiryDays(), MakeupRightSource.CENTER_CANCELLED).isPresent()) {
                granted++;
            }
        }
        return granted;
    }

    private Optional<MakeupRight> grant(Integer studentId, ClassSchedule schedule, ClassEntity clazz,
                                        int policyExpiryDays, MakeupRightSource source) {
        StudentClass enrollment = studentClassRepository.findByStudentIdAndClassId(studentId, schedule.getClassId()).orElse(null);
        if (enrollment == null || enrollment.getStatus() != EnrollmentStatus.ACTIVE) return Optional.empty();
        if (rightRepository.existsByStudentIdAndSourceScheduleId(studentId, schedule.getId())) return Optional.empty();
        LocalDate date = schedule.getDate();
        // A4-05/Q11: hạn = ngày muộn hơn giữa ngày bế giảng và ngày nghỉ + N ngày. Trước đây nghỉ sát cuối khoá chỉ còn 1–2 ngày.
        LocalDate byPolicy = date.plusDays(policyExpiryDays);
        LocalDate expiresOn = clazz.getEndDate() != null && clazz.getEndDate().isAfter(byPolicy)
                ? clazz.getEndDate() : byPolicy;
        MakeupRight right = rightRepository.save(MakeupRight.builder()
                .studentId(studentId).homeClassId(clazz.getId()).partnerId(clazz.getPartnerId())
                .source(source).sourceScheduleId(schedule.getId()).expiresOn(expiresOn).build());
        notifier.toParentOf(studentId, rootOf(clazz), ParentNotificationI18n.Key.MAKEUP_GRANTED_TITLE,
                ParentNotificationI18n.Key.MAKEUP_GRANTED_BODY, clazz.getClassName(), date.toString(), expiresOn.toString());
        log.info("Makeup right granted: id={}, student={}, class={}, source={}, expires={}",
                right.getId(), studentId, clazz.getId(), source, expiresOn);
        return Optional.of(right);
    }

    // ───────────────────────────── đọc ─────────────────────────────

    /** Quyền của một học viên cho nhân viên: học viên phải thuộc trung tâm của caller; chi nhánh chỉ thấy quyền của lớp mình. */
    @Transactional(readOnly = true)
    public List<MakeupRightDto> rightsOf(Integer studentId, Integer rootTenantId, Integer branchId) {
        boolean inTenant = studentRepository.findById(studentId)
                .map(s -> rootTenantId.equals(s.getRootTenantId())).orElse(false);
        if (!inTenant) throw new ResourceNotFoundException("Student not found.");
        return rightRepository.findByStudentIdOrderByExpiresOnAscIdAsc(studentId).stream()
                .filter(r -> branchId == null || branchId.equals(r.getPartnerId()))
                .map(this::toDto).toList();
    }

    /** Quyền của một học viên cho phụ huynh — caller PHẢI đã kiểm học viên là con của phụ huynh. */
    @Transactional(readOnly = true)
    public List<MakeupRightDto> rightsOf(Integer studentId) {
        return rightRepository.findByStudentIdOrderByExpiresOnAscIdAsc(studentId).stream().map(this::toDto).toList();
    }

    /** Quyền thuộc trung tâm của caller (và chi nhánh nếu có); 404 nếu không để không lộ quyền của nơi khác. */
    @Transactional(readOnly = true)
    public MakeupRight rightInScope(Integer rightId, Integer rootTenantId, Integer branchId) {
        MakeupRight right = rightRepository.findById(rightId)
                .orElseThrow(() -> new ResourceNotFoundException("Makeup right not found."));
        Integer root = partnerRepository.findById(right.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
        if (!rootTenantId.equals(root) || (branchId != null && !branchId.equals(right.getPartnerId()))) {
            throw new ResourceNotFoundException("Makeup right not found.");
        }
        return right;
    }

    /** Quyền của con của phụ huynh; 404 nếu không phải. */
    @Transactional(readOnly = true)
    public MakeupRight rightOfParent(Integer rightId, Integer parentId) {
        MakeupRight right = rightRepository.findById(rightId)
                .orElseThrow(() -> new ResourceNotFoundException("Makeup right not found."));
        boolean mine = studentRepository.findById(right.getStudentId())
                .map(s -> parentId.equals(s.getParentId())).orElse(false);
        if (!mine) throw new ResourceNotFoundException("Makeup right not found.");
        return right;
    }

    /** Các buổi có thể đặt cho một quyền còn chưa đặt. */
    @Transactional(readOnly = true)
    public List<MakeupOption> options(Integer rightId) {
        MakeupRight right = rightRepository.findById(rightId)
                .orElseThrow(() -> new ResourceNotFoundException("Makeup right not found."));
        assertCanBook(right);
        ClassEntity home = classRepository.findById(right.getHomeClassId())
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        if (home.getCourseId() == null) {
            throw new BusinessException("MAKEUP_NO_COURSE",
                    "This class is not linked to a course, so there is no matching class to make up in.");
        }
        List<MakeupOption> options = new ArrayList<>();
        LocalDate today = clock.today(home.getPartnerId());
        LocalDateTime now = clock.now(home.getPartnerId());
        for (ClassSchedule s : scheduleRepository.findMakeupCandidates(
                home.getCourseId(), home.getId(), today, right.getExpiresOn())) {
            Integer seatsLeft = bookableSeats(s, right.getStudentId());
            if (seatsLeft != null && seatsLeft <= 0) continue;
            if (!startOf(s).isAfter(now)) continue;
            options.add(new MakeupOption(s.getId(), s.getClassId(), s.getClassEntity().getClassName(), s.getDate(),
                    s.getStartTime(), s.getEndTime(), seatsLeft == null || seatsLeft == Integer.MAX_VALUE ? null : seatsLeft));
        }
        return options;
    }

    // ───────────────────────────── đặt / huỷ đặt ─────────────────────────────

    /** @param notifyParent true khi nhân viên đặt hộ (phụ huynh tự đặt thì không cần báo lại) */
    @Transactional
    public MakeupRightDto book(Integer rightId, Integer scheduleId, boolean notifyParent) {
        MakeupRight right = rightRepository.findByIdForUpdate(rightId)
                .orElseThrow(() -> new ResourceNotFoundException("Makeup right not found."));
        assertCanBook(right);
        ClassEntity home = classRepository.findById(right.getHomeClassId())
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        ClassSchedule target = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        ClassEntity targetClass = classRepository.findByIdForUpdate(target.getClassId())
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));

        if (home.getCourseId() == null || !home.getCourseId().equals(targetClass.getCourseId())
                || targetClass.getId().equals(home.getId())) {
            throw new BusinessException("MAKEUP_WRONG_CLASS", "A makeup session must be in another class of the same course.");
        }
        if (!targetClass.isAcceptingEnrollments()
                || (target.getStatus() != null && target.getStatus() != ScheduleStatus.SCHEDULED)) {
            throw new BusinessException("MAKEUP_SESSION_UNAVAILABLE", "This session is not open for makeup.");
        }
        if (target.getDate().isAfter(right.getExpiresOn()) || !startOf(target).isAfter(clock.now(targetClass.getPartnerId()))) {
            throw new BusinessException("MAKEUP_OUT_OF_WINDOW",
                    "The session must be in the future and no later than " + right.getExpiresOn() + ".");
        }
        Integer seatsLeft = bookableSeats(target, right.getStudentId());
        if (seatsLeft != null && seatsLeft <= 0) {
            throw new BusinessException("CLASS_FULL", "This session has no free seat.");
        }
        right.book(target.getId());
        rightRepository.save(right);
        if (notifyParent) {
            notifier.toParentOf(right.getStudentId(), rootOf(home), ParentNotificationI18n.Key.MAKEUP_BOOKED_TITLE,
                    ParentNotificationI18n.Key.MAKEUP_BOOKED_BODY, targetClass.getClassName(), target.getDate().toString(),
                    target.getStartTime() == null ? "" : target.getStartTime().toString());
        }
        log.info("Makeup booked: right={}, student={}, schedule={}", right.getId(), right.getStudentId(), target.getId());
        return toDto(right);
    }

    /** Bỏ đặt khi buổi chưa bắt đầu: quyền quay lại còn dùng được (nếu chưa hết hạn). */
    @Transactional
    public MakeupRightDto cancelBooking(Integer rightId) {
        MakeupRight right = rightRepository.findByIdForUpdate(rightId)
                .orElseThrow(() -> new ResourceNotFoundException("Makeup right not found."));
        if (right.getStatus() != MakeupRightStatus.BOOKED) {
            throw new BusinessException("MAKEUP_NOT_BOOKED", "This makeup right has no booking to cancel.");
        }
        ClassSchedule target = scheduleRepository.findById(right.getBookedScheduleId()).orElse(null);
        if (target != null && !startOf(target).isAfter(clock.now(right.getPartnerId()))) {
            throw new BusinessException("MAKEUP_ALREADY_STARTED", "The session has already started.");
        }
        right.releaseBooking();
        rightRepository.save(right);
        return toDto(right);
    }

    private void assertCanBook(MakeupRight right) {
        if (right.getStatus() != MakeupRightStatus.AVAILABLE) {
            throw new BusinessException("MAKEUP_NOT_AVAILABLE", "This makeup right is " + right.getStatus() + ".");
        }
        if (right.getExpiresOn().isBefore(clock.today(right.getPartnerId()))) {
            throw new BusinessException("MAKEUP_EXPIRED", "This makeup right expired on " + right.getExpiresOn() + ".");
        }
        StudentClass home = studentClassRepository.findByStudentIdAndClassId(right.getStudentId(), right.getHomeClassId()).orElse(null);
        if (home == null || home.getStatus() != EnrollmentStatus.ACTIVE) {
            throw new BusinessException("MAKEUP_NOT_ENROLLED", "The student is not currently studying in the home class.");
        }
        if (sessionLedgerService.balanceOfEnrollment(right.getStudentId(), right.getHomeClassId()) <= 0) {
            throw new BusinessException("MAKEUP_NO_SESSIONS_LEFT", "The student has no sessions left to attend a makeup class.");
        }
    }

    /**
     * Chỗ còn lại của buổi cho học viên học bù: sĩ số − học viên đang học − học bù đã đặt. null = lớp không giới hạn.
     * Học viên đã học ở lớp đó thì không có chỗ (không cần học bù ở chính lớp mình).
     */
    private Integer bookableSeats(ClassSchedule schedule, Integer studentId) {
        ClassEntity clazz = schedule.getClassEntity() != null ? schedule.getClassEntity()
                : classRepository.findById(schedule.getClassId()).orElse(null);
        if (clazz == null) return 0;
        if (studentClassRepository.findByStudentIdAndClassId(studentId, clazz.getId())
                .map(e -> e.getStatus() == EnrollmentStatus.ACTIVE).orElse(false)) {
            return 0;
        }
        // C1/A1-06: cùng công thức với học thử — chỗ cố định (kể cả đơn giữ chỗ, lời mời, đề nghị tái tục) + học bù + học thử của buổi.
        Integer left = classOccupancy.sessionSeatsLeft(schedule, clazz, trialCountsCapacity(clazz));
        return left == null ? Integer.MAX_VALUE : left;
    }

    // ───────────────────────────── điểm danh ─────────────────────────────

    /** Quyền đã đặt vào đúng buổi này của học viên này (chờ đến hoặc đã đi). */
    @Transactional(readOnly = true)
    public Optional<MakeupRight> findBooking(Integer studentId, Integer scheduleId) {
        return rightRepository.findBooking(studentId, scheduleId);
    }

    /** Học viên học bù đã đặt vào buổi, dùng để ghép vào roster điểm danh giáo viên. */
    @Transactional(readOnly = true)
    public List<Integer> bookedStudentIds(Integer scheduleId) {
        return rightRepository.findBookedForSchedule(scheduleId).stream().map(MakeupRight::getStudentId).distinct().toList();
    }

    /** Điểm danh học bù: có mặt / đi muộn → đã dùng; sửa thành không đến → quay lại đã đặt. */
    @Transactional
    public void syncAttendance(MakeupRight right, boolean attended) {
        if (attended && right.getStatus() != MakeupRightStatus.USED) {
            right.markUsed();
            rightRepository.save(right);
        } else if (!attended && right.getStatus() == MakeupRightStatus.USED) {
            right.markBookedAgain();
            rightRepository.save(right);
        }
    }

    // ───────────────────────────── dọn dẹp ─────────────────────────────

    /**
     * Bảo lưu xong (A4-05/Q11): dừng đồng hồ hạn học bù trong thời gian bảo lưu, tức dời hạn các quyền chưa đặt thêm đúng số
     * ngày đã bảo lưu. Tắt bằng chính sách {@code makeup.pauseOnFreeze=false}.
     *
     * @return số quyền được dời hạn
     */
    @Transactional
    public int extendForFreeze(Integer studentId, Integer classId, LocalDate frozenFrom, LocalDate resumedOn) {
        if (frozenFrom == null || resumedOn == null || !resumedOn.isAfter(frozenFrom)) return 0;
        ClassEntity home = classRepository.findById(classId).orElse(null);
        if (home == null) return 0;
        Integer rootId = rootOf(home);
        Integer branchId = rootId != null && rootId.equals(home.getPartnerId()) ? null : home.getPartnerId();
        if (!academicPolicies.boolValue(rootId, branchId, home.getCourseId(), "makeup", "pauseOnFreeze", true)) return 0;
        long days = java.time.temporal.ChronoUnit.DAYS.between(frozenFrom, resumedOn);
        int extended = 0;
        for (MakeupRight right : rightRepository.findLiveByEnrollment(studentId, classId)) {
            if (right.getStatus() != MakeupRightStatus.AVAILABLE) continue;
            right.setExpiresOn(right.getExpiresOn().plusDays(days));
            right.setExpiryRemindedAt(null);
            rightRepository.save(right);
            extended++;
        }
        return extended;
    }

    /** Học viên rời lớp gốc (nghỉ / chuyển lớp): các quyền còn sống không còn nghĩa. */
    @Transactional
    public int cancelLiveRights(Integer studentId, Integer classId) {
        List<MakeupRight> live = rightRepository.findLiveByEnrollment(studentId, classId);
        live.forEach(r -> { r.setStatus(MakeupRightStatus.CANCELLED); r.setBookedScheduleId(null); });
        rightRepository.saveAll(live);
        return live.size();
    }

    /** Job hằng ngày gọi từng quyền, mỗi quyền một transaction. @return true nếu đã hết hạn */
    @Transactional
    public boolean expire(Integer rightId) {
        MakeupRight right = rightRepository.findByIdForUpdate(rightId).orElse(null);
        // Ngày hết hạn là ngày của trung tâm (trung tâm ở múi giờ âm không bị hết hạn trước nửa đêm ngày cuối).
        if (right == null || !right.isLive() || !right.getExpiresOn().isBefore(clock.today(right.getPartnerId()))) return false;
        right.setStatus(MakeupRightStatus.EXPIRED);
        rightRepository.save(right);
        return true;
    }

    /**
     * Quyền chưa đặt mà sắp hết hạn: báo phụ huynh đúng một lần ({@code expiry_reminded_at}). Quyền đã đặt buổi thì không cần nhắc.
     *
     * @return true nếu đã gửi nhắc
     */
    @Transactional
    public boolean remindExpiring(Integer rightId) {
        MakeupRight right = rightRepository.findByIdForUpdate(rightId).orElse(null);
        if (right == null || right.getStatus() != MakeupRightStatus.AVAILABLE || right.getExpiryRemindedAt() != null) return false;
        ClassEntity home = classRepository.findById(right.getHomeClassId()).orElse(null);
        if (home == null) return false;
        notifier.toParentOf(right.getStudentId(), rootOf(home), ParentNotificationI18n.Key.MAKEUP_EXPIRING_TITLE,
                ParentNotificationI18n.Key.MAKEUP_EXPIRING_BODY, home.getClassName(), right.getExpiresOn().toString());
        right.setExpiryRemindedAt(LocalDateTime.now());
        rightRepository.save(right);
        return true;
    }

    // ───────────────────────────── helpers ─────────────────────────────

    private static LocalDateTime startOf(ClassSchedule schedule) {
        return LocalDateTime.of(schedule.getDate(), schedule.getStartTime() == null ? LocalTime.MIDNIGHT : schedule.getStartTime());
    }

    /** Học thử có tính vào sĩ số của buổi không (cùng chính sách với {@code TrialService}). */
    private boolean trialCountsCapacity(ClassEntity clazz) {
        Integer rootId = rootOf(clazz);
        Integer branchId = rootId != null && rootId.equals(clazz.getPartnerId()) ? null : clazz.getPartnerId();
        return academicPolicies.boolValue(rootId, branchId, clazz.getCourseId(), "admissions", "trialCountsCapacity", true);
    }

    private Integer rootOf(ClassEntity clazz) {
        return partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
    }

    private MakeupPolicy policyFor(ClassEntity clazz, Integer studentId) {
        Integer rootId = rootOf(clazz);
        Integer branchId = rootId != null && rootId.equals(clazz.getPartnerId()) ? null : clazz.getPartnerId();
        var terms = enrollmentTerms.of(studentId, clazz.getId(), rootId, branchId, clazz.getCourseId());
        return new MakeupPolicy(
                terms.boolValue("makeup", "enabled", enabled),
                terms.intValue("makeup", "noticeHours", excusedNoticeHours),
                terms.intValue("makeup", "expiryDays", expiryDays),
                terms.intValue("makeup", "maxPerTerm", maxPerEnrollment));
    }

    private record MakeupPolicy(boolean enabled, int noticeHours, int expiryDays, int maxPerEnrollment) {}

    private MakeupRightDto toDto(MakeupRight r) {
        ClassEntity home = classRepository.findById(r.getHomeClassId()).orElse(null);
        ClassSchedule source = scheduleRepository.findById(r.getSourceScheduleId()).orElse(null);
        ClassSchedule booked = r.getBookedScheduleId() == null ? null : scheduleRepository.findById(r.getBookedScheduleId()).orElse(null);
        String bookedClass = booked == null || booked.getClassId() == null ? null
                : classRepository.findById(booked.getClassId()).map(ClassEntity::getClassName).orElse(null);
        return new MakeupRightDto(r.getId(), r.getStudentId(), r.getHomeClassId(), home == null ? null : home.getClassName(),
                r.getSource(), r.getSourceScheduleId(), source == null ? null : source.getDate(), r.getExpiresOn(),
                r.getStatus(), r.getBookedScheduleId(), booked == null ? null : booked.getDate(),
                booked == null ? null : booked.getStartTime(), bookedClass);
    }
}
