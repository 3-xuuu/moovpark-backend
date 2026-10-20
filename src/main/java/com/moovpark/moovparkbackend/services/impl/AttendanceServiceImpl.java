package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.CheckIn;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.LeaveRequest;
import com.moovpark.moovparkbackend.dto.response.AttendanceResponse;
import com.moovpark.moovparkbackend.dto.response.LeaveRequestResponse;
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

    private final AttendanceRepository attendanceRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final CheckInRepository checkInRepository;
    private final ClassScheduleRepository scheduleRepository;
    private final StudentRepository studentRepository;
    private final StudentClassRepository studentClassRepository;
    private final FileService fileService;
    private final com.moovpark.moovparkbackend.services.SessionLedgerService sessionLedgerService;
    private final com.moovpark.moovparkbackend.services.MakeupService makeupService;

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
        return checkInRepository.findByScheduleId(scheduleId)
                .orElseGet(() -> {
                    ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                            .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));

                    CheckIn checkIn = CheckIn.builder()
                            .scheduleId(scheduleId)
                            .teacherId(teacherId)
                            .build();

                    return checkInRepository.save(checkIn);
                });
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
        // WHY đồng bộ điểm danh đã có (A4-01): giáo viên chấm vắng lúc 17:30, phụ huynh gửi đơn 20:00. Nếu chỉ đổi
        //   trạng thái đơn thì dòng điểm danh vẫn ABSENT và buổi đã trừ (khi bật absenceConsumesSession) không được
        //   hoàn. Bé đã PRESENT/LATE thì giữ nguyên: giáo viên thấy bé có mặt thì đơn không đổi được sự thật đó.
        reconcileAttendanceWithLeave(saved, AttendanceStatus.LEAVE_APPROVED,
                "Leave request approved");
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
        // WHY (A4-02): dòng LEAVE_REQUESTED ghi lúc điểm danh phải thành vắng không phép để chính sách vắng
        //   (trừ buổi nếu trung tâm bật) áp dụng; không đổi thì học bạ đếm bé "xin nghỉ" mãi mãi.
        reconcileAttendanceWithLeave(saved, AttendanceStatus.ABSENT, "Leave request rejected");
        return LeaveRequestResponse.fromEntity(saved);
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
        // WHY check idempotent: giữ nguyên rule của teacherCheckIn — mỗi schedule
        //   chỉ 1 check-in, tránh duplicate record khi user bấm nhiều lần.
        Optional<CheckIn> existing = checkInRepository.findByScheduleId(scheduleId);
        if (existing.isPresent()) {
            return existing.get();
        }

        scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));

        String photoUrl = null;
        if (photo != null && !photo.isEmpty()) {
            // 10MB limit (đã nâng từ 5MB) — tránh abuse nhưng đủ cho ảnh điện thoại hiện đại.
            photoUrl = fileService.saveImageFile(photo, "check-ins", 10L * 1024 * 1024);
        }

        CheckIn checkIn = CheckIn.builder()
                .scheduleId(scheduleId)
                .teacherId(teacherId)
                .checkInTime(checkInTime != null ? checkInTime : LocalDateTime.now())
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
