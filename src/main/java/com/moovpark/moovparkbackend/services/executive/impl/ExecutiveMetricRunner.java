package com.moovpark.moovparkbackend.services.executive.impl;

import com.moovpark.moovparkbackend.services.executive.ExecutiveScope;
import com.moovpark.moovparkbackend.services.executive.MetricCell;
import com.moovpark.moovparkbackend.services.executive.MetricKey;
import com.moovpark.moovparkbackend.services.executive.metrics.BranchMetricProvider;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Chạy 1 {@link BranchMetricProvider} trên pool {@code executiveExecutor} — xem
 * docs/EXECUTIVE_DASHBOARD_PLAN.md §3.4.
 *
 * WHY tách bean riêng thay vì gọi {@code @Async} ngay trong
 * ExecutiveDashboardServiceImpl?
 * -> Mirror {@link com.moovpark.moovparkbackend.services.AuditLogService}: self-
 *    invocation trong CÙNG bean KHÔNG kích hoạt proxy AOP của {@code @Async} —
 *    method chạy đồng bộ trên thread gọi như bình thường, im lặng mất tác dụng
 *    song song. Tách bean riêng để Spring proxy chặn đúng lời gọi.
 */
@Service
public class ExecutiveMetricRunner {

    @Async("executiveExecutor")
    public CompletableFuture<Map.Entry<MetricKey, Map<Integer, MetricCell>>> runAsync(
            BranchMetricProvider provider, ExecutiveScope scope) {
        // WHY completedFuture (không phải supplyAsync lồng thêm 1 lớp)?
        //   -> @Async đã đưa TOÀN BỘ method body này chạy trên executiveExecutor rồi
        //      (proxy chặn lời gọi, submit vào pool trước khi thân hàm chạy). provider.compute()
        //      ở đây ĐÃ ở trên worker thread — completedFuture chỉ bọc kết quả đã có
        //      sẵn để khớp chữ ký trả về, không submit thêm task nào nữa.
        return CompletableFuture.completedFuture(Map.entry(provider.key(), provider.compute(scope)));
    }
}
