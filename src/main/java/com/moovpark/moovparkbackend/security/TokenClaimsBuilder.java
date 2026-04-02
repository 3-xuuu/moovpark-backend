package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * TokenClaimsBuilder — xây dựng custom JWT claims theo role.
 *
 * CLAIMS SCHEMA:
 *   {
 *     "sub":       "username",          // Spring Security subject
 *     "role":      "Teacher|Parent|Staff|Partner|Center", 
 *     "userId":    123,                 // User.id (Integer)
 *     "profileId": 456,                 // Teacher.id | Parent.id | Staff.id | Partner.id
 *     "partnerId": 789                  // Scope cho multi-tenant isolation
 *   }
 */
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

        // 1. Staff (Vận hành hệ thống MoovPass)
        Optional<Staff> staffOpt = staffRepository.findByUserId(user.getId());
        if (staffOpt.isPresent()) {
            Staff staff = staffOpt.get();
            claims.put("role", "Staff");
            claims.put("profileId", staff.getId());
            claims.put("partnerId", staff.getPartnerId());
            return claims;
        }

        // 2. Partner (Đối tác học viện/trung tâm)
        Optional<Partner> partnerOpt = partnerRepository.findByUserId(user.getId());
        if (partnerOpt.isPresent()) {
            Partner partner = partnerOpt.get();
            String role = partner.getType() == PartnerType.CENTER ? "Center" : "Partner";
            claims.put("role", role);
            claims.put("profileId", partner.getId());
            claims.put("partnerId", partner.getId());
            return claims;
        }

        // 3. Teacher (Mobile App)
        Optional<Teacher> teacherOpt = teacherRepository.findByUserId(user.getId());
        if (teacherOpt.isPresent()) {
            Teacher teacher = teacherOpt.get();
            claims.put("role", "Teacher");
            claims.put("profileId", teacher.getId());
            claims.put("partnerId", teacher.getPartnerId());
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
