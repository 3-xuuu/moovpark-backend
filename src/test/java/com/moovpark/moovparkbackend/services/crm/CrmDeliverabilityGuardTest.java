package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmResponses.DeliverabilityHealth;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronizationUtils;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Mức OK/WARN/PAUSED, mẫu tối thiểu, bộ nhớ đệm và mở lại của cầu dao, với số liệu giả lập. */
class CrmDeliverabilityGuardTest {

    private final CrmMessageRepository messages = mock(CrmMessageRepository.class);
    private final CrmAuditEventRepository auditRepository = mock(CrmAuditEventRepository.class);
    private final CrmAuditService auditService = mock(CrmAuditService.class);

    /** Ngưỡng bounce 3%, khiếu nại 0,05%, WARN từ 60% ngưỡng, mẫu tối thiểu 100. */
    private CrmDeliverabilityGuard guard(long cacheMs) {
        return new CrmDeliverabilityGuard(messages, auditRepository, auditService, true, 0.03, 0.0005, 100, 0.6, cacheMs);
    }

    private void window(long sent, long hardBounced, long complained) {
        CrmMessageRepository.WindowCounts counts = new CrmMessageRepository.WindowCounts() {
            public long getSent() { return sent; }
            public long getHardBounced() { return hardBounced; }
            public long getComplained() { return complained; }
        };
        when(messages.windowCounts(any(), any())).thenReturn(counts);
        when(auditRepository.latestAt(CrmAuditService.GUARD_RESUME)).thenReturn(Optional.empty());
    }

    @Test
    @DisplayName("Dưới 60% ngưỡng là OK, từ trên 60% là WARN (vẫn gửi), trên ngưỡng là PAUSED")
    void levels() {
        window(1000, 10, 0); // 1,0% bounce
        assertEquals("OK", guard(0).health().level());

        window(1000, 20, 0); // 2,0% > 60% của 3%
        DeliverabilityHealth warn = guard(0).health();
        assertEquals("WARN", warn.level());
        assertFalse(warn.paused());
        assertEquals("BOUNCE_RATE", warn.reason());
        assertTrue(guard(0).campaignSendingAllowed());

        window(1000, 31, 0); // 3,1%
        DeliverabilityHealth paused = guard(0).health();
        assertEquals("PAUSED", paused.level());
        assertTrue(paused.paused());
        assertFalse(guard(0).campaignSendingAllowed());
    }

    @Test
    @DisplayName("Khiếu nại vượt 0,05% dừng; cả hai cùng vượt thì lý do là BOUNCE_AND_COMPLAINT")
    void complaintAndCombinedReason() {
        window(10_000, 0, 6); // 0,06%
        assertEquals("COMPLAINT_RATE", guard(0).health().reason());
        assertTrue(guard(0).health().paused());

        window(10_000, 400, 6);
        assertEquals("BOUNCE_AND_COMPLAINT", guard(0).health().reason());
    }

    @Test
    @DisplayName("Chưa đủ mẫu thì không đánh giá dù tỷ lệ 100%")
    void belowMinSampleIsOk() {
        window(99, 99, 99);

        DeliverabilityHealth health = guard(0).health();

        assertEquals("OK", health.level());
        assertFalse(health.paused());
        assertNull(health.reason());
    }

    @Test
    @DisplayName("Kết quả được nhớ trong thời gian cache: hai lần hỏi chỉ một lần truy vấn")
    void resultIsCached() {
        window(1000, 0, 0);
        CrmDeliverabilityGuard guard = guard(60_000);

        guard.health();
        guard.health();
        guard.campaignSendingAllowed();

        verify(messages, times(1)).windowCounts(any(), any());
    }

    @Test
    @DisplayName("Mở lại: bắt buộc lý do đủ dài, chỉ khi đang bị dừng; ghi nhật ký và đọc số liệu mới")
    void resumeRules() {
        window(1000, 50, 0); // đang PAUSED
        CrmDeliverabilityGuard guard = guard(60_000);

        assertEquals("CRM_RESUME_REASON_REQUIRED",
                assertThrows(BusinessException.class, () -> guard.resume(1, "  ngắn ")).getErrorCode());
        verify(auditService, never()).record(any(), anyInt(), any(), any(), any());

        guard.resume(7, "  Đã lọc danh sách xấu  ");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, ?>> detail = ArgumentCaptor.forClass(Map.class);
        verify(auditService).record(eq(CrmAuditService.GUARD_RESUME), eq(7), isNull(), isNull(), detail.capture());
        assertEquals("Đã lọc danh sách xấu", detail.getValue().get("reason"));
        assertEquals("BOUNCE_RATE", detail.getValue().get("pausedBy"));
    }

    @Test
    @DisplayName("Không mở lại được khi chiến dịch không bị dừng")
    void resumeWhenNotPausedIsRejected() {
        window(1000, 0, 0);

        BusinessException ex = assertThrows(BusinessException.class, () -> guard(0).resume(1, "Lý do đủ dài rồi"));

        assertEquals("CRM_NOT_PAUSED", ex.getErrorCode());
        verify(auditService, never()).record(any(), anyInt(), any(), any(), any());
    }

    @Test
    @DisplayName("Sau khi mở lại, cửa sổ đếm bắt đầu từ mốc mở lại thay vì 7 ngày trước")
    void windowStartsAtResume() {
        window(0, 0, 0);
        LocalDateTime resumedAt = LocalDateTime.now().minusHours(2);
        when(auditRepository.latestAt(CrmAuditService.GUARD_RESUME)).thenReturn(Optional.of(resumedAt));
        ArgumentCaptor<LocalDateTime> since = ArgumentCaptor.forClass(LocalDateTime.class);

        DeliverabilityHealth health = guard(0).health();

        verify(messages).windowCounts(since.capture(), any());
        assertEquals(resumedAt, since.getValue());
        assertNotNull(health.resumedAt());

        // Mở lại đã lâu hơn cửa sổ 7 ngày thì cửa sổ 7 ngày thắng.
        when(auditRepository.latestAt(CrmAuditService.GUARD_RESUME)).thenReturn(Optional.of(LocalDateTime.now().minusDays(30)));
        guard(0).health();
        verify(messages, times(2)).windowCounts(since.capture(), any());
        assertTrue(since.getValue().isAfter(LocalDateTime.now().minusDays(8)));
    }

    @Test
    @DisplayName("Mở lại trong transaction: bộ nhớ đệm chỉ bị xoá SAU commit; trước commit node vẫn thấy trạng thái đã commit (PAUSED)")
    void resumeClearsCacheOnlyAfterCommit() {
        window(1000, 50, 0); // PAUSED
        CrmDeliverabilityGuard guard = guard(60_000);
        assertTrue(guard.health().paused()); // đã nhớ PAUSED

        TransactionSynchronizationManager.initSynchronization();
        try {
            DeliverabilityHealth after = guard.resume(7, "Đã lọc danh sách xấu");
            window(0, 0, 0); // từ đây DB đã có dòng mở lại (sau commit), cửa sổ mới chưa có thư nào

            assertTrue(guard.health().paused(), "trước commit: vẫn là bản đã nhớ, không bị ghi đè bởi trạng thái chưa commit");
            TransactionSynchronizationUtils.triggerAfterCommit();
            assertFalse(guard.health().paused(), "sau commit: bộ nhớ đệm đã xoá nên đọc lại số liệu mới");
            assertNotNull(after.resumedAt());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("Commit lỗi (rollback): bộ nhớ đệm không bị đụng tới")
    void rolledBackResumeLeavesCacheAlone() {
        window(1000, 50, 0);
        CrmDeliverabilityGuard guard = guard(60_000);
        assertTrue(guard.health().paused());

        TransactionSynchronizationManager.initSynchronization();
        try {
            guard.resume(7, "Đã lọc danh sách xấu");
            window(0, 0, 0);
            TransactionSynchronizationUtils.triggerAfterCompletion(
                    org.springframework.transaction.support.TransactionSynchronization.STATUS_ROLLED_BACK);

            assertTrue(guard.health().paused(), "rollback: không có dòng mở lại nên vẫn PAUSED");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
