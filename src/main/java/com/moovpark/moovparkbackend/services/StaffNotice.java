package com.moovpark.moovparkbackend.services;

/**
 * Các loại thông báo hệ thống gửi cho nhân viên trường, kèm tiêu đề đã dịch.
 *
 * <p>WHY là enum chứ không phải chuỗi truyền vào: tiêu đề trước đây được viết thẳng
 * tiếng Việt tại chỗ gọi ({@code "Bạn có lead mới"}). Sản phẩm chạy ở SG/TH/ID/MY/CN,
 * nên mỗi chuỗi hard-code là một dòng tiếng Việt hiện trên màn hình người không đọc
 * được nó. Gom vào đây thì tầng nghiệp vụ chỉ nói "chuyện gì vừa xảy ra", còn việc
 * diễn đạt thuộc về tầng thông báo.</p>
 *
 * <p>Không dùng {@code MessageSource}: catalog tĩnh khớp cách các thông báo khác của
 * hệ thống đang làm (xem {@code liveStartedTitle}), và số chuỗi ở đây đếm trên đầu
 * ngón tay. Thêm một cơ chế i18n thứ hai cho vài dòng chữ là đắt hơn giá trị.</p>
 */
public enum StaffNotice {

    /** Lead vừa được giao đích danh cho người nhận. */
    LEAD_ASSIGNED,

    /** Lead từ form/fanpage rơi vào phễu, chưa ai nhận. */
    LEAD_UNCLAIMED;

    /** Tiêu đề theo ngôn ngữ nguồn của tenant. Ngôn ngữ lạ → tiếng Anh. */
    public String title(String lang) {
        return switch (this) {
            case LEAD_ASSIGNED -> switch (safe(lang)) {
                case "vi" -> "Bạn có lead mới";
                case "th" -> "คุณมีลูกค้ามุ่งหวังรายใหม่";
                case "id" -> "Anda punya prospek baru";
                case "ms" -> "Anda ada prospek baharu";
                case "zh" -> "您有新的意向客户";
                default -> "You have a new lead";
            };
            case LEAD_UNCLAIMED -> switch (safe(lang)) {
                case "vi" -> "Lead mới chưa có người nhận";
                case "th" -> "มีลูกค้ามุ่งหวังรายใหม่ที่ยังไม่มีผู้รับผิดชอบ";
                case "id" -> "Prospek baru belum ada penanggung jawab";
                case "ms" -> "Prospek baharu belum ada penyelia";
                case "zh" -> "有新的意向客户尚未分配";
                default -> "New lead waiting to be claimed";
            };
        };
    }

    /** Tên phụ huynh có thể rỗng (form public chỉ bắt buộc mỗi tên). */
    public String fallbackSubject(String lang) {
        return switch (safe(lang)) {
            case "vi" -> "Một phụ huynh mới";
            case "th" -> "ผู้ปกครองรายใหม่";
            case "id" -> "Orang tua baru";
            case "ms" -> "Ibu bapa baharu";
            case "zh" -> "一位新家长";
            default -> "A new parent";
        };
    }

    private static String safe(String lang) {
        return lang == null ? "" : lang.trim().toLowerCase();
    }
}
