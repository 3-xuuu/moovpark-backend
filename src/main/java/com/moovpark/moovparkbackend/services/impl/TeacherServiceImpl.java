package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import com.moovpark.moovparkbackend.services.TeacherService;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.RequestType;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * TeacherService — nghiệp vụ giáo viên.
 *
 * Tổng hợp từ:
 *   - KidsmoovController.TeacherApply()
 *   - KidsmoovController.GetTeacherByUserId()
 *   - KidsmoovController.UpdateTeacherWithFiles()
 *   - KidsmoovController.ResetPassword() — phần Teacher
 *   - KidsmoovController.GetTeacherApplications()
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TeacherServiceImpl implements TeacherService {

    private final TeacherRepository teacherRepository;
    private final TeacherRequestRepository requestRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final PasswordGeneratorService passwordGenerator;

    /**
     * Teacher nộp đơn xin vào Partner — tương đương KidsmoovController.TeacherApply().
     *
     * Business rules (giữ nguyên):
     *  1. Teacher đã thuộc Partner khác → báo conflict
     *  2. Đã apply Pending → báo lại
     *  3. Đã apply Approved → báo lại
     *  4. Đã bị Rejected → cho apply lại (reset status về Pending)
     *  5. Chưa apply → tạo mới TeacherRequest (Application)
     */
    @Transactional
    public TeacherRequest applyToPartner(Integer teacherId, Integer partnerId) {
        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Teacher not found."));

        // Teacher đã gắn với partner khác → không cho apply
        if (teacher.getPartnerId() != null && !teacher.getPartnerId().equals(partnerId)) {
            throw new IllegalStateException("You are already associated with another partner.");
        }

        Optional<TeacherRequest> existing = requestRepository
                .findByTeacherIdAndPartnerId(teacherId, partnerId);

        // "Pending/Approved/Rejected" status logic
        if (existing.isPresent()) {
            TeacherRequest req = existing.get();
            return switch (req.getStatus()) {
                case "PENDING"   -> throw new IllegalStateException(
                        "You have already applied and your application is pending.");
                case "ACCEPTED", "APPROVED"  -> throw new IllegalStateException(
                        "You have already been approved by this partner.");
                case "REJECTED" -> {
                    // Cho phép apply lại sau khi bị reject
                    req.setStatus("PENDING");
                    req.setSentAt(java.time.LocalDateTime.now());
                    req.setRespondedAt(null);
                    yield requestRepository.save(req);
                }
                default -> throw new IllegalStateException("Unknown application status.");
            };
        }

        // Tạo mới
        TeacherRequest newApplication = TeacherRequest.builder()
                .requestType(RequestType.APPLICATION)
                .teacherId(teacherId)
                .partnerId(partnerId)
                .status("PENDING")
                .sentAt(java.time.LocalDateTime.now())
                .build();

        return requestRepository.save(newApplication);
    }

    /**
     * Teacher chấp nhận lời mời/kết quả từ Partner — tương đương KidsmoovController.TeacherAccept().
     */
    @Transactional
    public void acceptInvitation(Integer requestId, Integer teacherId, Integer partnerId) {
        TeacherRequest req = requestRepository
                .findByIdAndTeacherIdAndPartnerId(requestId, teacherId, partnerId)
                .orElseThrow(() -> new IllegalArgumentException("Request not found."));

        if ("ACCEPTED".equals(req.getStatus()) || "APPROVED".equals(req.getStatus())) {
            throw new IllegalStateException("You have already accepted this request.");
        }
        if ("REJECTED".equals(req.getStatus())) {
            throw new IllegalStateException("You have already rejected this request.");
        }

        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Teacher not found."));

        if (teacher.getPartnerId() != null) {
            throw new IllegalStateException("You already belong to another partner.");
        }

        req.setStatus("ACCEPTED");
        req.setRespondedAt(java.time.LocalDateTime.now());
        teacher.setPartnerId(req.getPartnerId());

        requestRepository.save(req);
        teacherRepository.save(teacher);

        log.info("Teacher {} accepted request from partner {}", teacherId, partnerId);
    }

    /**
     * Teacher từ chối lời mời — tương đương KidsmoovController.TeacherReject().
     */
    @Transactional
    public void rejectInvitation(Integer requestId, Integer teacherId, Integer partnerId) {
        TeacherRequest req = requestRepository
                .findByIdAndTeacherIdAndPartnerId(requestId, teacherId, partnerId)
                .orElseThrow(() -> new IllegalArgumentException("Request not found."));

        if ("ACCEPTED".equals(req.getStatus()) || "APPROVED".equals(req.getStatus())) {
            throw new IllegalStateException("You have already accepted this request.");
        }
        if ("REJECTED".equals(req.getStatus())) {
            throw new IllegalStateException("You have already rejected this request.");
        }

        req.setStatus("REJECTED");
        req.setRespondedAt(java.time.LocalDateTime.now());
        requestRepository.save(req);

        log.info("Teacher {} rejected request from partner {}", teacherId, partnerId);
    }

    /**
     * Lấy danh sách invitation của Teacher — KidsmoovController.GetTeacherInvitations().
     */
    public List<TeacherRequest> getInvitations(Integer teacherId) {
        return requestRepository.findByTeacherIdOrderBySentAtDesc(teacherId);
    }

    // WHY: Đồng bộ hóa kiểu dữ liệu Integer cho userId.
    public Optional<Teacher> findWithCertificatesByUserId(Integer userId) {
        return teacherRepository.findWithCertificatesByUserId(userId);
    }

    /**
     * Reset mật khẩu cho Teacher — KidsmoovController.ResetPassword() phần Teacher.
     */
    @Transactional
    public void resetPasswordByEmail(String email) {
        Teacher teacher = teacherRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("No account found with this email."));

        User user = userRepository.findById(teacher.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("User account not found."));

        String newPassword = passwordGenerator.generate(10);
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        emailService.sendTeacherPasswordResetEmail(email, user.getUsername(), newPassword);

        log.info("Password reset for teacher: {}", email);
    }

    /**
     * Cập nhật thông tin cơ bản Teacher — từ UpdateTeacherWithFiles().
     */
    @Transactional
    public Teacher updateBasicInfo(Integer teacherId, String degree, boolean isActive,
                                   String fullName, java.time.LocalDate dateOfBirth,
                                   String gender, String phoneNumber, String address) {

        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Teacher not found."));

        teacher.setDegree(degree);
        teacher.setActive(isActive);
        teacher.setFullName(fullName);
        teacher.setDateOfBirth(dateOfBirth);
        teacher.setGender(gender);
        teacher.setPhoneNumber(phoneNumber);
        teacher.setAddress(address);

        return teacherRepository.save(teacher);
    }
}
