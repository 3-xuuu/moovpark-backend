package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;

public interface TeacherService {
    TeacherInvitation applyToPartner(Integer teacherId, Integer partnerId);
    void acceptInvitation(Integer invitationId, Integer teacherId, Integer partnerId);
    void rejectInvitation(Integer invitationId, Integer teacherId, Integer partnerId);
    List<TeacherInvitation> getInvitations(Integer teacherId);
    Optional<Teacher> findWithCertificatesByUserId(String userId);
    void resetPasswordByEmail(String email);
    Teacher updateBasicInfo(Integer teacherId, String degree, boolean isActive,
                                   String fullName, java.time.LocalDate dateOfBirth,
                                   String gender, String phoneNumber, String address);

}
