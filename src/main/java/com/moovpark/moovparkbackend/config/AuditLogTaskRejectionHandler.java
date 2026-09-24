package com.moovpark.moovparkbackend.config;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * Rejection handler riêng cho bean {@code auditLogExecutor} — khi queue đầy và cả
 * max-pool bận (traffic đỉnh), CHỈ log WARN rồi bỏ task, không ném
 * {@link java.util.concurrent.RejectedExecutionException}.
 *
 * WHY không dùng {@link ThreadPoolExecutor.AbortPolicy} mặc định?
 * -> AbortPolicy ném exception NGAY TRONG luồng gọi. Với @Async, chỉ phần BODY của
 *    method chạy nền — việc submit task vào queue vẫn chạy ĐỒNG BỘ trên luồng gọi,
 *    ở đây là luồng đang xử lý request thật tại
 *    {@link com.moovpark.moovparkbackend.security.AuditLogFilter}. Filter đó cố ý
 *    KHÔNG bọc try/catch quanh lời gọi auditLogService.record(...) (đây là filter
 *    audit thuần, "không được phép có side-effect nào ngoài ghi log" — xem javadoc
 *    lớp đó) — nếu vẫn dùng AbortPolicy, 1 lần rớt queue sẽ ném exception lọt ra
 *    khỏi filter audit đúng lúc traffic đang cao nhất, vi phạm chính nguyên tắc đó.
 * -> Từ P1-10 (docs/security/ROLE-FIX-LOG.md), AuditLogFilter ghi thêm cả GET —
 *    lưu lượng qua executor này tăng đáng kể so với lúc chỉ ghi WRITE, rủi ro chạm
 *    AbortPolicy không còn là lý thuyết.
 *
 * WHY log WARN thay vì {@link ThreadPoolExecutor.DiscardPolicy} (im lặng bỏ qua)?
 * -> audit_logs dùng để điều tra sau này (Việc 1, ROLE-FIX-PLAN.md) — mất dòng nào
 *    cũng nên để lại dấu vết trong log ứng dụng, để biết queue có đang quá tải
 *    triền miên hay không, thay vì mất âm thầm không ai biết.
 */
@Slf4j
class AuditLogTaskRejectionHandler implements RejectedExecutionHandler {

    @Override
    public void rejectedExecution(Runnable task, ThreadPoolExecutor executor) {
        log.warn("auditLogExecutor: queue đầy (size={}, active={}), bỏ 1 dòng audit log — " +
                        "traffic đỉnh, xem javadoc AuditLogTaskRejectionHandler",
                executor.getQueue().size(), executor.getActiveCount());
    }
}
