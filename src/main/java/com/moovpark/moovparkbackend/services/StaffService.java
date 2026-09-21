package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.StaffRequests.CreateStaffRequest;
import com.moovpark.moovparkbackend.dto.request.StaffRequests.UpdateStaffRequest;
import com.moovpark.moovparkbackend.dto.response.StaffResponses.StaffSummary;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;

import java.util.List;

public interface StaffService {

    /** {@code caller} quyết định vai trò được gán: chủ trường → mọi vai trò; HR → {@link StaffRole#HR_ASSIGNABLE}. */
    StaffSummary createStaff(CreateStaffRequest request, Integer partnerId, User caller);

    StaffSummary updateStaff(Integer staffId, UpdateStaffRequest request, Integer partnerId, User caller);

    boolean toggleStatus(Integer staffId, Integer partnerId, User caller);

    List<StaffSummary> findByPartnerId(Integer partnerId);

    List<StaffSummary> findByPartnerIdAndRole(Integer partnerId, StaffRole role);
}
