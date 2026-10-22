package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.CheckIn;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.LeaveRequest;
import com.moovpark.moovparkbackend.dto.response.AttendanceResponse;
import com.moovpark.moovparkbackend.dto.response.LeaveRequestResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.enums.AttendanceSource;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.models.enums.LeaveReasonType;
import com.moovpark.moovparkbackend.models.enums.LeaveRequestStatus;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
import com.moovpark.moovparkbackend.repositories.CheckInRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.LeaveRequestRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.services.AttendanceService;
import com.moovpark.moovparkbackend.services.FileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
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

    private final AttendanceRepository attendanceRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final CheckInRepository checkInRepository;
    private final ClassScheduleRepository scheduleRepository;
    private final StudentRepository studentRepository;
    private final StudentClassRepository studentClassRepository;
    private final FileService fileService;
    private final com.moovpark.moovparkbackend.services.SessionLedgerService sessionLedgerService;
    private final com.moovpark.moovparkbackend.services.MakeupService makeupService;
    private final com.moovpark.moovparkbackend.services.TenantClock clock;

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
    public Attendance recordAttendance(Integer scheduleId, Integer studentId, Integer teacherId,
                                       String status, String note) {

        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        assertAssignedTeacher(schedule, teacherId);
        // Học viên lớp khác đã đặt học bù vào buổi này được điểm danh dù không có ghi danh ở lớp này.
        var makeup = makeupService.findBooking(studentId, scheduleId).orElse(null);
        if (makeup == null) {
            assertStudentEnrolled(schedule, studentId);
        }

        // Kiểm tra có đơn nghỉ phép được duyệt không → tự động set status EXCUSED
        Optional<LeaveRequest> approvedLeave = leaveRequestRepository
                .findByClassScheduleIdAndStudentId(scheduleId, studentId)
                .filter(lr -> "APPROVED".equals(lr.getStatus().name()));

        AttendanceStatus finalStatus = parseStatus(status);

        if (approvedLeave.isPresent() && finalStatus != AttendanceStatus.PRESENT) {
            finalStatus = AttendanceStatus.LEAVE_APPROVED;
        }

        // Upsert: update nếu đã có, tạo mới nếu chưa
        Optional<Attendance> existing = attendanceRepository
                .findByClassScheduleIdAndStudentId(scheduleId, studentId);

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
        // Sổ buổi học: giáo viên điểm danh cũng tiêu buổi (trước đây chỉ quét cổng mới trừ). Idempotent: học viên đã
        // quét cổng rồi thì không trừ lần hai; sửa có mặt → vắng thì hoàn lại.
        // Học bù: buổi tiêu từ thẻ của LỚP GỐC, không phải lớp đang ngồi.
        Integer ledgerClassId = makeup != null ? makeup.getHomeClassId() : schedule.getClassId();
        sessionLedgerService.applyAttendance(studentId, ledgerClassId, scheduleId, finalStatus,
                saved.getId(), null, makeup != null ? "Makeup attendance" : "Teacher attendance");
        if (makeup != null) {
            makeupService.syncAttendance(makeup, sessionLedgerService.consumes(finalStatus, ledgerClassId));
        }
        return saved;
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
     * Business rule: mỗi buổi học chỉ có 1 check-in (idempotent).
     */
    @Transactional
    public CheckIn teacherCheckIn(Integer scheduleId, Integer teacherId) {
        ClassSchedule assignedSchedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        assertAssignedTeacher(assignedSchedule, teacherId);
        CheckIn existing = existingCheckIn(scheduleId, teacherId);
        if (existing != null) return existing;
        assertWithinCheckInWindow(assignedSchedule);
        return checkInRepository.save(CheckIn.builder()
                .scheduleId(scheduleId)
                .teacherId(teacherId)
                .build());
    }

    @Override
    @Transactional
    public CheckIn teacherCheckOut(Integer scheduleId, Integer teacherId) {
        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        assertAssignedTeacher(schedule, teacherId);
        CheckIn checkIn = checkInRepository.findByScheduleId(scheduleId)
                .filter(c -> teacherId.equals(c.getTeacherId()))
                .orElseThrow(() -> new BusinessException("CHECKOUT_NEEDS_CHECKIN", "Check in before checking out."));
        if (checkIn.getCheckOutTime() != null) return checkIn;
        LocalDateTime now = clock.now(schedule.getPartnerId());
        // Giờ check-in có thể do bản cũ của app ghi (giờ client): không để check-out sớm hơn check-in.
        if (checkIn.getCheckInTime() != null && now.isBefore(checkIn.getCheckInTime())) {
            now = checkIn.getCheckInTime();
        }
        checkIn.setCheckOutTime(now);
        return checkInRepository.save(checkIn);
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
     * mà phí Talent và lương theo buổi dựa vào check-in.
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

        // Không cho gửi 2 đơn cho cùng buổi học
        if (leaveRequestRepository.findByClassScheduleIdAndStudentId(classScheduleId, studentId).isPresent()) {
            throw new IllegalStateException("Leave request already submitted for this session.");
        }

        // WHY upload file trước khi build entity: nếu upload fail sẽ throw sớm,
        //      không tạo record DB mồ côi. @Transactional sẽ cover phần save sau.
        String attachmentUrl = null;
        if (imageFile != null && !imageFile.isEmpty()) {
            attachmentUrl = fileService.saveFile(imageFile, "leave-requests");
        }

        LeaveRequest request = LeaveRequest.builder()
                .classScheduleId(classScheduleId)
                .studentId(studentId)
                .parentId(parentId)
                .reasonType(reasonType != null ? reasonType : LeaveReasonType.OTHER)
                .customReason(customReason)
                .attachmentUrl(attachmentUrl)
                .status(LeaveRequestStatus.PENDING)
                .build();

        LeaveRequest saved = leaveRequestRepository.save(request);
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

        if (request.getStatus() != LeaveRequestStatus.PENDING) {
            throw new IllegalStateException("Only PENDING requests can be approved.");
        }

        request.setStatus(LeaveRequestStatus.APPROVED);
        request.setApprovedByTeacherId(teacherId);
        request.setRespondedAt(LocalDateTime.now());

        LeaveRequest saved = leaveRequestRepository.save(request);
        // Nghỉ có phép báo trước đủ hạn → quyền học bù (không đủ hạn thì không sinh, nghỉ vẫn được duyệt).
        makeupService.grantForExcusedLeave(saved);
        return LeaveRequestResponse.fromEntity(saved);
    }

    /**
     * Teacher từ chối đơn nghỉ.
     */
    @Transactional
    public LeaveRequestResponse.LeaveRequestDto rejectLeaveRequest(Integer leaveRequestId, Integer teacherId) {
        LeaveRequest request = leaveRequestRepository.findWithDetailsById(leaveRequestId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found."));
        assertAssignedTeacher(request.getClassSchedule(), teacherId);

        if (request.getStatus() != com.moovpark.moovparkbackend.models.enums.LeaveRequestStatus.PENDING) {
            throw new IllegalStateException("Only PENDING requests can be rejected.");
        }

        request.setStatus(com.moovpark.moovparkbackend.models.enums.LeaveRequestStatus.REJECTED);
        request.setApprovedByTeacherId(teacherId);
        request.setRespondedAt(LocalDateTime.now());

        LeaveRequest saved = leaveRequestRepository.save(request);
        return LeaveRequestResponse.fromEntity(saved);
    }

    /**
     * Lấy điểm danh buổi học kèm thông tin student.
     */
    @Transactional(readOnly = true)
    public List<Attendance> getBySchedule(Integer scheduleId) {
        return attendanceRepository.findWithDetailsByClassScheduleId(scheduleId);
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

        String photoUrl = null;
        if (photo != null && !photo.isEmpty()) {
            // 10MB limit (đã nâng từ 5MB) — tránh abuse nhưng đủ cho ảnh điện thoại hiện đại.
            photoUrl = fileService.saveImageFile(photo, "check-ins", 10L * 1024 * 1024);
        }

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

        if (!requestingParentId.equals(student.getParentId())) {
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
