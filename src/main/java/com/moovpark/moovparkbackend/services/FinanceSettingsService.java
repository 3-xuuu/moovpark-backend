package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.FinanceSettings;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;

import java.util.List;

/**
 * Cấu hình tài chính cấp ROOT (COLLECTION_HUB_PLAN đợt B) — hiện chỉ "role staff nào
 * được bấm đã nhận tiền". Zone đọc theo root.
 */
public interface FinanceSettingsService {

    /** Settings hiệu lực của cây chứa partnerId (root hoặc zone) — không bao giờ null. */
    FinanceSettings getForTree(Integer partnerId);

    /** Root cập nhật. Chỉ nhận role trong {@link FinanceSettings#CONFIGURABLE_ROLES}. */
    FinanceSettings updateConfirmRoles(Integer rootPartnerId, List<StaffRole> confirmRoles);

    FinanceSettings.SellerProfile getSellerProfile(Integer partnerId);

    FinanceSettings.SellerProfile updateSellerProfile(Integer rootPartnerId, FinanceSettings.SellerProfile profile);

    /** Caller này có được xác nhận tiền không (chủ luôn được; staff theo confirmRoles; SALES không). */
    boolean canConfirmPayments(User user);

    /** Ném ForbiddenException khi {@link #canConfirmPayments} = false. */
    void assertCanConfirmPayments(User user);
}
