package com.moovpark.moovparkbackend.services.crm;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Cấu hình Phase 7. 7a chỉ bật chuỗi MANUAL: {@code app.crm.sequence.enabled}. {@code auto-email} bị ép false trong
 * 7a để bật nhầm cờ không âm thầm gửi thư hàng loạt; 7b mới đọc giá trị thật.
 */
@Component
public class CrmSequenceConfig {

    private final boolean enabled;
    private final boolean autoEmail;

    public CrmSequenceConfig(@Value("${app.crm.sequence.enabled:false}") boolean enabled,
                             @Value("${app.crm.sequence.auto-email:false}") boolean autoEmail) {
        this.enabled = enabled;
        // 7b mới có đường gửi; 7a ép tắt kể cả khi biến môi trường bị đặt true.
        this.autoEmail = false;
    }

    public boolean enabled() {
        return enabled;
    }

    public boolean autoEmail() {
        return autoEmail;
    }
}
