package com.moovpark.moovparkbackend.models.enums;

/**
 * Loại nguồn doanh thu — phân loại entry trên revenue_ledger.
 * <p>
 * <b>WHY enum string thay vì int code:</b> Ledger là bảng audit dài hạn, query
 * tay (kế toán, BI tool) thường xuyên. String tự explain trong SQL editor,
 * không cần dictionary lookup.
 */
public enum RevenueSourceType {
    /**
     * Học phí từ RegistrationRequest CONFIRMED. {@code zone_id} là Partner
     * con (nơi tổ chức lớp), {@code complex_id} là Partner cha. Số dương.
     */
    REGISTRATION_FEE,

    /**
     * MoovPass bán rời (Entry / Day / Session) — KHÔNG gắn registration.
     * Doanh thu thuần Complex (cổng/cơ sở vật chất là của Complex).
     * {@code zone_id} thường NULL nếu Partner phát hành pass là Complex root;
     * nếu là Zone con phát hành thì set zone_id. Số dương.
     */
    MOOVPASS_STANDALONE,

    /**
     * Nạp thêm buổi (top-up) vào MoovPass của HV đang học. Tiền HV đóng thêm
     * cho lớp → credit cho ZONE con (zone_net = gross, complex_net = 0), giống
     * học phí. {@code source_ref_id} trỏ về pass được nạp. Số dương.
     * Tách riêng khỏi MOOVPASS_STANDALONE (vé cổng bán lẻ) và REGISTRATION_FEE
     * (tránh đụng logic reversal vốn key theo registration_id).
     */
    MOOVPASS_TOPUP,

    /**
     * Reversal entry khi RegistrationRequest CONFIRMED bị cancel (student
     * nghỉ học). Đảo dấu của REGISTRATION_FEE gốc. {@code source_ref_id}
     * trỏ về cùng registration_id gốc. Số ÂM.
     */
    REGISTRATION_REVERSAL,

    /**
     * Vé bán qua website của tenant (guest order CONFIRMED). Luôn do ROOT bán
     * (tenant tìm theo slug) → {@code zone_id} NULL, 100% {@code complex_net}.
     * {@code source_ref_id} = guest_order_id. Số dương.
     */
    GUEST_ORDER,

    /**
     * Đăng ký sự kiện có phí được duyệt. Người bán = node tạo sự kiện: chi
     * nhánh → {@code zone_net}, root → {@code complex_net}.
     * {@code source_ref_id} = event_registration_id. Số dương.
     */
    EVENT_TICKET,

    /**
     * Huỷ đăng ký sự kiện đã duyệt (invoice chuyển REJECTED). Đảo dấu
     * EVENT_TICKET gốc, cùng {@code source_ref_id}. Số ÂM.
     */
    EVENT_TICKET_REVERSAL,

    /**
     * Ví điểm W3: khách trả bằng điểm tại quầy (docs/WALLET_POINTS_PLAN.md §3.3 luật 5, 10). Người bán =
     * {@code point_orders.seller_node_id}: root → {@code complex_net}; khu → chia theo % hoa hồng của
     * khu như mọi nguồn khác. {@code custodian_node_id} luôn = root (tiền nạp nằm ở tổ hợp).
     * {@code gross_amount} = phần điểm NẠP × mệnh giá — phần điểm thưởng là khuyến mại, không phải
     * doanh thu. {@code source_ref_id} = point_orders.id. Số dương.
     */
    POINT_REDEMPTION,

    /**
     * Huỷ đơn tiêu điểm. Đảo dấu POINT_REDEMPTION gốc, cùng {@code source_ref_id}. Số ÂM.
     *
     * <p><b>WHY KHÔNG nằm trong {@link #isReversal()}:</b> các view tiền đang giữ / đối soát loại dòng đảo
     * vì "huỷ học phí không làm tiền rời két". Với điểm thì ngược lại: huỷ đơn là đơn không xảy ra, điểm
     * (và tiền nạp tương ứng) quay về ví khách — tổ hợp không còn nợ khu cho thuê khoản đó. Để dòng đảo
     * cộng vào mọi tổng thì đối soát tự đúng.</p>
     */
    POINT_REDEMPTION_REVERSAL;

    /**
     * Dòng đảo dấu khi huỷ. Các view "tiền thu vào" (breakdown theo chi nhánh,
     * dashboard CEO) loại các dòng này ra.
     */
    public boolean isReversal() {
        return this == REGISTRATION_REVERSAL || this == EVENT_TICKET_REVERSAL;
    }
}
