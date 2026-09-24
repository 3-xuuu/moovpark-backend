package com.moovpark.moovparkbackend.config;

import org.junit.jupiter.api.Test;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * P1-10 (docs/security/ROLE-FIX-LOG.md) — {@link AuditLogTaskRejectionHandler} phải
 * KHÔNG BAO GIỜ ném exception ra luồng gọi khi queue của {@code auditLogExecutor} đầy,
 * khác hẳn {@link ThreadPoolExecutor.AbortPolicy} mặc định (ném
 * {@link java.util.concurrent.RejectedExecutionException} ngay trên luồng gọi — ở đây
 * là luồng xử lý request thật tại {@code AuditLogFilter}, filter đó cố ý không bọc
 * try/catch quanh lời gọi ghi log, xem javadoc lớp).
 *
 * <p>Test dựng 1 {@link ThreadPoolExecutor} thật, queue capacity=0 (task nào cũng rớt
 * ngay khi pool bận), gắn handler cần kiểm — mục tiêu là khoá đúng 1 hành vi:
 * {@code rejectedExecution(...)} chạy xong êm, không ném gì lên luồng gọi.</p>
 */
class AuditLogTaskRejectionHandlerTest {

    @Test
    void rejectedExecution_doesNotThrow() {
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                1, 1, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(1),
                new AuditLogTaskRejectionHandler());

        try {
            assertDoesNotThrow(() -> executor.getRejectedExecutionHandler()
                    .rejectedExecution(() -> { }, executor));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void queueFull_tasksRejected_callerNeverSeesException() throws InterruptedException {
        // core=1, queue=1 -> task thứ 3 gửi gần như đồng thời chắc chắn bị AbortPolicy
        // (mặc định) từ chối nếu không đổi handler; ở đây phải trôi qua êm.
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                1, 1, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(1),
                new AuditLogTaskRejectionHandler());
        try {
            Runnable blocker = () -> {
                try {
                    Thread.sleep(200);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            };
            assertDoesNotThrow(() -> {
                executor.execute(blocker); // chiếm luồng duy nhất
                executor.execute(() -> { }); // lấp đầy queue (capacity=1)
                executor.execute(() -> { }); // chắc chắn rớt -> phải qua handler, không throw
                executor.execute(() -> { }); // rớt tiếp -> vẫn không throw
            });
        } finally {
            executor.shutdown();
            executor.awaitTermination(1, TimeUnit.SECONDS);
        }
    }
}
