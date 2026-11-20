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
 * Ai được tuyển người trên Talent: khách MoovOS còn add-on TALENT_NETWORK, hoặc tổ chức Talent Lite đang hoạt động
 * (docs/TALENT_PLAN.md Phase 1: Lite được đăng tin mà không cần add-on, theo luật riêng của Lite).
 *
 * <p>Gom một chỗ để trang công khai (danh sách tin, chi tiết, nhà tuyển dụng nổi bật, trang trung tâm), nộp hồ sơ và
 * kanban cùng một luật — trước đây mỗi nơi tự gọi FlexibleAddonService.</p>
 */
@Component
@RequiredArgsConstructor
public class TalentPosterAccess {

    private final FlexibleAddonService addons;
    private final PartnerRepository partners;

    public boolean isLite(Integer partnerId) {
        return partnerId != null && partners.findById(partnerId).map(Partner::isTalentLite).orElse(false);
    }

    /** Lite đang hoạt động, hoặc MoovOS còn add-on Talent. */
    public boolean canRecruit(Partner partner) {
        if (partner.isTalentLite()) return partner.getStatus() == PartnerStatus.ACTIVATE;
        return addons.hasEntitlement(partner.getId(), FlexibleAddonCode.TALENT_NETWORK);
    }

    public boolean canRecruit(Integer partnerId) {
        return partners.findById(partnerId).map(this::canRecruit).orElse(false);
    }

    /** Cổng ghi (đăng tin, kanban): Lite bỏ qua add-on; MoovOS giữ nguyên câu báo "mở Subscription" của add-on. */
    public void assertCanRecruit(Integer partnerId) {
        if (isLite(partnerId)) return;
        addons.assertEntitled(partnerId, FlexibleAddonCode.TALENT_NETWORK);
    }

    /** Gốc tenant được hiện tin công khai: gốc còn add-on + mọi tổ chức Lite đang hoạt động. */
    public Set<Integer> publicPosterRootIds() {
        Set<Integer> ids = new HashSet<>(addons.entitledRootIds(FlexibleAddonCode.TALENT_NETWORK));
        ids.addAll(partners.findActiveTalentLiteIds());
        return ids;
    }
}
