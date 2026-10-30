package com.moovpark.moovparkbackend.services.crm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Không đặt gì thì job đồng bộ KHÔNG tồn tại. Đây là điểm an toàn chính: khách đồng bộ về đủ điều kiện nhận chiến dịch,
 * nên job chỉ được chạy khi có người chủ động đặt {@code APP_CRM_SYNC_ENABLED=true}.
 */
@SpringBootTest
@ActiveProfiles("test")
class CrmContactSyncJobDisabledIT {

    @Autowired ApplicationContext context;

    @Test
    @DisplayName("Mặc định (không đặt app.crm.sync.enabled) thì không có bean CrmContactSyncJob")
    void jobIsOffByDefault() {
        assertEquals(0, context.getBeanNamesForType(CrmContactSyncJob.class).length);
    }
}
