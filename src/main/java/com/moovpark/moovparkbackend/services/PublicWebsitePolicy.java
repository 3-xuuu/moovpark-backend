package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Nguồn sự thật DUY NHẤT cho câu hỏi "cây tenant này có website công khai đang
 * hoạt động không" — dùng chung cho trang public, quản trị nội dung trang, gán
 * subdomain và claim {@code hasWebsite} trong JWT.
 *
 * <p><b>WHY tách component riêng (bài học L13, docs/ROLE_FUNCTION_MAP.md):</b>
 * luật này từng nằm ở 2 nơi lệch nhau. {@code TenantServiceImpl.canHaveTenantPage}
 * chỉ xét loại tenant/tên gói (COMPLEX | CENTER Hyper), còn
 * {@code CustomDomainServiceImpl} xét entitlement add-on. Kết quả: CENTER gói
 * Professional mua add-on "Website + Custom Domain" kết nối được domain nhưng trang
 * public trả 404 và không sửa được nội dung — trả tiền mà không dùng được.
 * {@code TokenClaimsBuilder} (tầng security) cũng cần đúng luật này; inject cả
 * {@code TenantServiceImpl} (~20 dependency) vào đó là kéo quá nhiều bean vào
 * security layer, nên tách thành component nhỏ chỉ phụ thuộc 2 thứ.</p>
 *
 * <p><b>Luật:</b></p>
 * <ul>
 *   <li>COMPLEX → luôn có (website là sản phẩm lõi của tổ hợp).</li>
 *   <li>CENTER → có khi entitlement {@link FlexibleAddonCode#WEBSITE_CUSTOM_DOMAIN}
 *       còn hiệu lực. Gói Hyper License đã GỒM SẴN add-on này
 *       ({@code FlexibleAddonServiceImpl.includedByPlan}); gói Professional phải mua.
 *       {@code hasEntitlement} cũng trả false khi gói chính hết hạn/Trial.</li>
 *   <li>Chi nhánh (PARTNER) → theo root của nó.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class PublicWebsitePolicy {

    private final PartnerRepository partnerRepository;
    private final FlexibleAddonService flexibleAddonService;

    /**
     * Website của tenant root này có đang hoạt động không.
     *
     * @param root partner là CENTER hoặc COMPLEX. Loại khác (chi nhánh) → false —
     *             caller có node bất kỳ thì dùng {@link #isActiveForNode(Integer)}.
     */
    @Transactional(readOnly = true)
    public boolean isActive(Partner root) {
        if (root == null) return false;
        if (root.getType() == PartnerType.COMPLEX) return true;
        return root.getType() == PartnerType.CENTER
                && flexibleAddonService.hasEntitlement(root.getId(), FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN);
    }

    /** Như {@link #isActive(Partner)} nhưng nhận node bất kỳ — chi nhánh leo lên root. */
    @Transactional(readOnly = true)
    public boolean isActiveForNode(Integer partnerId) {
        if (partnerId == null) return false;
        Partner node = partnerRepository.findById(partnerId).orElse(null);
        if (node == null) return false;
        Integer rootId = node.resolveTenantRootId();
        if (rootId == null || rootId.equals(node.getId())) return isActive(node);
        return partnerRepository.findById(rootId).map(this::isActive).orElse(false);
    }
}
