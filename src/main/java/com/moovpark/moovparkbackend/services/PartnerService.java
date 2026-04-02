package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Wallet;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.dto.request.PartnerRequests;

import java.util.List;

public interface PartnerService {
    Partner addSubPartner(String email, String name, String phone, Integer parentPartnerId);

    Partner updateStatus(Integer partnerId, PartnerStatus newStatus);

    List<Partner> findSiblingPartners(Integer parentId, Integer excludePartnerId);

    List<Partner> findActiveNonTrialPartners();

    Partner findByUserId(Integer userId);

    Wallet getOrCreateWallet(Integer partnerId);

    record RegistrationResult(String userId, Integer partnerId) {}

    RegistrationResult register(PartnerRequests.RegisterWithFileRequest request);

    RegistrationResult createPartnerAccount(PartnerRequests.RegisterRequest request);
}
