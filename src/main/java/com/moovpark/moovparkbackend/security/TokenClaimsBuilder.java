package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.*;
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
 * WHY tách riêng thành Service:
 *   Logic "tìm profile tương ứng với user → đóng gói vào claims" cần query nhiều bảng.
 *   Tách ra để JwtService và AuthService không bị phụ thuộc lẫn nhau (SRP).
 *
 * CLAIMS SCHEMA:
 *   {
 *     "sub":       "username",          // Spring Security subject
 *     "type":      "access|refresh",    // Token type
 *     "role":      "Teacher|Parent|Staff|Partner|Center", // App role
 *     "userId":    "uuid-string",       // User.id
 *     "profileId": 123,                 // Teacher.id | Parent.id | Staff.id | Partner.id
 *     "partnerId": 456,                 // Scope cho multi-tenant isolation
 *     "centerId":  789                  // Scope cho Center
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

    /**
     * Tìm profile của user và đóng gói thành JWT claims.
     *
     * Thứ tự ưu tiên (theo business logic):
     *   1. Staff (web MoovPass portal)
     *   2. Partner / Center (web admin)
     *   3. Teacher (mobile app)
     *   4. Parent (mobile app)
     *
     * Nếu không tìm thấy profile → trả về claims tối thiểu (role = User).
     */
    public Map<String, Object> buildClaims(User user) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", user.getId());

        // 1. Staff
        Optional<Staff> staffOpt = staffRepository.findByUserId(user.getId());
        if (staffOpt.isPresent()) {
            Staff staff = staffOpt.get();
            claims.put("role", "Staff");
            claims.put("profileId", staff.getId());
            claims.put("partnerId", staff.getPartnerId());
            log.debug("Built Staff claims for user: {}", user.getUsername());
            return claims;
        }

        // 2. Partner / Center
        Optional<Partner> partnerOpt = partnerRepository.findByUserId(user.getId());
        if (partnerOpt.isPresent()) {
            Partner partner = partnerOpt.get();
            String role = Boolean.TRUE.equals(partner.getIsCenter()) ? "Center" : "Partner";
            claims.put("role", role);
            claims.put("profileId", partner.getId());
            claims.put("partnerId", partner.getId());
            if (partner.getCenterId() != null) {
                claims.put("centerId", partner.getCenterId());
            }
            log.debug("Built {} claims for user: {}", role, user.getUsername());
            return claims;
        }

        // 3. Teacher
        Optional<Teacher> teacherOpt = teacherRepository.findByUserId(user.getId());
        if (teacherOpt.isPresent()) {
            Teacher teacher = teacherOpt.get();
            claims.put("role", "Teacher");
            claims.put("profileId", teacher.getId());
            if (teacher.getPartnerId() != null) {
                claims.put("partnerId", teacher.getPartnerId());
            }
            log.debug("Built Teacher claims for user: {}", user.getUsername());
            return claims;
        }

        // 4. Parent
        Optional<Parent> parentOpt = parentRepository.findByUserId(user.getId());
        if (parentOpt.isPresent()) {
            Parent parent = parentOpt.get();
            claims.put("role", "Parent");
            claims.put("profileId", parent.getId());
            if (parent.getPartnerId() != null) {
                claims.put("partnerId", parent.getPartnerId());
            }
            log.debug("Built Parent claims for user: {}", user.getUsername());
            return claims;
        }

        // Fallback
        claims.put("role", "User");
        log.warn("No profile found for user: {} — using minimal claims", user.getUsername());
        return claims;
    }
}
