package com.moovpark.moovparkbackend.services.talent;

/**
 * Sự kiện thư của lớp phụ huynh (listener {@link TalentClassEmailListener}, AFTER_COMMIT + @Async).
 * Token thô chỉ sống trong bộ nhớ từ lúc phát tới lúc gửi thư; DB chỉ giữ hash.
 */
public final class TalentClassEvents {
    private TalentClassEvents() {}

    /** Phụ huynh vừa đăng lớp: gửi link quản lý. */
    public record Submitted(Integer classId, String rawToken) {}

    /** Admin duyệt lớp bị gắn cờ. */
    public record Approved(Integer classId) {}

    /** Admin từ chối lớp. */
    public record Rejected(Integer classId) {}

    /** Có người nhận lớp: báo phụ huynh kèm link (token mới). */
    public record Taken(Integer takeId, String rawToken) {}

    /** Phụ huynh chọn người này: gửi liên hệ phụ huynh cho đúng người đó. */
    public record Chosen(Integer takeId) {}
}
