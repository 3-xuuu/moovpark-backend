package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.StaffRequests.CreateStaffRequest;
import com.moovpark.moovparkbackend.dto.request.StaffRequests.UpdateStaffRequest;
import com.moovpark.moovparkbackend.dto.response.StaffResponses.StaffSummary;
import com.moovpark.moovparkbackend.models.enums.StaffRole;

import java.util.List;

public interface StaffService {

    StaffSummary createStaff(CreateStaffRequest request, Integer partnerId);

    StaffSummary updateStaff(Integer staffId, UpdateStaffRequest request, Integer partnerId);

    boolean toggleStatus(Integer staffId, Integer partnerId);

    List<StaffSummary> findByPartnerId(Integer partnerId);

    List<StaffSummary> findByPartnerIdAndRole(Integer partnerId, StaffRole role);
}
