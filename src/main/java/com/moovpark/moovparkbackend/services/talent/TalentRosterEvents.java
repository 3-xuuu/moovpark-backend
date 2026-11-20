package com.moovpark.moovparkbackend.services.talent;

/**
 * Sự kiện đăng hộ (Phase 2b). {@code rawToken} là token thô trong link email: chỉ đi qua sự kiện để vào thư, không lưu, không log.
 * Gia sư đồng ý trong /me (đã đăng nhập) thì {@code Consented.rawToken} là null và không gửi thư xác nhận kèm link.
 */
public final class TalentRosterEvents {

    private TalentRosterEvents() {}

    public record Invited(Integer rosterId, String rawToken) {}

    public record Consented(Integer rosterId, String rawToken) {}
}
