package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class TokenClaimsBuilder {

    private final TeacherRepository teacherRepository;
    private final ParentRepository parentRepository;
    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;

    public Map<String, Object> buildClaims(User user) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", user.getId());

        // 0. SYSTEM_ADMIN — user có role SYSTEM_ADMIN
        if (user.getRoles().contains(UserRole.SYSTEM_ADMIN)) {
            // Kiểm tra xem user có phải là Partner/Staff không
            // Nếu KHÔNG phải → là SYSTEM_ADMIN thật (MoovPark Admin)
            boolean isPartner = partnerRepository.findByUserId(user.getId()).isPresent();
            boolean isStaff = staffRepository.findByUserId(user.getId()).isPresent();
            if (!isPartner && !isStaff) {
                claims.put("role", "SystemAdmin");
                claims.put("profileId", user.getId());
                claims.put("partnerId", 0);
                return claims;
            }
        }

        // 1. Staff (Nhân viên trong Partner)
        Optional<Staff> staffOpt = staffRepository.findByUserId(user.getId());
        if (staffOpt.isPresent()) {
            Staff staff = staffOpt.get();
            claims.put("role", "Staff");
            claims.put("staffRole", staff.getRole().name()); // RECEPTION, ACADEMIC, SALES, GATE_SCANNER
            claims.put("profileId", staff.getId());
            claims.put("partnerId", staff.getPartnerId());
            if (staff.getPartner() != null && staff.getPartner().getPlanName() != null) {
                claims.put("planName", staff.getPartner().getPlanName());
            } else {
                claims.put("planName", "TRIAL");
            }
            return claims;
        }

        // 2. Partner / Center / Complex (Đối tác / Trung tâm chuỗi / Tổ hợp)
        Optional<Partner> partnerOpt = partnerRepository.findByUserId(user.getId());
        if (partnerOpt.isPresent()) {
            Partner partner = partnerOpt.get();
            String role;
            if (partner.getType() == PartnerType.CENTER) {
                role = "Center";
            } else if (partner.getType() == PartnerType.COMPLEX) {
                role = "Complex";
            } else {
                role = "Partner";
            }
            claims.put("role", role);
            claims.put("profileId", partner.getId());
            claims.put("partnerId", partner.getId());
            claims.put("planName", partner.getPlanName() != null ? partner.getPlanName() : "TRIAL");
            return claims;
        }

        // 3. Teacher (Mobile App)
        Optional<Teacher> teacherOpt = teacherRepository.findByUserId(user.getId());
        if (teacherOpt.isPresent()) {
            Teacher teacher = teacherOpt.get();
            claims.put("role", "Teacher");
            claims.put("profileId", teacher.getId());
            // WHY: JWT giu key "partnerId" cho mobile contract (compat). Value = rootTenantId
            // (Complex/Center) sau V20260514 — co nghia "tenant cua teacher".
            claims.put("partnerId", teacher.getRootTenantId());
            return claims;
        }

        // 4. Parent (Mobile App)
        Optional<Parent> parentOpt = parentRepository.findByUserId(user.getId());
        if (parentOpt.isPresent()) {
            Parent parent = parentOpt.get();
            claims.put("role", "Parent");
            claims.put("profileId", parent.getId());
            claims.put("partnerId", parent.getPartnerId());
            return claims;
        }

        // Fallback
        claims.put("role", "User");
        return claims;
    }
}
