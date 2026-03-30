package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;

public interface PartnerService {
    Partner addPartnerUnderCenter(String email, String centerName,
                                         String phone, Integer currentPartnerId);
    Partner updateStatus(Integer partnerId, PartnerStatus newStatus);
    List<Partner> findSiblingPartners(Integer centerId, Integer excludePartnerId);
    List<Partner> findActiveNonTrialPartners();
    Partner findByUserId(String userId);
    Wallet getOrCreateWallet(Integer partnerId);

    record RegistrationResult(String userId, Integer partnerId) {}
    RegistrationResult register(com.moovpark.moovparkbackend.dto.request.PartnerRequests.RegisterWithFileRequest request);
    RegistrationResult createPartnerAccount(com.moovpark.moovparkbackend.dto.request.PartnerRequests.RegisterRequest request);

}
