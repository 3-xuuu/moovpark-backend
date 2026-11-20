package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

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

    /** Type có trang public riêng. Chi nhánh xuất hiện TRÊN website của root, không có slug riêng. */
    private static final Set<PartnerType> TENANT_ROOT_TYPES =
            Set.of(PartnerType.CENTER, PartnerType.COMPLEX);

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

    // ═══════════════════ Trang public đang mở hay đã tạm ngưng ═══════════════════
    //
    // WHY ba điều kiện gộp vào MỘT hàm: trước đây luật này nằm rải ở
    // TenantServiceImpl.resolveTenantRoot (404), getPublicAvailability (ACTIVE/SUSPENDED)
    // và... không nằm ở đâu cả trong GuestOrder/Lead/Event/Testimonial. Hệ quả là add-on
    // Website hết hạn thì trang hiện "tạm ngưng" nhưng API vẫn BÁN VÉ được — chỉ cần gọi
    // thẳng POST /api/public/tenants/{slug}/orders. Chính javadoc cũ của
    // getPublicAvailability đã cảnh báo "lệch nhau thì visitor thấy đang hoạt động nhưng
    // mọi endpoint dữ liệu lại 404"; cách duy nhất hết lệch là chỉ có một bản.

    /**
     * Trang public của tenant này có đang mở cho khách không: đúng loại node, gói không
     * phải Trial, và website đang hoạt động.
     *
     * <p>Khác {@link #isActive(Partner)} ở chỗ có thêm luật Trial — dùng cho <b>mọi</b>
     * endpoint public của website, còn {@code isActive} là câu hỏi hẹp "đã mua add-on
     * chưa" mà claim JWT và màn quản trị nội dung cần.</p>
     */
    @Transactional(readOnly = true)
    public boolean isPublicSiteOpen(Partner partner) {
        if (partner == null) return false;
        if (!TENANT_ROOT_TYPES.contains(partner.getType())) return false;
        // Talent Lite không có website MoovOS (slug chỉ dùng cho trang trung tâm trên talent).
        if (partner.isTalentLite()) return false;
        if (partner.isTrialPlan()) return false;
        return isActive(partner);
    }

    /**
     * Resolve slug thành root tenant mà KHÔNG xét website có đang mở hay không. Chỉ dành cho đường vào không nằm trên
     * website của tenant (webhook fanpage / Zalo, đã xác thực bằng chữ ký riêng): add-on Website hết hạn hay đang Trial
     * không được làm mất lead đã trả tiền quảng cáo (A1-02).
     */
    @Transactional(readOnly = true)
    public Partner requireTenantRoot(String slug) {
        Partner partner = partnerRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + slug));
        if (!TENANT_ROOT_TYPES.contains(partner.getType()) || partner.isTalentLite()) {
            throw new ResourceNotFoundException("Tenant not found: " + slug);
        }
        return partner;
    }

    /**
     * Resolve slug cho một endpoint public và **từ chối khi website đang tạm ngưng**.
     *
     * <p>Mọi flow public khởi đầu bằng slug đi qua đây: trang tenant, khoá học, giáo viên,
     * landing, vé cổng, đặt vé, form tư vấn, form nhượng quyền. Nhờ vậy "đã ngừng trả tiền
     * thì ngừng bán" là một luật, không phải bảy bản sao.</p>
     *
     * <p><b>WHY 404 chứ không 403:</b> với khách vô danh, tenant tạm ngưng phải trông giống
     * "không có trang này", không phải "có nhưng bạn không được vào". Trang "tạm ngưng" mà
     * khách thấy do {@code /availability} quyết định — endpoint đó CỐ Ý vẫn mở, vì nó chính
     * là thứ nói cho FE biết phải hiện trang tạm ngưng.</p>
     */
    @Transactional(readOnly = true)
    public Partner requireOpenPublicSite(String slug) {
        Partner partner = partnerRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + slug));
        if (!TENANT_ROOT_TYPES.contains(partner.getType())) {
            throw new ResourceNotFoundException("Tenant not found: " + slug);
        }
        if (!isPublicSiteOpen(partner)) {
            throw new ResourceNotFoundException("Tenant not available: " + slug);
        }
        return partner;
    }

    /**
     * Như {@link #requireOpenPublicSite(String)} nhưng cho flow public khởi đầu bằng ID
     * thay vì slug (đăng ký sự kiện theo {@code eventId}, gửi đánh giá theo
     * {@code partnerId}): leo lên root của node rồi xét cùng luật.
     */
    @Transactional(readOnly = true)
    public void requireOpenPublicSiteForNode(Integer partnerId) {
        Partner node = partnerId == null ? null : partnerRepository.findById(partnerId).orElse(null);
        if (node == null) {
            throw new ResourceNotFoundException("Tenant not found: " + partnerId);
        }
        Integer rootId = node.resolveTenantRootId();
        Partner root = rootId == null || rootId.equals(node.getId())
                ? node
                : partnerRepository.findById(rootId).orElse(null);
        if (!isPublicSiteOpen(root)) {
            throw new ResourceNotFoundException("Tenant not available: " + partnerId);
        }
    }
}
