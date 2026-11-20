package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.UpgradeResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.PartnerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Nâng tổ chức Talent Lite lên MoovOS giữ nguyên dữ liệu (docs/TALENT_PLAN.md Phase 1). Không có luồng đăng ký song song:
 * việc tạo chủ sở hữu, gói Trial và chi nhánh đầu tiên do {@link PartnerService#upgradeTalentLiteToCenter} làm, dùng lại đúng
 * bộ phận của đăng ký trung tâm MoovOS. Partner giữ nguyên id nên tin tuyển, hồ sơ ứng tuyển và ví Credits không bị chạm.
 *
 * <p>Một transaction: lỗi ở đâu thì không còn User / chi nhánh / đổi tenant_kind nào, và thư mật khẩu (gửi AFTER_COMMIT) không đi ra.
 * Gọi lại sau khi đã nâng cấp trả cùng kết quả, không tạo gì thêm. Không gộp tài khoản tự động: email đã thuộc một User
 * MoovOS thì từ chối, khách tự đăng nhập MoovOS và nhờ hỗ trợ liên kết.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentEmployerUpgradeService {

    public static final String EMAIL_IN_USE = "TALENT_UPGRADE_EMAIL_IN_USE";

    private final PartnerRepository partners;
    private final UserRepository users;
    private final PartnerService partnerService;

    @Value("${app.admin.url:https://admin.moovpark.com}")
    private String adminUrl;

    @Transactional
    public UpgradeResult upgrade(Integer partnerId, String ownerName) {
        // Khoá dòng tổ chức: hai lần bấm đồng thời không cùng tạo chủ sở hữu.
        Partner org = partners.lockById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Organisation not found."));
        if (org.getTalentUpgradedAt() != null) {
            return result(org, true);
        }
        if (!org.isTalentLite()) {
            throw new BusinessException("Only Talent Lite organisations can be upgraded to MoovOS.");
        }
        if (org.getStatus() != PartnerStatus.ACTIVATE) {
            throw new BusinessException("This organisation is not active. Contact support.");
        }
        String email = org.getEmail();
        if (email == null || email.isBlank()) {
            throw new BusinessException("This organisation has no email to create the MoovOS account with. Contact support.");
        }
        // Email đã là User hoặc chủ một partner MoovOS khác: không gộp tự động (hai tài khoản có thể là hai tổ chức khác nhau).
        if (users.existsByEmail(email) || partners.existsByEmailAndIdNot(email, partnerId)) {
            throw new BusinessException(EMAIL_IN_USE,
                    "This email already belongs to a MoovOS account. Log in to MoovOS with it and ask support to link your Talent organisation.");
        }
        partnerService.upgradeTalentLiteToCenter(partnerId, ownerName.trim());
        log.info("Talent Lite upgrade done: partnerId={}", partnerId);
        return result(org, false);
    }

    private UpgradeResult result(Partner org, boolean already) {
        return new UpgradeResult(org.getId(), already, org.getEmail(), adminLoginUrl(adminUrl));
    }

    /** Trang đăng nhập MoovOS (admin.moovpark.com/admin/login). */
    static String adminLoginUrl(String adminBaseUrl) {
        String base = adminBaseUrl.endsWith("/") ? adminBaseUrl.substring(0, adminBaseUrl.length() - 1) : adminBaseUrl;
        return base + "/admin/login";
    }
}
