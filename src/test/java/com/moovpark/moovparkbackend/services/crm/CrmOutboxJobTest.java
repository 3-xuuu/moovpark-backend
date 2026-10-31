package com.moovpark.moovparkbackend.services.crm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

/**
 * Job chỉ đẩy việc sang executor riêng và bỏ tick khi lần trước chưa xong. JDBC được giả lập: phần khoá advisory dùng
 * Postgres thật đã được các IT khác phủ, ở đây chỉ kiểm tra việc điều phối luồng.
 */
class CrmOutboxJobTest {

    @Test
    @DisplayName("Tick đến khi lần trước còn chạy thì bị bỏ; xong rồi thì tick sau chạy lại")
    void overlappingTickIsSkipped() throws Exception {
        CrmOutboxService service = mock(CrmOutboxService.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AtomicInteger started = new AtomicInteger();
        CountDownLatch enteredFirstRun = new CountDownLatch(1);
        CountDownLatch releaseFirstRun = new CountDownLatch(1);
        CountDownLatch firstRunFinished = new CountDownLatch(1);
        // Thay phần khoá advisory bằng lời gọi thẳng: chỉ cần biết job có chạy xử lý hay không.
        doAnswer(inv -> {
            started.incrementAndGet();
            enteredFirstRun.countDown();
            assertTrue(releaseFirstRun.await(5, TimeUnit.SECONDS));
            firstRunFinished.countDown();
            return null;
        }).when(jdbc).execute(any(org.springframework.jdbc.core.ConnectionCallback.class));

        var pool = new org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor();
        pool.setCorePoolSize(1);
        pool.setMaxPoolSize(1);
        pool.setQueueCapacity(1);
        pool.initialize();
        try {
            CrmOutboxJob job = new CrmOutboxJob(service, jdbc, pool);

            job.run();
            assertTrue(enteredFirstRun.await(5, TimeUnit.SECONDS));
            job.run(); // lần đầu còn đang chạy
            job.run();
            assertEquals(1, started.get(), "hai tick chồng lên phải bị bỏ, không xếp hàng chờ");

            releaseFirstRun.countDown();
            assertTrue(firstRunFinished.await(5, TimeUnit.SECONDS));
            // Cờ "đang chạy" được nhả ở finally ngay sau khi callback trả về; tick bị bỏ thì gọi lại vô hại.
            waitFor(() -> {
                job.run();
                return started.get() >= 2;
            });
        } finally {
            pool.shutdown();
        }
    }

    private static void waitFor(java.util.function.BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) Thread.sleep(20);
        assertTrue(condition.getAsBoolean());
    }
}
