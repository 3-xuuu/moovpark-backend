package com.moovpark.moovparkbackend.services.crm;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Cấu hình Phase L (nhận / từ chối / chuyển lead). TẮT mặc định: tắt thì khách được gán là ACCEPTED ngay như trước
 * Phase L, không ai phải bấm Nhận. Bật sau khi sales đã được hướng dẫn và đã nhập vùng.
 *
 * <p>Giá trị đọc một lần lúc khởi động; đổi bằng biến môi trường {@code APP_CRM_LEADS_*}.</p>
 */
@Component
public class CrmLeadConfig {

    private final boolean enabled;
    private final int acceptMinutes;
    private final int maxAutoReassign;
    private final int staleDays;
    private final int maxOpenPerRep;

    public CrmLeadConfig(@Value("${app.crm.leads.enabled:false}") boolean enabled,
                         @Value("${app.crm.leads.accept-window-minutes:120}") int acceptMinutes,
                         @Value("${app.crm.leads.max-auto-reassign:2}") int maxAutoReassign,
                         @Value("${app.crm.leads.stale-days:7}") int staleDays,
                         @Value("${app.crm.leads.max-open-per-rep:200}") int maxOpenPerRep) {
        this.enabled = enabled;
        this.acceptMinutes = acceptMinutes;
        this.maxAutoReassign = maxAutoReassign;
        this.staleDays = staleDays;
        this.maxOpenPerRep = maxOpenPerRep;
    }

    public boolean enabled() {
        return enabled;
    }

    /** Thời gian LÀM VIỆC người nhận có để bấm Nhận (không tính cuối tuần, ngày lễ, ngoài giờ làm của nước). */
    public Duration acceptWindow() {
        return Duration.ofMinutes(acceptMinutes);
    }

    /** Số lần gán tối đa trong một chuỗi tự chia lại; hết lượt thì ESCALATED. */
    public int maxAutoReassign() {
        return maxAutoReassign;
    }

    public int staleDays() {
        return staleDays;
    }

    /** Trần số khách đang mở của một sales khi tự chia; 0 hoặc âm = không giới hạn. */
    public int maxOpenPerRep() {
        return maxOpenPerRep;
    }
}
