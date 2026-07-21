package com.moovpark.moovparkbackend.services.portal;

/**
 * 10 sự kiện investor↔admin cần thông báo qua mail — xem PORTAL_NOTIFICATIONS_PLAN.md mục 2.
 * (Đặt lịch họp — mục 11 kế hoạch — ĐÃ có mail riêng trong MeetingBookingService,
 * không lặp lại ở đây.)
 */
public enum PortalNotificationType {
    /** #1 Investor nộp hồ sơ → Admin */
    PROFILE_SUBMITTED,
    /** #2 Admin duyệt hồ sơ → Investor */
    PROFILE_APPROVED,
    /** #3 Admin từ chối hồ sơ → Investor (kèm lý do) */
    PROFILE_REJECTED,
    /** #4 Investor ký hợp đồng điện tử → Admin */
    CONTRACT_SIGNED,
    /** #5 Investor nộp hợp đồng ký tay → Admin */
    PHYSICAL_CONTRACT_UPLOADED,
    /** #6 Investor gửi bình luận/yêu cầu đàm phán điều khoản → Admin */
    CLAUSE_COMMENT_FROM_INVESTOR,
    /** #7 Admin trả lời điều khoản → Investor */
    CLAUSE_REPLY_FROM_ADMIN,
    /** #8 Admin tải lên phiên bản hợp đồng mới → Investor */
    DOCUMENT_VERSION_UPLOADED,
    /** #9 Admin khởi tạo tenant (Complex/Center) → Investor */
    TENANT_INITIALIZED,
    /** #10 Admin gán Success Manager → Investor */
    SUCCESS_MANAGER_ASSIGNED
}
