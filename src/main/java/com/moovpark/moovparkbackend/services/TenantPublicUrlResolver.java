package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.CustomDomainStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Base URL trang public của 1 tenant — domain riêng nếu đã ACTIVE, ngược lại
 * subdomain {slug}.{base-domain}.
 *
 * <p><b>WHY component dùng chung thay vì mỗi service tự ghép chuỗi?</b> Cùng 1
 * URL (vd trang xem vé) đang được dựng ở NHIỀU chỗ cho cùng 1 đơn — redirect
 * sau thanh toán và link trong email xác nhận. Mỗi nơi tự ghép nghĩa là khách
 * có thể được trả về domain riêng nhưng email lại trỏ subdomain, cho đúng cùng
 * một cái vé. Gom về 1 chỗ để quy tắc chọn domain chỉ tồn tại 1 bản.</p>
 *
 * <p><b>WHY chỉ ACTIVE mới dùng customDomain?</b> Các trạng thái khác
 * (PENDING_VERIFICATION / VERIFYING_DNS / FAILED) nghĩa là DNS chưa trỏ về
 * hoặc Vercel chưa cấp SSL — domain đó CHƯA phục vụ được. Trả khách về đó ngay
 * sau khi họ vừa trả tiền là đẩy họ vào trang chết. Subdomain luôn sống nên là
 * đích an toàn cho mọi trạng thái còn lại. Xem {@link CustomDomainStatus}.</p>
 *
 * <p><b>Lưu ý chiều tra cứu:</b> đây là slug→domain (đọc thẳng
 * {@code Partner.customDomain}), KHÁC chiều domain→slug mà middleware FE cần —
 * chiều đó nằm ở Vercel Edge Config, backend không có.</p>
 */
@Component
@Slf4j
public class TenantPublicUrlResolver {

    @Value("${app.tenant.base-domain:}")
    private String tenantBaseDomain;

    @Value("${app.tenant.scheme:https}")
    private String tenantScheme;

    /**
     * @param partner tenant sở hữu trang public. Null → trả null (caller tự
     *                quyết bỏ link hay dùng fallback khác, KHÔNG dựng URL rác).
     * @return vd {@code https://kidsacademy.com} hoặc {@code https://hcm1.moovpark.com},
     *         KHÔNG có "/" cuối. Null nếu thiếu dữ liệu để dựng URL hợp lệ.
     */
    public String baseUrl(Partner partner) {
        if (partner == null) return null;

        if (partner.getCustomDomainStatus() == CustomDomainStatus.ACTIVE
                && partner.getCustomDomain() != null && !partner.getCustomDomain().isBlank()) {
            return "%s://%s".formatted(tenantScheme, partner.getCustomDomain().trim());
        }

        String slug = partner.getSlug();
        if (slug == null || slug.isBlank() || tenantBaseDomain == null || tenantBaseDomain.isBlank()) {
            log.warn("Không dựng được URL public cho partner {}: thiếu slug hoặc app.tenant.base-domain",
                    partner.getId());
            return null;
        }
        return "%s://%s.%s".formatted(tenantScheme, slug, tenantBaseDomain);
    }
}
