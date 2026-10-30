package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmResponses.SyncResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Job đồng bộ khách hằng đêm khi được bật. Mặc định tắt thì xem {@link CrmContactSyncJobDisabledIT}. */
@SpringBootTest(properties = "app.crm.sync.enabled=true")
@ActiveProfiles("test")
class CrmContactSyncJobIT {

    @Autowired CrmContactSyncJob job;
    @MockBean CrmContactSyncService syncService;

    @Test
    @DisplayName("Bật app.crm.sync.enabled: mỗi lần chạy gọi đồng bộ đúng một lần dưới khoá advisory, chạy lại được")
    void runCallsSyncOncePerRunAndReleasesTheLock() {
        when(syncService.syncAll()).thenReturn(new SyncResult(2, 5, 1));

        job.run();
        job.run();

        // Lần chạy thứ hai chỉ được vào nếu lần đầu đã nhả khoá advisory.
        verify(syncService, times(2)).syncAll();
    }
}
