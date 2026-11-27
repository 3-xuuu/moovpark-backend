package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.CheckIn;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.AttendanceCorrection;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.LeaveRequest;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.dto.response.AttendanceResponse;
import com.moovpark.moovparkbackend.dto.response.LeaveRequestResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.enums.AttendanceSource;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.models.enums.LeaveReasonType;
import com.moovpark.moovparkbackend.models.enums.LeaveRequestStatus;
import com.moovpark.moovparkbackend.repositories.AcademicPeriodRepository;
import com.moovpark.moovparkbackend.repositories.AttendanceCorrectionRepository;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
import com.moovpark.moovparkbackend.repositories.ClassPeriodRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.CheckInRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.LeaveRequestRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.services.AcademicPolicyService;
import com.moovpark.moovparkbackend.services.AttendanceService;
import com.moovpark.moovparkbackend.services.TenantClock;
import com.moovpark.moovparkbackend.services.FileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * AttendanceService — nghiệp vụ điểm danh và đơn nghỉ phép.
 *
 * Tổng hợp từ KidsmoovController:
 *   - SubmitAttendance() — Teacher điểm danh học sinh
 *   - SubmitLeaveRequest() — Parent gửi đơn nghỉ
 *   - ApproveLeaveRequest() — Teacher duyệt đơn nghỉ
 *   - GetAttendanceBySchedule()
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AttendanceServiceImpl implements AttendanceService {

    /** Giáo viên được check-in sớm tối đa ngần này phút trước giờ bắt đầu (khớp app: 30 phút). */
    @org.springframework.beans.factory.annotation.Value("${app.attendance.teacher-checkin-early-minutes:30}")
    private int checkInEarlyMinutes = 30;

    /** Nút check-out mở ngần này phút trước giờ kết thúc buổi. */
    @org.springframework.beans.factory.annotation.Value("${app.attendance.teacher-checkout-early-minutes:10}")
    private int checkOutEarlyMinutes = 10;

    /** Quá giờ kết thúc ngần này phút thì không check-out được nữa (học vụ xem ở tab Theo giáo viên). */
    @org.springframework.beans.factory.annotation.Value("${app.attendance.teacher-checkout-late-minutes:120}")
    private int checkOutLateMinutes = 120;

    private final AttendanceRepository attendanceRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final CheckInRepository checkInRepository;
    private final ClassScheduleRepository scheduleRepository;
    private final StudentRepository studentRepository;
    private final StudentClassRepository studentClassRepository;
    private final FileService fileService;
    private final com.moovpark.moovparkbackend.services.SessionLedgerService sessionLedgerService;
    private final com.moovpark.moovparkbackend.services.MakeupService makeupService;
    private final TenantClock clock;
    private final AcademicPolicyService academicPolicies;
    private final PartnerRepository partnerRepository;
    private final ClassRepository classRepository;
    private final ClassPeriodRepository classPeriodRepository;
    private final AcademicPeriodRepository academicPeriodRepository;
    private final AttendanceCorrectionRepository correctionRepository;
    private final com.moovpark.moovparkbackend.services.GuardianAccessService guardianAccess;
    private final com.moovpark.moovparkbackend.services.NotificationService notificationService;
    private final com.moovpark.moovparkbackend.services.TenantLanguageService tenantLanguageService;
    private final com.moovpark.moovparkbackend.repositories.ParentRepository parentRepository;
    private final com.moovpark.moovparkbackend.repositories.TeacherRepository teacherRepository;

    /** Q10: giáo viên sửa điểm danh tự do trong ngần này giờ kể từ giờ bắt đầu buổi; 0 = không giới hạn. */
    static final int DEFAULT_EDIT_WINDOW_HOURS = 48;
    /** Q8: đơn nghỉ báo trước ngần này giờ thì tự duyệt; 0 = tắt tự duyệt. */
    static final int DEFAULT_AUTO_APPROVE_NOTICE_HOURS = 24;

    /**
     * Teacher điểm danh — KidsmoovController.SubmitAttendance().
     *
     * Business rules:
     *  1. Kiểm tra buổi học tồn tại
     *  2. Teacher checkin trước (CheckIn record)
     *  3. Không được điểm danh 2 lần cho cùng 1 học sinh trong 1 buổi
     *  4. Cập nhật hoặc tạo mới Attendance
     */
    @Transactional
    public int recordAttendanceBatch(Integer teacherId,
            java.util.List<com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.AttendanceRequest> records) {
        // WHY kiểm tra theo từng BUỔI một lần thay vì gọi recordAttendance cho mỗi dòng (TC-I-06):
        //   assertSessionOpen tra kỳ học, khoá kỳ và chính sách học vụ — chỉ phụ thuộc vào buổi học, không phụ thuộc
        //   học viên. Lô 200 học viên từng lặp lại các truy vấn đó 200 lần (~41 ms/dòng, 8 s/lô) trong MỘT transaction
        //   giữ 1 kết nối, làm cạn pool khi có nhiều lô song song. Kiểm một lần khi gặp buổi lần đầu giữ nguyên hành vi:
        //   lỗi buổi vẫn ném ở dòng đầu tiên của buổi đó, và cả lô vẫn là một transaction (lỗi thì không dòng nào được ghi).
        java.util.Map<Integer, ClassSchedule> checked = new java.util.HashMap<>();
        for (var r : records) {
            ClassSchedule schedule = checked.get(r.scheduleId());
            if (schedule == null) {
                schedule = scheduleRepository.findById(r.scheduleId())
                        .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
                assertAssignedTeacher(schedule, teacherId);
                assertSessionOpen(schedule, false);
                checked.put(r.scheduleId(), schedule);
            }
            writeAttendance(schedule, r.studentId(), r.status(), r.note());
        }
        return records.size();
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Map<Integer, java.util.List<Integer>> missingRoster(
            java.util.List<com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.AttendanceRequest> records) {
        java.util.Map<Integer, java.util.Set<Integer>> submitted = new java.util.LinkedHashMap<>();
        for (var r : records) {
            submitted.computeIfAbsent(r.scheduleId(), k -> new java.util.HashSet<>()).add(r.studentId());
        }
        java.util.Map<Integer, java.util.List<Integer>> missing = new java.util.LinkedHashMap<>();
        for (var entry : submitted.entrySet()) {
            ClassSchedule schedule = scheduleRepository.findById(entry.getKey()).orElse(null);
            if (schedule == null || schedule.getClassId() == null) continue;
            java.util.List<Integer> absentFromBatch = studentClassRepository
                    .findStudentIdsByClassIdAndStatusIn(schedule.getClassId(),
                            java.util.List.of(com.moovpark.moovparkbackend.models.enums.EnrollmentStatus.ACTIVE))
                    .stream().filter(id -> !entry.getValue().contains(id)).sorted().toList();
            if (!absentFromBatch.isEmpty()) missing.put(entry.getKey(), absentFromBatch);
        }
        return missing;
    }

    /**
     * TC-H-02: academic staff enter attendance from the admin web. Same write path as a
     * teacher, but the scope check is the branch/root, not the assigned teacher.
     */
    @Transactional(readOnly = true)
    public java.util.List<Attendance> getByScheduleForStaff(Integer rootId, Integer branchId, Integer scheduleId) {
        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        assertScheduleInScope(schedule, rootId, branchId);
        return attendanceRepository.findWithDetailsByClassScheduleId(scheduleId);
    }

    @Transactional
    public int recordAttendanceByStaff(Integer rootId, Integer branchId, Integer scheduleId,
                                       java.util.List<com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.AttendanceRequest> records) {
        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        assertScheduleInScope(schedule, rootId, branchId);
        assertSessionOpen(schedule, true);
        for (var r : records) {
            if (!scheduleId.equals(r.scheduleId())) {
                throw new BusinessException("ATTENDANCE_SCHEDULE_MISMATCH",
                        "Every row must belong to schedule " + scheduleId + ".");
            }
            writeAttendance(schedule, r.studentId(), r.status(), r.note());
        }
        return records.size();
    }

    @Transactional
    public Attendance recordAttendance(Integer scheduleId, Integer studentId, Integer teacherId,
                                       String status, String note) {

        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        assertAssignedTeacher(schedule, teacherId);
        assertSessionOpen(schedule, false);
        return writeAttendance(schedule, studentId, status, note);
    }

    /**
     * Học vụ / chủ sửa điểm danh ngoài cửa sổ sửa tự do của giáo viên (A4-04/Q10). Bắt buộc có lý do và để lại nhật ký;
     * buổi đã huỷ, buổi chưa diễn ra và kỳ học bạ đã khoá vẫn bị chặn như với giáo viên.
     *
     * @param rootId   gốc cây trung tâm của người gọi
     * @param branchId chi nhánh của người gọi; null = cả cây
     */
    @Transactional
    public Attendance correctAttendance(Integer rootId, Integer branchId, Integer scheduleId, Integer studentId,
                                        String status, String note, String reason, Integer actorUserId) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessException("ATTENDANCE_REASON_REQUIRED", "A reason is required to correct attendance.");
        }
        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        assertScheduleInScope(schedule, rootId, branchId);
        assertSessionOpen(schedule, true);
        String before = attendanceRepository.findByClassScheduleIdAndStudentId(scheduleId, studentId)
                .map(a -> a.getStatus() == null ? null : a.getStatus().name()).orElse(null);
        Attendance saved = writeAttendance(schedule, studentId, status, note);
        correctionRepository.save(AttendanceCorrection.builder()
                .classScheduleId(scheduleId).studentId(studentId)
                .oldStatus(before).newStatus(saved.getStatus().name())
                .reason(reason.trim().length() > 500 ? reason.trim().substring(0, 500) : reason.trim())
                .correctedByUserId(actorUserId).build());
        return saved;
    }

    private Attendance writeAttendance(ClassSchedule schedule, Integer studentId, String status, String note) {
        Integer scheduleId = schedule.getId();
        // Học viên lớp khác đã đặt học bù vào buổi này được điểm danh dù không có ghi danh ở lớp này.
        var makeup = makeupService.findBooking(studentId, scheduleId).orElse(null);
        if (makeup == null) {
            assertStudentEnrolled(schedule, studentId);
        }

        // Kiểm tra có đơn nghỉ phép được duyệt không → tự động set status EXCUSED
        Optional<LeaveRequest> leave = leaveRequestRepository
                .findByClassScheduleIdAndStudentId(scheduleId, studentId);

        AttendanceStatus finalStatus = parseStatus(status);

        // WHY chỉ đổi khi giáo viên chấm vắng (A4-02): bé có đơn nghỉ mà vẫn đến lớp thì PRESENT/LATE giữ nguyên.
        //   Đơn đang chờ → LEAVE_REQUESTED để buổi không "mất dòng điểm danh"; khi đơn bị từ chối
        //   rejectLeaveRequest đổi dòng này thành ABSENT theo chính sách vắng.
        if (leave.filter(lr -> lr.getStatus() == LeaveRequestStatus.APPROVED).isPresent()
                && finalStatus != AttendanceStatus.PRESENT) {
            finalStatus = AttendanceStatus.LEAVE_APPROVED;
        } else if (finalStatus == AttendanceStatus.ABSENT
                && leave.filter(lr -> lr.getStatus() == LeaveRequestStatus.PENDING).isPresent()) {
            finalStatus = AttendanceStatus.LEAVE_REQUESTED;
        }

        // Upsert: update nếu đã có, tạo mới nếu chưa
        Optional<Attendance> existing = attendanceRepository
                .findByClassScheduleIdAndStudentId(scheduleId, studentId);

        AttendanceStatus previousStatus = existing.map(Attendance::getStatus).orElse(null);
        Attendance attendance;
        if (existing.isPresent()) {
            attendance = existing.get();
            attendance.setStatus(finalStatus);
            attendance.setNote(note);
            // Ensure partnerId is synced from schedule
            attendance.setPartnerId(schedule.getPartnerId());
        } else {
            attendance = Attendance.builder()
                    .classScheduleId(scheduleId)
                    .studentId(studentId)
                    .partnerId(schedule.getPartnerId())
                    .status(finalStatus)
                    .note(note)
                    .build();
        }

        // WHY set o ca 2 nhanh (tao moi VA update): ban ghi cu tu truoc migration co
        //   sessionDate/source null; lan diem danh lai la co hoi de vá dan.
        // WHY sessionDate lay tu schedule.getDate() chu khong phai LocalDate.now():
        //   giao vien diem danh bu ngay hom sau van phai tinh vao dung ngay buoi hoc.
        attendance.setSessionDate(schedule.getDate());
        attendance.setSource(AttendanceSource.TEACHER);
        attendance.setRecordedAt(LocalDateTime.now());
        attendance.setRecordedByTeacherId(schedule.getTeacherId());

        Attendance saved = attendanceRepository.save(attendance);
        AttendanceStatus statusNow = finalStatus;
        studentRepository.findById(studentId)
                .ifPresent(st -> notifyParentsOfAttendance(schedule, st, previousStatus, statusNow));
        // Sổ buổi học: giáo viên điểm danh cũng tiêu buổi (trước đây chỉ quét cổng mới trừ). Idempotent: học viên đã
        // quét cổng rồi thì không trừ lần hai; sửa có mặt → vắng thì hoàn lại.
        // Học bù: buổi tiêu từ thẻ của LỚP GỐC, không phải lớp đang ngồi.
        Integer ledgerClassId = makeup != null ? makeup.getHomeClassId() : schedule.getClassId();
        sessionLedgerService.applyAttendance(studentId, ledgerClassId, scheduleId, finalStatus,
                saved.getId(), null, makeup != null ? "Makeup attendance" : "Teacher attendance");
        if (makeup != null) {
            makeupService.syncAttendance(makeup, sessionLedgerService.consumes(finalStatus, ledgerClassId, studentId));
        }
        return saved;
    }

    /**
     * TC-B-12: báo phụ huynh (và người giám hộ phụ được nhận tin) khi điểm danh được ghi hoặc đổi trạng thái. Chỉ báo có
     * mặt / vắng / đi muộn; trạng thái nghỉ phép đã có luồng thông báo riêng. Không bao giờ làm hỏng việc điểm danh:
     * lỗi gửi chỉ ghi log.
     */
    void notifyParentsOfAttendance(ClassSchedule schedule, com.moovpark.moovparkbackend.models.Student student, AttendanceStatus previous, AttendanceStatus now) {
        try {
            if (now == previous) return;
            var bodyKey = switch (now) {
                case PRESENT -> com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.ATTENDANCE_PRESENT_BODY;
                case ABSENT -> com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.ATTENDANCE_ABSENT_BODY;
                case LATE -> com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.ATTENDANCE_LATE_BODY;
                default -> null;
            };
            if (bodyKey == null || student.getRootTenantId() == null) return;
            String className = classRepository.findById(schedule.getClassId())
                    .map(ClassEntity::getClassName).orElse("");
            String lang = tenantLanguageService.uiLangFor(student.getRootTenantId());
            String title = com.moovpark.moovparkbackend.utils.ParentNotificationI18n.t(lang,
                    com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.ATTENDANCE_TITLE);
            String body = com.moovpark.moovparkbackend.utils.ParentNotificationI18n.t(lang, bodyKey,
                    student.getFullName() == null ? "" : student.getFullName(), className == null ? "" : className,
                    schedule.getDate() == null ? "" : schedule.getDate().toString());
            for (Integer parentId : guardianAccess.noticeRecipientParentIds(student)) {
                parentRepository.findById(parentId).map(com.moovpark.moovparkbackend.models.Parent::getUserId)
                        .ifPresent(userId -> notificationService.notifyParentUser(
                                student.getRootTenantId(), userId, title, body,
                                "/attendance?studentId=" + student.getId() + "&scheduleId=" + schedule.getId()));
            }
        } catch (RuntimeException ex) {
            log.warn("Could not notify parents of attendance (student {}, schedule {}): {}",
                    student.getId(), schedule.getId(), ex.getMessage());
        }
    }

    /**
     * Parse status tu client thanh enum.
     *
     * <p>WHY khong con default PRESENT khi parse fail (doi 2026-07-30): code cu
     * catch moi Exception roi ghi PRESENT + chi log warn. Mot typo o client se im
     * lang bien hoc sinh vang thanh co mat, va sai lech nay khong bao gio bi phat
     * hien vi khong co bao cao nao doc lai. Gio throw de client biet ngay.</p>
     *
     * <p>WHY VAN giu nhanh "0"/"1": app Flutter dang chay production
     * ({@code app_teacher}) gui {@code status == 0 ? "PRESENT" : "ABSENT"} — ban
     * hien tai an toan, nhung APK cu da cai tren may giao vien khong the force
     * update. Giu mapping so de khong lam chet may cai dang dung.</p>
     *
     * @throws IllegalArgumentException khi status khong nhan dien duoc — GlobalExceptionHandler map ve 400.
     */
    private AttendanceStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException("Attendance status is required.");
        }
        String raw = status.trim();

        // Legacy numeric contract tu APK Flutter cu.
        if ("0".equals(raw)) return AttendanceStatus.PRESENT;
        if ("1".equals(raw)) return AttendanceStatus.ABSENT;

        try {
            return AttendanceStatus.valueOf(raw.toUpperCase());
        } catch (IllegalArgumentException ex) {
            log.warn("Rejected invalid attendance status: {}", raw);
            throw new IllegalArgumentException(
                    "Invalid attendance status '" + raw + "'. Expected one of: "
                            + java.util.Arrays.toString(AttendanceStatus.values()));
        }
    }

    /**
     * Teacher checkin buổi học — KidsmoovController.CheckIn().
     *
     * Business rule: mỗi buổi học chỉ có 1 check-in (idempotent). Check-in mới phải có ảnh
     * ({@link #teacherCheckInWithPhoto}), nên ở đây chỉ trả lại dòng đã có hoặc báo {@code CHECKIN_PHOTO_REQUIRED}.
     */
    @Transactional
    public CheckIn teacherCheckIn(Integer scheduleId, Integer teacherId) {
        ClassSchedule assignedSchedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        assertAssignedTeacher(assignedSchedule, teacherId);
        CheckIn existing = existingCheckIn(scheduleId, teacherId);
        if (existing != null) return existing;
        assertWithinCheckInWindow(assignedSchedule);
        // Check-in phải có ảnh: endpoint không ảnh chỉ còn cho bấm lại (trả dòng đã có) và báo lỗi rõ cho app cũ.
        throw new BusinessException("CHECKIN_PHOTO_REQUIRED", "Take a photo to check in.");
    }

    @Override
    @Transactional
    public CheckIn teacherCheckOut(Integer scheduleId, Integer teacherId, MultipartFile photo) {
        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        assertAssignedTeacher(schedule, teacherId);
        CheckIn checkIn = checkInRepository.findByScheduleId(scheduleId)
                .filter(c -> teacherId.equals(c.getTeacherId()))
                .orElseThrow(() -> new BusinessException("CHECKOUT_NEEDS_CHECKIN", "Check in before checking out."));
        if (checkIn.getCheckOutTime() != null) return checkIn;
        if (photo == null || photo.isEmpty()) {
            throw new BusinessException("CHECKOUT_PHOTO_REQUIRED", "Take a photo to check out.");
        }
        assertWithinCheckOutWindow(schedule);
        LocalDateTime now = clock.now(schedule.getPartnerId());
        // Giờ check-in có thể do bản cũ của app ghi (giờ client): không để check-out sớm hơn check-in.
        if (checkIn.getCheckInTime() != null && now.isBefore(checkIn.getCheckInTime())) {
            now = checkIn.getCheckInTime();
        }
        checkIn.setCheckOutTime(now);
        checkIn.setCheckOutPhotoUrl(fileService.saveImageFile(photo, "check-ins", 10L * 1024 * 1024));
        return checkInRepository.save(checkIn);
    }

    /**
     * Cửa sổ check-out ở máy chủ: từ {@code teacher-checkout-early-minutes} phút trước giờ kết thúc tới
     * {@code teacher-checkout-late-minutes} phút sau (giờ trung tâm). Trước đây check-in xong là check-out được ngay. Lương và phí
     * Talent vẫn chỉ dựa vào check-in, giờ check-out để trung tâm thấy gia sư có ở lại tới cuối buổi hay không.
     */
    private void assertWithinCheckOutWindow(ClassSchedule schedule) {
        if (schedule.getDate() == null || schedule.getEndTime() == null) return;
        LocalDateTime now = clock.now(schedule.getPartnerId());
        LocalDateTime end = LocalDateTime.of(schedule.getDate(), schedule.getEndTime());
        LocalDateTime opensAt = end.minusMinutes(checkOutEarlyMinutes);
        if (now.isBefore(opensAt)) {
            throw new BusinessException("CHECKOUT_NOT_OPEN",
                    "Check-out opens at " + opensAt.toLocalTime().withSecond(0).withNano(0) + ", " + checkOutEarlyMinutes
                            + " minutes before the session ends.");
        }
        if (now.isAfter(end.plusMinutes(checkOutLateMinutes))) {
            throw new BusinessException("CHECKOUT_WINDOW_CLOSED",
                    "Check-out closed " + checkOutLateMinutes + " minutes after the session ended. Ask the academic office.");
        }
    }

    /**
     * Check-in đã có của buổi này, nếu là của CHÍNH giáo viên đang gọi (bấm lại thì idempotent). Của người khác thì báo lỗi,
     * không trả lại dòng đó: trước đây giáo viên B nhận lại check-in của A như của mình, còn lương / phí Talent (so
     * {@code teacherId}) thì không tính cho ai đúng.
     */
    private CheckIn existingCheckIn(Integer scheduleId, Integer teacherId) {
        CheckIn existing = checkInRepository.findByScheduleId(scheduleId).orElse(null);
        if (existing == null) return null;
        if (!teacherId.equals(existing.getTeacherId())) {
            throw new BusinessException("CHECKIN_ALREADY_RECORDED",
                    "This session already has a check-in from another teacher. Ask the academic office.");
        }
        return existing;
    }

    /**
     * Cửa sổ check-in ở máy chủ: từ {@code teacher-checkin-early-minutes} phút trước giờ bắt đầu tới hết giờ học (giờ trung tâm),
     * khớp luật của app (isCheckinAllowed). Trước đây chỉ client kiểm nên gọi API trực tiếp là check-in được buổi bất kỳ,
     * mà phí Talent và lương theo buổi dựa vào check-in. Quên check-in thì học vụ xác nhận thủ công (PayrollSessionService).
     */
    private void assertWithinCheckInWindow(ClassSchedule schedule) {
        if (schedule.getDate() == null || schedule.getStartTime() == null) return;
        LocalDateTime now = clock.now(schedule.getPartnerId());
        LocalDateTime opensAt = LocalDateTime.of(schedule.getDate(), schedule.getStartTime()).minusMinutes(checkInEarlyMinutes);
        LocalDateTime closesAt = schedule.getEndTime() == null ? null : LocalDateTime.of(schedule.getDate(), schedule.getEndTime());
        if (now.isBefore(opensAt) || (closesAt != null && now.isAfter(closesAt))) {
            throw new BusinessException("CHECKIN_WINDOW_CLOSED",
                    "Check-in is only open from " + checkInEarlyMinutes + " minutes before the session until it ends.");
        }
    }

    /**
     * Parent gửi đơn nghỉ kèm file ảnh minh chứng (optional).
     *
     * <p>Business rules:</p>
     * <ol>
     *   <li>Không cho gửi 2 đơn cho cùng buổi học.</li>
     *   <li>Nếu có {@code imageFile}, upload qua FileService và lưu URL vào
     *       {@code attachmentUrl}.</li>
     *   <li>Nếu file upload lỗi, transaction rollback để không tạo orphan record.</li>
     * </ol>
     */
    @Override
    @Transactional
    public LeaveRequestResponse.LeaveRequestDto submitLeaveRequest(Integer classScheduleId, Integer studentId,
                                           Integer parentId, LeaveReasonType reasonType,
                                           String customReason, MultipartFile imageFile) {

        var student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found."));
        if (!parentId.equals(student.getParentId())) {
            throw new com.moovpark.moovparkbackend.exceptions.ForbiddenException(
                    "Parents may only submit leave requests for their own children.");
        }
        ClassSchedule schedule = scheduleRepository.findById(classScheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        assertStudentEnrolled(schedule, studentId);

        // A4-03: không xin nghỉ buổi đã huỷ hoặc đã kết thúc (giờ của trung tâm).
        if (schedule.getStatus() == ScheduleStatus.CANCELLED) {
            throw new BusinessException("LEAVE_SESSION_CANCELLED", "This session has been cancelled.");
        }
        LocalDateTime nowLocal = clock.now(schedule.getPartnerId());
        LocalDateTime sessionEnd = LocalDateTime.of(schedule.getDate(),
                schedule.getEndTime() != null ? schedule.getEndTime() : LocalTime.MAX);
        if (!sessionEnd.isAfter(nowLocal)) {
            throw new BusinessException("LEAVE_SESSION_ENDED", "This session has already ended.");
        }

        // Không cho gửi 2 đơn cho cùng buổi học; đơn đã bị từ chối thì được gửi lại (dùng lại dòng cũ: một dòng/buổi/bé).
        LeaveRequest existing = leaveRequestRepository.findByClassScheduleIdAndStudentId(classScheduleId, studentId)
                .orElse(null);
        if (existing != null && existing.getStatus() != LeaveRequestStatus.REJECTED) {
            throw new IllegalStateException("Leave request already submitted for this session.");
        }

        // WHY upload file trước khi build entity: nếu upload fail sẽ throw sớm,
        //      không tạo record DB mồ côi. @Transactional sẽ cover phần save sau.
        String attachmentUrl = null;
        if (imageFile != null && !imageFile.isEmpty()) {
            attachmentUrl = fileService.saveFile(imageFile, "leave-requests");
        }

        LeaveRequest request = existing != null ? existing : LeaveRequest.builder()
                .classScheduleId(classScheduleId).studentId(studentId).build();
        request.setParentId(parentId);
        request.setReasonType(reasonType != null ? reasonType : LeaveReasonType.OTHER);
        request.setCustomReason(customReason);
        request.setAttachmentUrl(attachmentUrl);
        request.setStatus(LeaveRequestStatus.PENDING);
        request.setApprovedByTeacherId(null);
        request.setRespondedByUserId(null);
        request.setRespondedAt(null);
        request.setAutoApproved(false);
        request.setSubmittedAt(LocalDateTime.now());

        LeaveRequest saved = leaveRequestRepository.save(request);
        // Q8: báo trước đủ số giờ của chính sách thì tự duyệt, không chờ giáo viên/học vụ.
        int autoHours = academicPolicies.intValue(scopeRoot(schedule), scopeBranch(schedule), courseOf(schedule),
                "leave", "autoApproveNoticeHours", DEFAULT_AUTO_APPROVE_NOTICE_HOURS);
        LocalDateTime sessionStart = LocalDateTime.of(schedule.getDate(),
                schedule.getStartTime() == null ? LocalTime.MIDNIGHT : schedule.getStartTime());
        if (autoHours > 0 && !sessionStart.isBefore(nowLocal.plusHours(autoHours))) {
            saved.setStatus(LeaveRequestStatus.APPROVED);
            saved.setAutoApproved(true);
            saved.setRespondedAt(LocalDateTime.now());
            saved = leaveRequestRepository.save(saved);
            makeupService.grantForExcusedLeave(saved);
        }
        return leaveRequestRepository.findWithDetailsById(saved.getId())
                .map(LeaveRequestResponse::fromEntity)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found after saving."));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveRequestResponse.LeaveRequestDto> getLeaveRequestsByParent(Integer parentId) {
        return leaveRequestRepository.findByParentIdOrderByIdDesc(parentId)
                .stream()
                .map(LeaveRequestResponse::fromEntity)
                .toList();
    }

    /**
     * Teacher duyệt đơn nghỉ — KidsmoovController.ApproveLeaveRequest().
     */
    @Transactional
    public LeaveRequestResponse.LeaveRequestDto approveLeaveRequest(Integer leaveRequestId, Integer teacherId) {
        LeaveRequest request = leaveRequestRepository.findWithDetailsById(leaveRequestId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found."));
        assertAssignedTeacher(request.getClassSchedule(), teacherId);
        return decide(request, true, teacherId, null, null);
    }

    /**
     * Teacher từ chối đơn nghỉ.
     */
    @Transactional
    public LeaveRequestResponse.LeaveRequestDto rejectLeaveRequest(Integer leaveRequestId, Integer teacherId,
                                                                  String reason) {
        LeaveRequest request = leaveRequestRepository.findWithDetailsById(leaveRequestId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found."));
        assertAssignedTeacher(request.getClassSchedule(), teacherId);
        return decide(request, false, teacherId, null, reason);
    }

    /** Học vụ / lễ tân / chủ duyệt đơn nghỉ (A4-03/Q8): không cần là giáo viên của buổi, chỉ cần đúng trung tâm. */
    @Transactional
    public LeaveRequestResponse.LeaveRequestDto approveLeaveRequestByStaff(Integer rootId, Integer branchId,
                                                                          Integer leaveRequestId, Integer actorUserId) {
        LeaveRequest request = leaveRequestRepository.findWithDetailsById(leaveRequestId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found."));
        assertScheduleInScope(request.getClassSchedule(), rootId, branchId);
        return decide(request, true, null, actorUserId, null);
    }

    @Transactional
    public LeaveRequestResponse.LeaveRequestDto rejectLeaveRequestByStaff(Integer rootId, Integer branchId,
                                                                         Integer leaveRequestId, Integer actorUserId,
                                                                         String reason) {
        LeaveRequest request = leaveRequestRepository.findWithDetailsById(leaveRequestId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found."));
        assertScheduleInScope(request.getClassSchedule(), rootId, branchId);
        return decide(request, false, null, actorUserId, reason);
    }

    /** Đơn đang chờ duyệt trong phạm vi của người gọi — hàng đợi của học vụ/lễ tân. */
    @Transactional(readOnly = true)
    public List<LeaveRequestResponse.LeaveRequestDto> pendingLeaveRequests(Integer rootId, Integer branchId) {
        return leaveRequestRepository.findPendingInRootScope(rootId).stream()
                .filter(lr -> branchId == null || branchId.equals(lr.getClassSchedule().getPartnerId()))
                .map(lr -> {
                    var schedule = lr.getClassSchedule();
                    var clazz = schedule.getClassEntity();
                    return LeaveRequestResponse.fromEntity(lr).withSession(
                            clazz == null ? null : clazz.getClassName(),
                            schedule.getDate(), schedule.getStartTime(), schedule.getEndTime());
                })
                .toList();
    }

    private LeaveRequestResponse.LeaveRequestDto decide(LeaveRequest request, boolean approve, Integer teacherId,
                                                        Integer staffUserId, String reason) {
        if (request.getStatus() != LeaveRequestStatus.PENDING) {
            throw new IllegalStateException(approve ? "Only PENDING requests can be approved."
                    : "Only PENDING requests can be rejected.");
        }
        request.setStatus(approve ? LeaveRequestStatus.APPROVED : LeaveRequestStatus.REJECTED);
        request.setApprovedByTeacherId(teacherId);
        request.setRespondedByUserId(staffUserId);
        request.setRespondedAt(LocalDateTime.now());
        if (!approve) {
            String trimmed = reason == null ? null : reason.trim();
            request.setRejectionReason(trimmed == null || trimmed.isEmpty() ? null : trimmed);
        }

        LeaveRequest saved = leaveRequestRepository.save(request);
        notifyLeaveDecision(saved, approve, staffUserId);
        if (approve) {
            // Nghỉ có phép báo trước đủ hạn → quyền học bù (không đủ hạn thì không sinh, nghỉ vẫn được duyệt).
            makeupService.grantForExcusedLeave(saved);
            // WHY đồng bộ điểm danh đã có (A4-01): giáo viên chấm vắng lúc 17:30, phụ huynh gửi đơn 20:00. Nếu chỉ đổi
            //   trạng thái đơn thì dòng điểm danh vẫn ABSENT và buổi đã trừ (khi bật absenceConsumesSession) không được
            //   hoàn. Bé đã PRESENT/LATE thì giữ nguyên: giáo viên thấy bé có mặt thì đơn không đổi được sự thật đó.
            reconcileAttendanceWithLeave(saved, AttendanceStatus.LEAVE_APPROVED, "Leave request approved");
        } else {
            // WHY (A4-02): dòng LEAVE_REQUESTED ghi lúc điểm danh phải thành vắng không phép để chính sách vắng
            //   (trừ buổi nếu trung tâm bật) áp dụng; không đổi thì học bạ đếm bé "xin nghỉ" mãi mãi.
            reconcileAttendanceWithLeave(saved, AttendanceStatus.ABSENT, "Leave request rejected");
        }
        return LeaveRequestResponse.fromEntity(saved);
    }

    /**
     * TC-B-14: tell the parent (and the class teacher when staff decided) that a leave
     * request was approved or rejected, including the rejection reason. Notification
     * failures must never roll back the decision.
     */
    private void notifyLeaveDecision(LeaveRequest request, boolean approve, Integer staffUserId) {
        try {
            Student student = request.getStudent() != null ? request.getStudent()
                    : studentRepository.findById(request.getStudentId()).orElse(null);
            ClassSchedule schedule = request.getClassSchedule();
            if (student == null || schedule == null) return;
            Integer rootId = student.getRootTenantId() != null ? student.getRootTenantId() : scopeRoot(schedule);
            if (rootId == null) return;
            String lang = tenantLanguageService.uiLangFor(rootId);
            String className = classRepository.findById(schedule.getClassId())
                    .map(ClassEntity::getClassName).orElse("");
            String date = schedule.getDate() == null ? "" : schedule.getDate().toString();
            var titleKey = approve
                    ? com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.LEAVE_APPROVED_TITLE
                    : com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.LEAVE_REJECTED_TITLE;
            var bodyKey = approve
                    ? com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.LEAVE_APPROVED_BODY
                    : com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.LEAVE_REJECTED_BODY;
            String title = com.moovpark.moovparkbackend.utils.ParentNotificationI18n.t(lang, titleKey);
            String body = com.moovpark.moovparkbackend.utils.ParentNotificationI18n.t(lang, bodyKey,
                    student.getFullName() == null ? "" : student.getFullName(), className, date,
                    request.getRejectionReason() == null ? "" : request.getRejectionReason());
            // TC-H-02: deep link so the row can open the session; the web app resolves the path.
            String link = "/attendance?studentId=" + student.getId() + "&scheduleId=" + schedule.getId();
            for (Integer parentId : guardianAccess.noticeRecipientParentIds(student)) {
                parentRepository.findById(parentId).map(com.moovpark.moovparkbackend.models.Parent::getUserId)
                        .ifPresent(userId -> notificationService.notifyParentUser(rootId, userId, title, body, link));
            }
            if (staffUserId != null && schedule.getTeacherId() != null) {
                teacherRepository.findById(schedule.getTeacherId())
                        .map(com.moovpark.moovparkbackend.models.Teacher::getUserId)
                        .ifPresent(userId -> notificationService.notifyTeacherUser(rootId, userId, title, body, link));
            }
        } catch (RuntimeException ex) {
            log.warn("Could not notify leave decision (request {}): {}", request.getId(), ex.getMessage());
        }
    }

    /**
     * Đưa dòng điểm danh đã có của buổi về khớp kết quả đơn nghỉ và áp lại sổ buổi (idempotent theo buổi).
     * Duyệt: ABSENT/LEAVE_REQUESTED → LEAVE_APPROVED. Từ chối: chỉ LEAVE_REQUESTED → ABSENT. Chưa có dòng
     * điểm danh thì không làm gì — lần điểm danh sau sẽ đọc trạng thái đơn.
     */
    private void reconcileAttendanceWithLeave(LeaveRequest request, AttendanceStatus target, String reason) {
        Integer scheduleId = request.getClassScheduleId();
        Integer studentId = request.getStudentId();
        Attendance attendance = attendanceRepository
                .findByClassScheduleIdAndStudentId(scheduleId, studentId).orElse(null);
        if (attendance == null) return;

        AttendanceStatus current = attendance.getStatus();
        boolean change = target == AttendanceStatus.LEAVE_APPROVED
                ? current == AttendanceStatus.ABSENT || current == AttendanceStatus.LEAVE_REQUESTED
                : current == AttendanceStatus.LEAVE_REQUESTED;
        if (!change) return;

        attendance.setStatus(target);
        attendanceRepository.save(attendance);
        ClassSchedule schedule = request.getClassSchedule() != null
                ? request.getClassSchedule()
                : scheduleRepository.findById(scheduleId).orElse(null);
        if (schedule != null) {
            sessionLedgerService.applyAttendance(studentId, schedule.getClassId(), scheduleId, target,
                    attendance.getId(), null, reason);
        }
    }

    /**
     * Lấy điểm danh buổi học kèm thông tin student.
     */
    @Transactional(readOnly = true)
    public List<Attendance> getBySchedule(Integer scheduleId) {
        return attendanceRepository.findWithDetailsByClassScheduleId(scheduleId);
    }

    private Integer scopeRoot(ClassSchedule schedule) {
        return partnerRepository.findById(schedule.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
    }

    private Integer scopeBranch(ClassSchedule schedule) {
        Integer root = scopeRoot(schedule);
        return root == null || root.equals(schedule.getPartnerId()) ? null : schedule.getPartnerId();
    }

    private Integer courseOf(ClassSchedule schedule) {
        return classRepository.findById(schedule.getClassId()).map(ClassEntity::getCourseId).orElse(null);
    }

    /** Buổi phải nằm trong cây của người gọi; chi nhánh chỉ thấy buổi của chính nó. */
    private void assertScheduleInScope(ClassSchedule schedule, Integer rootId, Integer branchId) {
        if (schedule == null || rootId == null || !rootId.equals(scopeRoot(schedule))
                || (branchId != null && !branchId.equals(schedule.getPartnerId()))) {
            throw new ForbiddenException("This session is outside your center.");
        }
    }

    /**
     * Vòng đời điểm danh (A4-04/Q10): không điểm danh buổi đã huỷ hay buổi ở ngày chưa tới, không sửa khi kỳ học bạ chứa
     * buổi đã khoá; giáo viên chỉ được ghi trong {@code attendance.editWindowHours} giờ (mặc định 48) kể từ giờ bắt đầu,
     * sau đó phải qua {@link #correctAttendance} của nhân viên. Buổi của hôm nay luôn mở để giáo viên chuẩn bị từ sáng.
     *
     * @param staffOverride true với đường sửa của nhân viên có thẩm quyền (bỏ qua cửa sổ, vẫn chặn các điều kiện còn lại)
     */
    private void assertSessionOpen(ClassSchedule schedule, boolean staffOverride) {
        if (schedule.getStatus() == ScheduleStatus.CANCELLED) {
            throw new BusinessException("ATTENDANCE_SESSION_CANCELLED", "This session has been cancelled.");
        }
        Integer node = schedule.getPartnerId();
        if (schedule.getDate() != null && schedule.getDate().isAfter(clock.today(node))) {
            throw new BusinessException("ATTENDANCE_SESSION_IN_FUTURE", "This session has not taken place yet.");
        }
        for (var link : classPeriodRepository.findByClassId(schedule.getClassId())) {
            var period = academicPeriodRepository.findById(link.getPeriodId()).orElse(null);
            if (period != null && period.isLocked() && schedule.getDate() != null
                    && !schedule.getDate().isBefore(period.getStartDate()) && !schedule.getDate().isAfter(period.getEndDate())) {
                throw new BusinessException("ATTENDANCE_PERIOD_LOCKED", "The report period of this session is locked.");
            }
        }
        if (staffOverride || schedule.getDate() == null) return;
        int windowHours = academicPolicies.intValue(scopeRoot(schedule), scopeBranch(schedule), courseOf(schedule),
                "attendance", "editWindowHours", DEFAULT_EDIT_WINDOW_HOURS);
        LocalDateTime start = LocalDateTime.of(schedule.getDate(),
                schedule.getStartTime() == null ? LocalTime.MIDNIGHT : schedule.getStartTime());
        if (windowHours > 0 && clock.now(node).isAfter(start.plusHours(windowHours))) {
            // TC-B-15: quá cửa sổ sửa tự do là thiếu QUYỀN của giáo viên (403), không phải dữ liệu sai (400).
            throw new com.moovpark.moovparkbackend.exceptions.ForbiddenException("ATTENDANCE_WINDOW_CLOSED",
                    "The attendance of this session can no longer be edited by the teacher; ask the academic office.");
        }
    }

    private void assertAssignedTeacher(ClassSchedule schedule, Integer teacherId) {
        if (schedule == null || teacherId == null || !teacherId.equals(schedule.getTeacherId())) {
            throw new com.moovpark.moovparkbackend.exceptions.ForbiddenException(
                    "Teachers may only manage attendance for their assigned sessions.");
        }
    }

    private void assertStudentEnrolled(ClassSchedule schedule, Integer studentId) {
        var enrollment = studentClassRepository.findByStudentIdAndClassId(studentId, schedule.getClassId());
        if (enrollment.isEmpty() || enrollment.get().isWithdrawn()) {
            throw new ForbiddenException("Student is not actively enrolled in this schedule's class.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Attendance> getByScheduleIds(List<Integer> classScheduleIds) {
        if (classScheduleIds == null || classScheduleIds.isEmpty()) return List.of();
        return attendanceRepository.findWithDetailsByClassScheduleIdIn(classScheduleIds);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveRequestResponse.LeaveRequestDto> getLeaveRequestsByScheduleIds(List<Integer> classScheduleIds) {
        if (classScheduleIds == null || classScheduleIds.isEmpty()) return List.of();
        return leaveRequestRepository.findWithDetailsByClassScheduleIdIn(classScheduleIds)
                .stream()
                .map(LeaveRequestResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional
    public CheckIn teacherCheckInWithPhoto(Integer scheduleId, Integer teacherId,
                                           LocalDateTime checkInTime, MultipartFile photo) {
        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        // Trước đây endpoint này không kiểm đúng giáo viên được xếp lịch nên giáo viên nào cũng check-in được buổi của người khác.
        assertAssignedTeacher(schedule, teacherId);
        // WHY check idempotent: mỗi schedule chỉ 1 check-in (UNIQUE ở DB), bấm nhiều lần trả lại chính dòng của mình.
        CheckIn existing = existingCheckIn(scheduleId, teacherId);
        if (existing != null) return existing;
        assertWithinCheckInWindow(schedule);

        // Ảnh bắt buộc: là bằng chứng gia sư có mặt, mà lương theo buổi và phí Talent dựa vào check-in.
        if (photo == null || photo.isEmpty()) {
            throw new BusinessException("CHECKIN_PHOTO_REQUIRED", "Take a photo to check in.");
        }
        // 10MB limit (đã nâng từ 5MB) — tránh abuse nhưng đủ cho ảnh điện thoại hiện đại.
        String photoUrl = fileService.saveImageFile(photo, "check-ins", 10L * 1024 * 1024);

        CheckIn checkIn = CheckIn.builder()
                .scheduleId(scheduleId)
                .teacherId(teacherId)
                // Giờ do máy chủ ghi theo múi giờ trung tâm; giờ client gửi không còn được tin (phí và lương dựa vào đây).
                .checkInTime(clock.now(schedule.getPartnerId()))
                .photoUrl(photoUrl)
                .build();

        return checkInRepository.save(checkIn);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CheckIn> getCheckInsByTeacher(Integer teacherId) {
        return checkInRepository.findByTeacherId(teacherId);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Ownership chặn ở ĐÂY, không phải ở controller: controller chỉ resolve
     * {@code requestingParentId} từ JWT (không tin client), còn việc student đó có
     * đúng thuộc về parent hay không là nghiệp vụ — cùng nguyên tắc
     * {@code assertSelf} trong {@code ChatController}, chỉ khác đối tượng kiểm tra
     * là student-thuộc-parent thay vì user-là-chính-mình.</p>
     */
    @Override
    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendanceForParent(Integer requestingParentId, Integer studentId,
                                                            LocalDate fromDate, LocalDate toDate) {
        var student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found."));

        // TC-C-02: người giám hộ phụ có quyền VIEW cũng xem được điểm danh của con đó.
        if (!guardianAccess.has(requestingParentId, student,
                com.moovpark.moovparkbackend.services.GuardianAccessService.Right.VIEW)) {
            log.warn("Parent {} attempted to read attendance of student {} belonging to parent {}",
                    requestingParentId, studentId, student.getParentId());
            throw new ForbiddenException("You may only view attendance of your own children.");
        }

        return attendanceRepository
                .findWithDetailsByStudentIdAndSessionDateBetweenOrderBySessionDateDesc(studentId, fromDate, toDate)
                .stream()
                .map(AttendanceResponse::fromEntity)
                .toList();
    }
}
