package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import com.moovpark.moovparkbackend.services.RegistrationService;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * RegistrationService — nghiệp vụ đăng ký học của học sinh.
 *
 * Tổng hợp từ KidsmoovController:
 *   - RegisterClass() — parent đăng ký cho con
 *   - ApproveRegistration() — partner duyệt đơn
 *   - RejectRegistration() — partner từ chối
 *   - GetRegistrationsByPartner() — partner xem danh sách
 *
 * Clean Architecture note:
 *   Business rule "đã đăng ký rồi" được check tại Service layer thay vì Controller,
 *   tránh duplicate check code như trong C# controller.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RegistrationServiceImpl implements RegistrationService {

    private final RegistrationRequestRepository registrationRepository;
    private final StudentRepository studentRepository;
    private final ClassRepository classRepository;
    private final WalletService walletService;
    private final NotificationRepository notificationRepository;
    private final AttendanceRepository attendanceRepository;

    /**
     * Parent đăng ký lớp học cho học sinh — KidsmoovController.RegisterClass().
     *
     * Business rules (giữ nguyên):
     *  1. Học sinh phải có status "Currently studying"
     *  2. Chưa đăng ký lớp này trước đó
     *  3. Lớp học phải còn tồn tại
     *  4. Tạo RegistrationRequest với status PENDING
     *  5. Thông báo cho Partner
     */
    @Transactional
    public RegistrationRequest registerClass(Integer studentId, Integer classId, Integer parentId) {

        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new IllegalArgumentException("Student not found."));

        if (!"Currently studying".equals(student.getStatus())) {
            throw new IllegalStateException("Student is not currently studying.");
        }

        ClassEntity classEntity = classRepository.findById(classId)
                .orElseThrow(() -> new IllegalArgumentException("Class not found."));

        // Kiểm tra đã đăng ký chưa
        if (registrationRepository.existsByStudentIdAndClassId(studentId, classId)) {
            throw new IllegalStateException("Student has already registered for this class.");
        }

        RegistrationRequest request = RegistrationRequest.builder()
                .studentId(studentId)
                .classId(classId)
                .parentId(parentId)
                .partnerId(classEntity.getPartnerId())
                .status(RegistrationStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .build();

        RegistrationRequest saved = registrationRepository.save(request);

        // Gửi thông báo cho Partner
        sendNotificationToPartner(classEntity.getPartnerId(), studentId, classId);

        log.info("Registration created: student={}, class={}", studentId, classId);
        return saved;
    }

    /**
     * Partner duyệt đơn đăng ký — KidsmoovController.ApproveRegistration().
     */
    @Transactional
    public RegistrationRequest approve(Integer requestId, Integer partnerId) {
        RegistrationRequest request = getOwnedRequest(requestId, partnerId);

        if (request.getStatus() != RegistrationStatus.PENDING) {
            throw new IllegalStateException("Only PENDING registrations can be approved.");
        }

//        request.setStatus(RegistrationStatus.APPROVED);
        request.setProcessedAt(LocalDateTime.now());
        return registrationRepository.save(request);
    }

    /**
     * Partner từ chối đơn đăng ký — KidsmoovController.RejectRegistration().
     */
    @Transactional
    public RegistrationRequest reject(Integer requestId, Integer partnerId, String reason) {
        RegistrationRequest request = getOwnedRequest(requestId, partnerId);

        if (request.getStatus() != RegistrationStatus.PENDING) {
            throw new IllegalStateException("Only PENDING registrations can be rejected.");
        }

//        request.setStatus(RegistrationStatus.REJECTED);
        request.setRejectedReason(reason);
        request.setProcessedAt(LocalDateTime.now());
        return registrationRepository.save(request);
    }

    /**
     * Lấy danh sách đơn đăng ký của Partner.
     */
    public List<RegistrationRequest> getByPartner(Integer partnerId) {
        return registrationRepository.findWithDetailsByPartnerId(partnerId);
    }

    /**
     * Lấy lịch sử đăng ký của Student.
     */
    @Override
    public List<RegistrationRequest> getByStudent(Integer studentId) {
        return registrationRepository.findByStudentId(studentId);
    }

    @Override
    public List<Attendance> getSessionsByStudentId(Integer studentId) {
        return attendanceRepository.findByStudentId(studentId);
    }

    // ──────────────────── Private helpers ────────────────────

    private RegistrationRequest getOwnedRequest(Integer requestId, Integer partnerId) {
        RegistrationRequest request = registrationRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Registration request not found."));
        if (!partnerId.equals(request.getPartnerId())) {
            throw new IllegalArgumentException("You are not authorized to process this request.");
        }
        return request;
    }

    private void sendNotificationToPartner(Integer partnerId, Integer studentId, Integer classId) {
        Notification notification = Notification.builder()
                .partnerId(partnerId)
                .title("Đơn đăng ký mới")
//                .content("Học sinh #%d yêu cầu vào lớp #%d".formatted(studentId, classId))
                .type("registration")
//                .isRead(false)
                .createdAt(LocalDateTime.now())
                .build();
        notificationRepository.save(notification);
    }
}
