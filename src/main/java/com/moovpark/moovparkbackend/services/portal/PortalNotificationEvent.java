package com.moovpark.moovparkbackend.services.portal;

import java.util.Map;

/**
 * Event 1 sự kiện investor↔admin trong luồng portal — publish TRONG transaction
 * nghiệp vụ (controller/service), consume ở {@link PortalNotificationListener} sau
 * commit. Xem PORTAL_NOTIFICATIONS_PLAN.md mục 3.1 — mirror SubscriptionPaidEvent:
 * publish ngay khi save DB xong, listener AFTER_COMMIT mới gửi mail, tránh mail
 * "thành công" bay đi trong khi transaction rollback sau đó.
 *
 * @param investmentId id Investment liên quan — listener re-load bằng id này (entity
 *                      truyền trực tiếp sẽ detached ngoài AFTER_COMMIT, lazy field vỡ).
 * @param type          loại sự kiện — quyết định recipient + nội dung mail.
 * @param payload       dữ liệu bổ sung riêng từng loại (lý do từ chối, nội dung bình
 *                      luận, ghi chú phiên bản...). String-only, đủ cho .formatted() ở template.
 */
public record PortalNotificationEvent(
        Integer investmentId,
        PortalNotificationType type,
        Map<String, String> payload
) {
    public PortalNotificationEvent(Integer investmentId, PortalNotificationType type) {
        this(investmentId, type, Map.of());
    }
}
