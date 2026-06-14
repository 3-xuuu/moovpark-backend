package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.CustomDomainResponses.CustomDomainInfo;

/**
 * CustomDomainService — quan ly vong doi domain rieng cua tenant.
 *
 * <p>WHY tach khoi {@link TenantService}: TenantService lo branding/slug/landing.
 * Custom domain co orchestration rieng (verify DNS → Vercel → Edge Config) + phu
 * thuoc 3 integration client. Tron vao se vi pham SRP va lam TenantService phinh to.</p>
 *
 * Tat ca method nhan {@code partnerId} (resolve tu JWT o controller) — service
 * tu guard quyen (tenant root + paid plan) truoc khi thao tac.
 */
public interface CustomDomainService {

    /** Trang thai hien tai — UI poll de cap nhat buoc. */
    CustomDomainInfo getInfo(Integer partnerId);

    /**
     * Gan / doi domain. Sinh verify token, chuyen status = PENDING_VERIFICATION,
     * tra ve huong dan DNS (TXT verify + A/CNAME tro edge).
     *
     * @throws com.moovpark.moovparkbackend.exceptions.BusinessException neu format sai,
     *         domain da bi tenant khac chiem, hoac tenant khong du dieu kien (trial/non-root).
     */
    CustomDomainInfo connect(Integer partnerId, String rawDomain);

    /**
     * Xac minh so huu (doc TXT) → add domain vao Vercel → kiem tra DNS/SSL ready.
     * Idempotent: goi nhieu lan an toan; chi tien len buoc tiep khi dieu kien dat.
     * Khi Vercel ready → status = ACTIVE + ghi Edge Config (domain→slug).
     */
    CustomDomainInfo verifyAndActivate(Integer partnerId);

    /** Huy ket noi: xoa Edge Config + go domain khoi Vercel + reset ve NONE. */
    CustomDomainInfo disconnect(Integer partnerId);
}
