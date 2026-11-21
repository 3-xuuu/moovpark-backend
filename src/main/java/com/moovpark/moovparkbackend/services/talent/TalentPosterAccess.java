package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

/**
 * Ai được tuyển người trên Talent: khách MoovOS còn add-on TALENT_NETWORK, hoặc tổ chức đang áp luật Lite
 * (docs/TALENT_PLAN.md Phase 1: Lite được đăng tin mà không cần add-on, theo luật riêng của Lite).
 *
 * <p>Gom một chỗ để trang công khai (danh sách tin, chi tiết, nhà tuyển dụng nổi bật, trang trung tâm), nộp hồ sơ và
 * kanban cùng một luật — trước đây mỗi nơi tự gọi FlexibleAddonService.</p>
 *
 * <p>"Áp luật Lite" ({@link #usesLiteRules}) là MỘT điều kiện duy nhất: đang là Lite, hoặc đã nâng cấp lên MoovOS mà
 * gói chưa có add-on TALENT_NETWORK ({@code partners.talent_lite_rules}). Có add-on thì luật MoovOS tự thay thế, không cần
 * ai bấm gì; cờ trong DB chỉ được dọn lười khi tổ chức ghi tin / kanban lần sau.</p>
 */
@Component
@RequiredArgsConstructor
public class TalentPosterAccess {

    private final FlexibleAddonService addons;
    private final PartnerRepository partners;

    /** Tổ chức này đang theo luật Talent của Lite (hạn mức 3 tin, duyệt, Credits, liên hệ miễn phí cho người đã ứng tuyển). */
    public boolean usesLiteRules(Partner partner) {
        // Chi nhánh theo luật của trung tâm gốc (cờ nằm ở gốc, add-on cũng tính ở gốc).
        Partner root = partner.getParentId() == null ? partner
                : partners.findById(partner.resolveTenantRootId()).orElse(partner);
        if (root.isTalentLite()) return true;
        return root.isTalentLiteRules() && !addons.hasEntitlement(root.getId(), FlexibleAddonCode.TALENT_NETWORK);
    }

    public boolean isLite(Integer partnerId) {
        return partnerId != null && partners.findById(partnerId).map(this::usesLiteRules).orElse(false);
    }

    /** Lite đang hoạt động (hoặc đã nâng cấp còn luật Lite), hoặc MoovOS còn add-on Talent. */
    public boolean canRecruit(Partner partner) {
        if (usesLiteRules(partner)) return partner.getStatus() == PartnerStatus.ACTIVATE;
        return addons.hasEntitlement(partner.getId(), FlexibleAddonCode.TALENT_NETWORK);
    }

    public boolean canRecruit(Integer partnerId) {
        return partners.findById(partnerId).map(this::canRecruit).orElse(false);
    }

    /**
     * Cổng ghi (đăng tin, kanban): Lite bỏ qua add-on; MoovOS giữ nguyên câu báo "mở Subscription" của add-on. Tổ chức đã nâng
     * cấp mà đã có add-on thì dọn cờ {@code talent_lite_rules} ở đây (chạy trong transaction ghi của người gọi).
     */
    public void assertCanRecruit(Integer partnerId) {
        Partner partner = partners.findById(partnerId).orElse(null);
        if (partner != null && usesLiteRules(partner)) {
            // Bị khoá (SUSPENDED): token cũ vẫn còn hạn cũng không ghi được nữa.
            if (partner.getStatus() != PartnerStatus.ACTIVATE) {
                throw new com.moovpark.moovparkbackend.exceptions.BusinessException(
                        TalentEmployerService.EMPLOYER_SUSPENDED, "This organisation has been suspended. Contact support.");
            }
            return;
        }
        addons.assertEntitled(partnerId, FlexibleAddonCode.TALENT_NETWORK);
        if (partner != null && partner.getParentId() == null && partner.isTalentLiteRules()) {
            partner.setTalentLiteRules(false);
            partners.save(partner);
        }
    }

    /**
     * Gốc tenant được hiện tin công khai: gốc còn add-on + mọi tổ chức Lite đang hoạt động + tổ chức đã nâng cấp còn luật
     * Lite (chưa có add-on nên không nằm trong tập đầu).
     */
    public Set<Integer> publicPosterRootIds() {
        Set<Integer> ids = new HashSet<>(addons.entitledRootIds(FlexibleAddonCode.TALENT_NETWORK));
        ids.addAll(partners.findActiveTalentLiteIds());
        ids.addAll(partners.findActiveTalentLiteRulesIds());
        return ids;
    }
}
