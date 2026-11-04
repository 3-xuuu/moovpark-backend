package com.moovpark.moovparkbackend.services.crm;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Cấu hình Phase 7. {@code enabled} bật cụm chuỗi MANUAL (7a). {@code autoEmail} bật bước AUTO_EMAIL (7b) và chỉ có
 * hiệu lực khi {@code enabled} cũng bật. Mặc định tắt cả hai để deploy code mới không tự gửi thư hàng loạt.
 */
@Component
public class CrmSequenceConfig {

    private final boolean enabled;
    private final boolean autoEmail;
    private final int dailyCapPerOwner;
    private final boolean respectCampaignCap;
    private final int guardRetryMinutes;

    @Autowired
    public CrmSequenceConfig(@Value("${app.crm.sequence.enabled:false}") boolean enabled,
                             @Value("${app.crm.sequence.auto-email-enabled:${app.crm.sequence.auto-email:false}}") boolean autoEmail,
                             @Value("${app.crm.sequence.daily-cap-per-owner:40}") int dailyCapPerOwner,
                             @Value("${app.crm.sequence.respect-campaign-cap:true}") boolean respectCampaignCap,
                             @Value("${app.crm.sequence.guard-retry-minutes:30}") int guardRetryMinutes) {
        this.enabled = enabled;
        this.autoEmail = autoEmail;
        this.dailyCapPerOwner = dailyCapPerOwner;
        this.respectCampaignCap = respectCampaignCap;
        this.guardRetryMinutes = guardRetryMinutes;
    }

    /** Dạng hai cờ của Phase 7a: giữ để test cũ không phải sửa; hạn mức dùng mặc định 7b. */
    public CrmSequenceConfig(boolean enabled, boolean autoEmail) {
        this(enabled, autoEmail, 40, true, 30);
    }

    public boolean enabled() {
        return enabled;
    }

    public boolean autoEmail() {
        return enabled && autoEmail;
    }

    /** Trần thư tự động mỗi sales mỗi ngày (0 = không giới hạn). */
    public int dailyCapPerOwner() {
        return dailyCapPerOwner;
    }

    /** Tôn trọng trần 7 ngày giữa chiến dịch và thư tự động theo cả hai chiều. */
    public boolean respectCampaignCap() {
        return respectCampaignCap;
    }

    /** Cầu dao deliverability đang khoá thì dời thư tự động chừng này phút. */
    public int guardRetryMinutes() {
        return Math.max(guardRetryMinutes, 1);
    }
}
