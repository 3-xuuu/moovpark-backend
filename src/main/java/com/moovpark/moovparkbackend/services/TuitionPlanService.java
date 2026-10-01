package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.TuitionPlanRequests.AttachPlanToClassRequest;
import com.moovpark.moovparkbackend.dto.request.TuitionPlanRequests.SaveTuitionPlanRequest;
import com.moovpark.moovparkbackend.dto.response.TuitionPlanResponses.ClassTuitionPlanSummary;
import com.moovpark.moovparkbackend.dto.response.TuitionPlanResponses.TuitionPlanSummary;

import java.util.List;

/**
 * TuitionPlanService — bảng giá học phí (docs/TUITION_PLAN.md Pha 1).
 * Center tự tạo/sửa gói; KHÔNG phải catalog toàn nền tảng như KeyConfigService
 * (giá MoovPass Entry/Day/Session, SYSTEM_ADMIN cấu hình).
 */
public interface TuitionPlanService {

    /** Gói ĐANG áp dụng của center — dropdown gắn vào lớp / picker duyệt đăng ký. */
    List<TuitionPlanSummary> listActive(Integer partnerId);

    /**
     * Đồng tiền gợi ý cho form tạo gói, suy từ country của center.
     * Xem javadoc {@code TuitionPlanResponses.TuitionPlanDefaults}.
     */
    com.moovpark.moovparkbackend.dto.response.TuitionPlanResponses.TuitionPlanDefaults
            getDefaults(Integer partnerId);

    /** Mọi version (active lẫn đã đóng) — audit giá đã từng đổi. */
    List<TuitionPlanSummary> listHistory(Integer partnerId);

    TuitionPlanSummary getById(Integer id, Integer partnerId);

    /** Create (id null) hoặc update = close old + create new (id có giá trị). */
    TuitionPlanSummary save(SaveTuitionPlanRequest request, Integer partnerId);

    /** Đóng gói đang active — KHÔNG thay bằng version mới (retire hẳn). */
    void close(Integer id, Integer partnerId);

    /** Bật/tắt "Hiện trên website" của gói đang áp dụng — sửa tại chỗ, không tạo version giá mới. */
    TuitionPlanSummary setShowOnWebsite(Integer id, boolean show, Integer partnerId);

    /** Gói đã gắn vào 1 lớp, kèm giá thật sẽ thu (resolvedAmount). */
    List<ClassTuitionPlanSummary> listForClass(Integer classId, Integer partnerId);

    /** Gắn 1 plan vào 1 lớp — idempotent (gắn lại = update priceOverride). */
    void attachToClass(Integer classId, Integer planId, AttachPlanToClassRequest request, Integer partnerId);

    void detachFromClass(Integer classId, Integer planId, Integer partnerId);
}
