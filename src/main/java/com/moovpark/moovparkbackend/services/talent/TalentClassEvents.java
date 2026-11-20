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

    public enum ReleaseReason { FILLED, CLOSED, EXPIRED }

    /**
     * Lớp đã có người nhận (FILLED), phụ huynh đóng (CLOSED) hoặc hết 30 ngày (EXPIRED): báo những người còn chờ nay không được
     * chọn. {@code takeIds} chỉ gồm lượt vừa chuyển PENDING → NOT_SELECTED; người đã được chọn không nằm trong đó. Thư không có
     * dữ liệu phụ huynh.
     */
    public record Released(Integer classId, java.util.List<Integer> takeIds, ReleaseReason reason) {}
}
