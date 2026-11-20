package com.moovpark.moovparkbackend.services.talent;

/**
 * Sự kiện đăng hộ (Phase 2b). {@code rawToken} là token thô trong link email: chỉ đi qua sự kiện để vào thư, không lưu, không log.
 * Gia sư đồng ý trong /me (đã đăng nhập) thì {@code Consented.rawToken} là null và không gửi thư xác nhận kèm link.
 */
public final class TalentRosterEvents {

    private TalentRosterEvents() {}

    public record Invited(Integer rosterId, String rawToken) {}

    public record Consented(Integer rosterId, String rawToken) {}

    public enum Outcome { CONSENTED, DECLINED, WITHDRAWN }

    /**
     * Gia sư đồng ý / từ chối / rút: báo cho TRUNG TÂM. Mang sẵn dữ liệu cần cho thư (không đọc lại dòng roster ở listener) vì
     * từ chối hồ sơ tạo hộ xoá luôn dòng roster trong cùng transaction. {@code invitedName} là đúng tên trung tâm đã gõ; không có
     * email, SĐT hay dữ liệu nào khác của gia sư. Không phát khi trung tâm tự gỡ (REVOKED): chính trung tâm vừa làm.
     */
    public record Responded(Integer partnerId, String invitedName, Outcome outcome) {}
}
