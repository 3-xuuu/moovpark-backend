package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import com.moovpark.moovparkbackend.services.TeacherService;

import com.moovpark.moovparkbackend.models.*;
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
    private final TeacherInvitationRepository invitationRepository;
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
     *  5. Chưa apply → tạo mới TeacherApplication (dùng TeacherInvitation entity)
     */
    @Transactional
    public TeacherInvitation applyToPartner(Integer teacherId, Integer partnerId) {
        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Teacher not found."));

        // Teacher đã gắn với partner khác → không cho apply
        if (teacher.getPartnerId() != null && !teacher.getPartnerId().equals(partnerId)) {
            throw new IllegalStateException("You are already associated with another partner.");
        }

        // BUG 5 FIX: Dùng findByTeacherIdAndPartnerId thay vì findByIdAndTeacherIdAndPartnerId
        // (invitationId ≠ teacherId — query cũ truyền sai tham số)
        Optional<TeacherInvitation> existing = invitationRepository
                .findByTeacherIdAndPartnerId(teacherId, partnerId);

        // "Pending/Approved/Rejected" status logic
        if (existing.isPresent()) {
            TeacherInvitation inv = existing.get();
            return switch (inv.getStatus()) {
                case "PENDING"   -> throw new IllegalStateException(
                        "You have already applied and your application is pending.");
                case "ACCEPTED"  -> throw new IllegalStateException(
                        "You have already been approved by this partner.");
                case "REJECTED" -> {
                    // Cho phép apply lại sau khi bị reject — tương đương C# re-apply branch
                    inv.setStatus("PENDING");
                    inv.setSentAt(java.time.LocalDateTime.now());
                    inv.setRespondedAt(null);
                    yield invitationRepository.save(inv);
                }
                default -> throw new IllegalStateException("Unknown application status.");
            };
        }

        // Tạo mới
        TeacherInvitation newApplication = TeacherInvitation.builder()
                .teacherId(teacherId)
                .partnerId(partnerId)
                .status("PENDING")
                .sentAt(java.time.LocalDateTime.now())
                .build();

        return invitationRepository.save(newApplication);
    }

    /**
     * Teacher chấp nhận lời mời từ Partner — tương đương KidsmoovController.TeacherAccept().
     *
     * Business rules:
     *  1. Invitation phải ở trạng thái chưa xử lý (không phải Accepted/Rejected)
     *  2. Teacher chưa thuộc partner nào
     *  3. Cập nhật invitation.Status = Accepted + teacher.PartnerId
     */
    @Transactional
    public void acceptInvitation(Integer invitationId, Integer teacherId, Integer partnerId) {
        TeacherInvitation invitation = invitationRepository
                .findByIdAndTeacherIdAndPartnerId(invitationId, teacherId, partnerId)
                .orElseThrow(() -> new IllegalArgumentException("Invitation not found."));

        if ("ACCEPTED".equals(invitation.getStatus())) {
            throw new IllegalStateException("You have already accepted this invitation.");
        }
        if ("REJECTED".equals(invitation.getStatus())) {
            throw new IllegalStateException("You have already rejected this invitation.");
        }

        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Teacher not found."));

        if (teacher.getPartnerId() != null) {
            throw new IllegalStateException("You already belong to another partner.");
        }

        invitation.setStatus("ACCEPTED");
        invitation.setRespondedAt(java.time.LocalDateTime.now());
        teacher.setPartnerId(invitation.getPartnerId());

        invitationRepository.save(invitation);
        teacherRepository.save(teacher);

        log.info("Teacher {} accepted invitation from partner {}", teacherId, partnerId);
    }

    /**
     * Teacher từ chối lời mời — tương đương KidsmoovController.TeacherReject().
     */
    @Transactional
    public void rejectInvitation(Integer invitationId, Integer teacherId, Integer partnerId) {
        TeacherInvitation invitation = invitationRepository
                .findByIdAndTeacherIdAndPartnerId(invitationId, teacherId, partnerId)
                .orElseThrow(() -> new IllegalArgumentException("Invitation not found."));

        if ("ACCEPTED".equals(invitation.getStatus())) {
            throw new IllegalStateException("You have already accepted this invitation.");
        }
        if ("REJECTED".equals(invitation.getStatus())) {
            throw new IllegalStateException("You have already rejected this invitation.");
        }

        invitation.setStatus("REJECTED");
        invitation.setRespondedAt(java.time.LocalDateTime.now());
        invitationRepository.save(invitation);

        log.info("Teacher {} rejected invitation from partner {}", teacherId, partnerId);
    }

    /**
     * Lấy danh sách invitation của Teacher — KidsmoovController.GetTeacherInvitations().
     */
    public List<TeacherInvitation> getInvitations(Integer teacherId) {
        return invitationRepository.findByTeacherIdOrderBySentAtDesc(teacherId);
    }

    /**
     * Lấy Teacher theo UserId (username) — KidsmoovController.GetTeacherByUserId().
     * Include Certificates — dùng @EntityGraph trong repository.
     */
    public Optional<Teacher> findWithCertificatesByUserId(String userId) {
        return teacherRepository.findWithCertificatesByUserId(userId);
    }

    /**
     * Reset mật khẩu cho Teacher — KidsmoovController.ResetPassword() phần Teacher.
     *
     * Business rules:
     *  1. Tìm Teacher theo email
     *  2. Tìm User theo UserId
     *  3. Sinh mật khẩu mới → encode → save
     *  4. Gửi email async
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
