package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.request.TalentEmployerRequests.SignupRequest;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.AuthResult;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.EmployerProfile;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.Quota;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentEmployerMember;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.TenantKind;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentEmployerMemberRepository;
import com.moovpark.moovparkbackend.security.JwtService;
import com.moovpark.moovparkbackend.security.TalentEmployerPrincipal;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.TalentAuthService;
import com.moovpark.moovparkbackend.services.impl.TalentAuthServiceImpl;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import com.moovpark.moovparkbackend.utils.PhoneBlindIndex;
import com.moovpark.moovparkbackend.utils.SlugGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Đăng ký / đăng nhập nhà tuyển dụng Talent Lite bằng OTP email (dùng lại máy OTP của ứng viên, TalentAuthService)
 * và hồ sơ tổ chức. docs/TALENT_PLAN.md Phase 1a.
 *
 * <p>WHY {@code noRollbackFor = BusinessException}: mã OTP sai tăng attemptCount rồi ném lỗi; rollback sẽ xoá lần
 * tăng đó và giới hạn 5 lần nhập mất tác dụng. Mọi kiểm tra nghiệp vụ chạy TRƯỚC khi ghi partner/member.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentEmployerService {

    public static final String EMPLOYER_EXISTS = "TALENT_EMPLOYER_EXISTS";
    public static final String EMPLOYER_NOT_FOUND = "TALENT_EMPLOYER_NOT_FOUND";
    public static final String EMPLOYER_SUSPENDED = "TALENT_EMPLOYER_SUSPENDED";
    public static final String PHONE_TAKEN = "TALENT_LITE_PHONE_TAKEN";
    public static final String TAX_CODE_TAKEN = "TALENT_LITE_TAX_CODE_TAKEN";

    private static final int MAX_SLUG_BASE = 90;

    private final TalentAuthService otp;
    private final TalentEmployerMemberRepository members;
    private final PartnerRepository partners;
    private final JobPostRepository jobPosts;
    private final JwtService jwtService;
    private final TalentPosterAccess posterAccess;

    @Value("${app.admin.url:https://admin.moovpark.com}")
    private String adminUrl;

    @Transactional(noRollbackFor = BusinessException.class)
    public AuthResult signup(SignupRequest request) {
        String email = normalizeEmail(request.email());
        otp.checkOtp(email, request.code());

        if (members.findByEmail(email).isPresent()) {
            throw new BusinessException(EMPLOYER_EXISTS, "This email already has a Talent organisation. Log in instead.");
        }
        String phoneHash = phoneHash(request.phone());
        if (phoneHash == null) {
            throw new BusinessException("Please enter a valid phone number.");
        }
        // Một tổ chức thật một hạn mức miễn phí: trùng SĐT / MST với tổ chức Lite khác thì chặn (TALENT_PLAN "Còn mở").
        if (partners.existsTalentLiteByPhoneHash(phoneHash)) {
            throw new BusinessException(PHONE_TAKEN,
                    "This phone number is already used by another Talent organisation. Contact support if this is a mistake.");
        }
        String taxCode = normalizeTaxCode(request.taxCode());
        if (taxCode != null && partners.existsTalentLiteByTaxCode(taxCode)) {
            throw new BusinessException(TAX_CODE_TAKEN,
                    "This tax code is already used by another Talent organisation. Contact support if this is a mistake.");
        }

        Partner org = partners.save(Partner.builder()
                .type(PartnerType.CENTER)
                .tenantKind(TenantKind.TALENT_LITE)
                .orgType(request.orgType())
                .name(request.orgName().trim())
                .slug(uniqueSlug(request.orgName()))
                .email(email)
                .phone(request.phone().trim())
                .litePhoneHash(phoneHash)
                .address(request.address().trim())
                .province(request.province().trim())
                .country(request.country().trim().toUpperCase(Locale.ROOT))
                .taxCode(taxCode)
                .status(PartnerStatus.ACTIVATE)
                .build());
        members.save(TalentEmployerMember.builder()
                .partnerId(org.getId())
                .email(email)
                .emailHash(IdentityBlindIndex.hashOf(email))
                .build());
        otp.consumeOtp(email);

        log.info("Talent Lite signup: partnerId={}, orgType={}, email={}",
                org.getId(), org.getOrgType(), TalentAuthServiceImpl.maskEmail(email));
        return new AuthResult(issueToken(email, org), org.getId(), org.getName());
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public AuthResult login(String rawEmail, String code) {
        String email = normalizeEmail(rawEmail);
        otp.checkOtp(email, code);
        // Mã đúng nhưng chưa có tổ chức: KHÔNG tiêu mã, để FE chuyển sang form đăng ký dùng lại đúng mã này.
        TalentEmployerMember member = members.findByEmail(email)
                .orElseThrow(() -> new BusinessException(EMPLOYER_NOT_FOUND,
                        "No Talent organisation is registered with this email. Sign up first."));
        Partner org = partners.findById(member.getPartnerId())
                // Lite đã nâng cấp lên MoovOS vẫn đăng nhập /employer được (còn dòng talent_employer_members).
                .filter(Partner::isTalentEmployerOrg)
                .orElseThrow(() -> new BusinessException(EMPLOYER_NOT_FOUND,
                        "No Talent organisation is registered with this email. Sign up first."));
        if (org.getStatus() != PartnerStatus.ACTIVATE) {
            throw new BusinessException(EMPLOYER_SUSPENDED, "This organisation has been suspended. Contact support.");
        }
        otp.consumeOtp(email);
        return new AuthResult(issueToken(email, org), org.getId(), org.getName());
    }

    @Transactional(readOnly = true)
    public EmployerProfile me(Integer partnerId) {
        Partner org = partners.findById(partnerId)
                .filter(Partner::isTalentEmployerOrg)
                .orElseThrow(() -> new ResourceNotFoundException("Organisation not found."));
        long active = jobPosts.countByPartnerIdAndStatusIn(partnerId,
                List.of(JobPostStatus.PUBLISHED, JobPostStatus.PENDING_REVIEW));
        return new EmployerProfile(org.getId(), org.getName(), org.getOrgType(), org.getEmail(), org.getPhone(),
                org.getAddress(), org.getProvince(), org.getCountry(), org.getTaxCode(),
                org.getVerifiedAt() != null, org.getVerifiedAt(),
                new Quota(JobPostService.LITE_FREE_ACTIVE_POSTS, active),
                org.getTalentUpgradedAt() != null, posterAccess.usesLiteRules(org),
                org.getTalentUpgradedAt() != null ? TalentEmployerUpgradeService.adminLoginUrl(adminUrl) : null);
    }

    private String issueToken(String email, Partner org) {
        Map<String, Object> claims = Map.of(
                "role", TalentEmployerPrincipal.ROLE,
                "userType", TalentEmployerPrincipal.ROLE,
                "partnerId", org.getId(),
                "email", email);
        return jwtService.generateTokenForSubject(TalentEmployerPrincipal.subjectOf(email), claims);
    }

    private String uniqueSlug(String name) {
        String base = SlugGenerator.toSlug(name);
        if (base == null || base.isBlank()) base = "to-chuc";
        if (base.length() > MAX_SLUG_BASE) base = base.substring(0, MAX_SLUG_BASE);
        String slug = base;
        int suffix = 2;
        while (partners.existsBySlug(slug)) {
            slug = base + "-" + suffix++;
        }
        return slug;
    }

    private static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) throw new BusinessException("Email is required.");
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /** Bỏ khoảng trắng, chữ hoa; rỗng → null. */
    static String normalizeTaxCode(String taxCode) {
        if (taxCode == null) return null;
        String code = taxCode.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        return code.isEmpty() ? null : code;
    }

    /**
     * Băm SĐT để so trùng: "+84 901 234 567", "84901234567" và "0901234567" là một số. null nếu ít hơn 8 chữ số.
     */
    static String phoneHash(String phone) {
        String digits = PhoneBlindIndex.normalize(phone);
        if (digits == null || digits.length() < 8) return null;
        if (digits.startsWith("84") && digits.length() >= 11) digits = "0" + digits.substring(2);
        PhoneBlindIndex index = PhoneBlindIndex.instance();
        // Không bao giờ lưu SĐT trần vào cột hash: context chưa lên thì dừng hẳn.
        if (index == null) throw new IllegalStateException("PhoneBlindIndex is not initialised.");
        return index.hash(digits);
    }
}
