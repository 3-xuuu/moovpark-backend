package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Staff;
import java.util.List;
import java.util.Optional;

public interface StaffService {
    Staff createStaff(String fullName, String email, String phone,
                             String position, Integer partnerId);
                             
    Staff updateStaff(Integer staffId, Integer ownerPartnerId,
                             String fullName, String email, String phone,
                             String position, boolean isActive);
                             
    boolean toggleStatus(Integer staffId, Integer ownerPartnerId);
    
    List<Staff> findByPartnerId(Integer partnerId);
    
    Optional<Staff> findActiveByUserId(Integer userId);
}
