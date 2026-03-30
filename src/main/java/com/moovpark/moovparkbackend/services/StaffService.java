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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface StaffService {
    Staff createStaff(String fullName, String email, String phone,
                             String position, Integer partnerMoovPassId, Integer partnerId);
    Staff updateStaff(Integer staffId, Integer ownerPartnerMoovPassId,
                             String fullName, String email, String phone,
                             String position, boolean isActive);
    boolean toggleStatus(Integer staffId, Integer ownerPartnerMoovPassId);
    List<Staff> findByPartnerMoovPassId(Integer partnerMoovPassId);
    Optional<Staff> findActiveByUserId(String userId);

}
