package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.FinanceSettings;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Xem {@link FinanceSettingsService}. Guard dùng chung cho 5 chỗ xác nhận tiền
 * (proof confirm/reject, confirm-invoice, guest confirm, event approve có giá, nạp
 * buổi có thu) — trước đợt B mỗi controller tự quyết bằng route role, không cấu
 * hình được theo trung tâm.
 *
 * <p>Guard này chạy SAU role của SecurityConfig, không thay thế: một role không được
 * vào route thì vẫn không vào được dù có trong confirmRoles.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FinanceSettingsServiceImpl implements FinanceSettingsService {

    private final PartnerRepository partnerRepository;
    private final CallerContextService callerContextService;

    @Override
    @Transactional(readOnly = true)
    public FinanceSettings getForTree(Integer partnerId) {
        Partner root = resolveRoot(partnerId);
        FinanceSettings s = root.getFinanceSettings();
        return s == null ? FinanceSettings.defaults()
                : new FinanceSettings(s.effectiveConfirmRoles(), s.effectiveMaxFreeSessionsPerStaff(),
                        s.effectiveMaxDiscountPercentForStaff(), s.sellerProfile());
    }

    @Override
    @Transactional
    public FinanceSettings updateConfirmRoles(Integer rootPartnerId, List<StaffRole> confirmRoles) {
        Partner root = partnerRepository.findById(rootPartnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + rootPartnerId));
        if (root.getParentId() != null) {
            throw new ForbiddenException("Only the root centre may change finance settings.");
        }
        List<StaffRole> roles = confirmRoles == null ? List.of() : confirmRoles.stream().distinct().toList();
        for (StaffRole r : roles) {
            if (!FinanceSettings.CONFIGURABLE_ROLES.contains(r)) {
                throw new BusinessException("Role " + r + " cannot be granted payment confirmation permission.");
            }
        }
        // Giữ nguyên trần buổi miễn phí / trần % giảm giá đang lưu (P0-10/P0-11,
        // Đợt D) — cập nhật confirmRoles không được âm thầm xoá mất 2 cấu hình đó.
        FinanceSettings current = root.getFinanceSettings();
        root.setFinanceSettings(new FinanceSettings(roles,
                current != null ? current.maxFreeSessionsPerStaff() : null,
                current != null ? current.maxDiscountPercentForStaff() : null,
                current != null ? current.sellerProfile() : null));
        partnerRepository.save(root);
        log.info("Finance settings updated: root={}, confirmRoles={}", rootPartnerId, roles);
        return root.getFinanceSettings();
    }

    @Override
    @Transactional(readOnly = true)
    public FinanceSettings.SellerProfile getSellerProfile(Integer partnerId) {
        Partner root = resolveRoot(partnerId);
        FinanceSettings settings = root.getFinanceSettings();
        FinanceSettings.SellerProfile saved = settings != null ? settings.sellerProfile() : null;
        if (saved != null && saved.legalName() != null && !saved.legalName().isBlank()) return saved;
        return new FinanceSettings.SellerProfile(root.getName(), null, root.getAddress(), root.getPhone(),
                root.getEmail(), null);
    }

    @Override
    @Transactional
    public FinanceSettings.SellerProfile updateSellerProfile(Integer rootPartnerId, FinanceSettings.SellerProfile profile) {
        Partner root = partnerRepository.findById(rootPartnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + rootPartnerId));
        if (root.getParentId() != null) throw new ForbiddenException("Only the root centre may change seller profile.");
        String taxCode = profile != null ? clean(profile.taxCode()) : null;
        if (taxCode != null && "VN".equalsIgnoreCase(root.getCountry())
                && !taxCode.matches("^[0-9]{10}(-[0-9]{3})?$")) {
            throw new BusinessException("Invalid Vietnamese tax code.");
        }
        FinanceSettings.SellerProfile cleanProfile = profile == null ? null : new FinanceSettings.SellerProfile(
                clean(profile.legalName()), taxCode, clean(profile.address()), clean(profile.phone()),
                clean(profile.email()), clean(profile.receiptFooter()));
        FinanceSettings current = root.getFinanceSettings() != null ? root.getFinanceSettings() : FinanceSettings.defaults();
        root.setFinanceSettings(new FinanceSettings(current.confirmRoles(), current.maxFreeSessionsPerStaff(),
                current.maxDiscountPercentForStaff(), cleanProfile));
        partnerRepository.save(root);
        return getSellerProfile(rootPartnerId);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean canConfirmPayments(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (ctx.isOwner()) return true;
        if (ctx.role() == null || ctx.isSales()) return false;
        return getForTree(ctx.partnerId()).effectiveConfirmRoles().contains(ctx.role());
    }

    @Override
    @Transactional(readOnly = true)
    public void assertCanConfirmPayments(User user) {
        if (!canConfirmPayments(user)) {
            throw new ForbiddenException(
                    "Your role is not allowed to confirm payments at this centre (finance settings).");
        }
    }

    private Partner resolveRoot(Integer partnerId) {
        Partner p = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));
        Integer rootId = p.resolveTenantRootId();
        if (rootId == null || rootId.equals(p.getId())) return p;
        return partnerRepository.findById(rootId).orElse(p);
    }
}
