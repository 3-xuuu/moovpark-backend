package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.services.PublicWebsitePolicy;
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
    private final PublicWebsitePolicy publicWebsitePolicy;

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

        // 0b. SYSTEM_ACCOUNTANT — kế toán hệ thống MoovPark (không phải Partner/Staff).
        // WHY tách block riêng thay vì nhét chung SYSTEM_ADMIN?
        //   SYSTEM_ACCOUNTANT là user thuần (giống SystemAdmin: không có Partner/Staff
        //   profile) nhưng role="SystemAccountant" để FE route về đúng menu hẹp (chỉ
        //   Invoices) và BE @PreAuthorize phân biệt được với admin toàn quyền.
        if (user.getRoles().contains(UserRole.SYSTEM_ACCOUNTANT)) {
            claims.put("role", "SystemAccountant");
            claims.put("profileId", user.getId());
            claims.put("partnerId", 0);
            return claims;
        }

        // 0c. SYSTEM_SALES — sales hệ thống MoovPark, quản lý investment/deal portal
        // (KHÁC role SALES = staff tenant, khai báo dưới nhánh Staff bên dưới).
        // Cùng dạng user thuần như SystemAccountant — không Partner/Staff profile.
        if (user.getRoles().contains(UserRole.SYSTEM_SALES)) {
            claims.put("role", "SystemSales");
            claims.put("profileId", user.getId());
            claims.put("partnerId", 0);
            return claims;
        }

        // 0d. SYSTEM_MARKETING — marketing hệ thống MoovPark, dùng CRM email (/api/admin/crm/**).
        // WHY block riêng thay vì gộp SystemSales: FE route theo claim "role" để chọn menu hẹp
        //   (chỉ CRM), và BE @PreAuthorize cần phân biệt MKT (gửi hàng loạt) với sales (đổi giai đoạn bán).
        // Cùng dạng user thuần như SystemSales — không Partner/Staff profile.
        if (user.getRoles().contains(UserRole.SYSTEM_MARKETING)) {
            claims.put("role", "SystemMarketing");
            claims.put("profileId", user.getId());
            claims.put("partnerId", 0);
            return claims;
        }

        // 1. Staff (Nhân viên trong Partner)
        Optional<Staff> staffOpt = staffRepository.findByUserId(user.getId());
        if (staffOpt.isPresent()) {
            Staff staff = staffOpt.get();
            claims.put("role", "Staff");
            claims.put("staffRole", staff.getRole().name()); // RECEPTION, ACADEMIC, SALES, GATE_SCANNER
            claims.put("profileId", staff.getId());
            claims.put("partnerId", staff.getPartnerId());
            // Staff thuoc 1 root tenant (CENTER/COMPLEX). rootType cho FE gate cac
            // feature subdomain (Guest Orders/Consultations/Event...) — chi cay COMPLEX co.
            Partner staffPartner = staff.getPartner() != null
                    ? staff.getPartner()
                    : partnerRepository.findById(staff.getPartnerId()).orElse(null);
            // Staff permissions such as root payroll depend on where the account is
            // attached, not only on staffRole. Keep admin UI aligned with CallerContext.
            claims.put("isRootNode", staffPartner != null && staffPartner.getParentId() == null);
            if (staffPartner != null
                    && staffPartner.getParentId() != null
                    && staffPartner.getDelegatedCapabilities() != null
                    && !staffPartner.getDelegatedCapabilities().isEmpty()) {
                claims.put("delegatedCaps",
                        staffPartner.getDelegatedCapabilities().stream().map(Enum::name).toList());
            }
            putOperatedByClaim(claims, staffPartner);
            String staffRootType = resolveRootType(staffPartner);
            if (staffRootType != null) {
                claims.put("rootType", staffRootType);
            }
            putWebsiteClaim(claims, staff.getPartnerId());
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
            // rootType = loai cay tenant (CENTER/COMPLEX). Zone (PARTNER con cua COMPLEX)
            // -> "COMPLEX"; sub-partner cua CENTER -> "CENTER". FE dung de an feature
            // subdomain o cay CENTER (CENTER khong co subdomain rieng).
            String rootType = resolveRootType(partner);
            if (rootType != null) {
                claims.put("rootType", rootType);
            }
            putWebsiteClaim(claims, partner.getId());
            // Branch delegation (Phase 2): chi nhánh con (zone/sub-partner) mang theo
            // tập capability ROOT đã uỷ quyền → FE gate menu/route đồng bộ. Root
            // (parentId == null) không cần claim này vì luôn full quyền.
            if (partner.getParentId() != null
                    && partner.getDelegatedCapabilities() != null
                    && !partner.getDelegatedCapabilities().isEmpty()) {
                claims.put("delegatedCaps",
                        partner.getDelegatedCapabilities().stream().map(Enum::name).toList());
            }
            putOperatedByClaim(claims, partner);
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

    /**
     * Claim {@code hasWebsite}: cây tenant này có website công khai đang hoạt động không.
     *
     * <p><b>WHY claim riêng, không suy từ {@code rootType}:</b> "có website" không còn
     * đồng nghĩa "cây COMPLEX" — CENTER gói Professional mua add-on Website cũng có.
     * Nếu nâng rootType lên COMPLEX như cách làm với Hyper License thì kéo theo cả
     * MoovPass (gate theo cây COMPLEX), là tính năng add-on Website không bán kèm.
     * Edge proxy (FE) chỉ đọc được JWT, nên luật phải có mặt trong token.</p>
     *
     * <p>Chỉ ghi khi {@code true} — thiếu claim = không có website, giống quy ước
     * {@code delegatedCaps} (token nhỏ hơn, FE coi undefined là false). Token cũ phát hành
     * trước claim này vẫn chạy đúng cho cây COMPLEX vì FE fallback theo rootType.</p>
     */
    private void putWebsiteClaim(Map<String, Object> claims, Integer partnerId) {
        if (publicWebsitePolicy.isActiveForNode(partnerId)) {
            claims.put("hasWebsite", true);
        }
    }

    /**
     * Claim {@code operatedBy} (P4.2, docs/ROLE_FUNCTION_MAP.md §11.2): node con do công ty khác
     * vận hành — chi nhánh nhượng quyền / khu cho thuê. Menu và route ở FE (P4.3) đổi theo trục
     * này, và edge proxy chỉ đọc được JWT, nên luật phải có mặt trong token.
     *
     * <p>Chỉ ghi khi {@code THIRD_PARTY} — thiếu claim = đơn vị của root, cùng quy ước với
     * {@code hasWebsite}/{@code delegatedCaps}. Root không bao giờ có claim này (luôn ROOT, V13).</p>
     */
    private static void putOperatedByClaim(Map<String, Object> claims, Partner node) {
        if (node != null && node.getParentId() != null && node.getOperatedBy() == OperatedBy.THIRD_PARTY) {
            claims.put("operatedBy", OperatedBy.THIRD_PARTY.name());
        }
    }

    /**
     * Resolve loai TENANT ROOT (CENTER hoac COMPLEX) ma partner truc thuoc.
     * <ul>
     *   <li>CENTER/COMPLEX -> chinh no.</li>
     *   <li>PARTNER con (zone hoac sub-partner) -> climb len root qua
     *       {@link Partner#resolveTenantRootId()} roi lay type cua root.</li>
     * </ul>
     * <b>WHY:</b> feature subdomain (Guest Orders / Consultations / Event
     * Registrations / Events) chi ton tai o cay COMPLEX (chi COMPLEX + Zone con
     * co subdomain). FE gate menu + route theo rootType de an cac muc nay cho ca
     * cay CENTER (CENTER + sub-partner + staff cua CENTER) — noi khong co data.
     *
     * @return "CENTER" | "COMPLEX" (hoac type goc neu khong climb duoc), null neu partner null.
     */
    private String resolveRootType(Partner partner) {
        if (partner == null) {
            return null;
        }
        PartnerType type = partner.getType();
        if (type == PartnerType.CENTER || type == PartnerType.COMPLEX) {
            return type.name();
        }
        Integer rootId = partner.resolveTenantRootId();
        if (rootId == null || rootId.equals(partner.getId())) {
            return type.name();
        }
        return partnerRepository.findById(rootId)
                .map(p -> p.getType().name())
                .orElse(type.name());
    }
}
