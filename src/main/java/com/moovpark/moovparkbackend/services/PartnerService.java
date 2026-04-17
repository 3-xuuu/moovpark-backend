package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.PartnerRequests.*;
import com.moovpark.moovparkbackend.dto.response.PartnerResponses.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * PartnerService — Business logic cho Partner Aggregate Root.
 * Trả về DTO, KHÔNG trả entity.
 */
public interface PartnerService {

    // --- Registration ---

    RegistrationResult register(RegisterWithFileRequest request);

    RegistrationResult createPartnerAccount(RegisterRequest request);

    // --- Hierarchy ---

    SubPartnerCreated addSubPartner(AddPartnerRequest request, Integer parentPartnerId);

    List<PartnerSummary> findSiblingPartners(Integer parentId, Integer excludePartnerId);

    List<PartnerSummary> findChildPartners(Integer parentId);

    List<ChildPartnerSummary> getChildPartnersWithStats(Integer parentId);

    // --- CRUD ---

    PartnerDetail findById(Integer partnerId);

    PartnerDetail findByUserId(Integer userId);

    PartnerDetail updateProfile(Integer partnerId, UpdateProfileRequest request,
                                MultipartFile avatar, MultipartFile cover, MultipartFile image);

    boolean isProfileCompleted(Integer partnerId);

    // --- Status ---

    StatusUpdated updateStatus(Integer partnerId, String newStatus);

    // --- Query ---

    List<PartnerSummary> findActiveNonTrialPartners();

    // --- System Admin: Centers ---

    List<CenterSystemSummary> getSystemCenters();

    CenterSystemDetail getSystemCenterDetail(Integer centerId);

    StatusUpdated updateCenterSystemStatus(Integer centerId, String status);

    // --- System Admin: Partners ---

    List<PartnerSystemSummary> getSystemPartners();

    PartnerSystemDetail getSystemPartnerDetail(Integer partnerId);

    PartnerSystemOverview getSystemPartnerOverview();

    // --- System Admin: Complexes ---

    List<ComplexSystemSummary> getSystemComplexes();

    ComplexSystemOverview getSystemComplexOverview();

    RegistrationResult createComplex(RegisterRequest request);
}

