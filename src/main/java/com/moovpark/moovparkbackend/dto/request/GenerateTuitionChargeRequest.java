package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Staff duyệt đăng ký → chọn gói học phí → sinh {@code TuitionCharge} cho
 * phụ huynh tự trả (Pha 2, docs/TUITION_PLAN.md). Tách khỏi
 * {@code approve()} có chủ đích — không đổi hành vi nút "Duyệt" đang chạy ổn
 * định, đây là bước RIÊNG staff bấm sau khi đơn đã PAID (mirror đúng vị trí
 * 2 nút "Xác nhận TT"/"Tạo link TT" hiện có).
 *
 * @param tuitionPlanId    gói đã gắn vào lớp của đơn này (xem
 *                         {@code GET /api/partner/tuition-plans/for-class/{classId}}).
 * @param discountAmount   giảm giá staff gõ tay (v1 chưa có rule engine sibling/
 *                         early-bird — xem docs §8). Null/không dương → không giảm.
 * @param discountReason   lý do giảm giá, hiện cho phụ huynh xem trong app.
 */
public record GenerateTuitionChargeRequest(
        @NotNull Integer tuitionPlanId,
        BigDecimal discountAmount,
        String discountReason
) {}
