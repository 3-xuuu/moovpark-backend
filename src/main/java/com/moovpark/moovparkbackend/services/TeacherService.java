package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.TeacherRequest;

import java.util.List;
import java.util.Optional;

public interface TeacherService {

    TeacherRequest applyToPartner(Integer teacherId, Integer partnerId);

    void acceptInvitation(Integer invitationId, Integer teacherId, Integer partnerId);

    void rejectInvitation(Integer invitationId, Integer teacherId, Integer partnerId);

    List<TeacherRequest> getInvitations(Integer teacherId);

    // WHY: Đồng bộ hóa kiểu dữ liệu Integer cho userId.
    Optional<Teacher> findWithCertificatesByUserId(Integer userId);

    void resetPasswordByEmail(String email);

    Teacher updateBasicInfo(Integer teacherId, String degree, boolean isActive,
                           String fullName, java.time.LocalDate dateOfBirth,
                           String gender, String phoneNumber, String address);
}
