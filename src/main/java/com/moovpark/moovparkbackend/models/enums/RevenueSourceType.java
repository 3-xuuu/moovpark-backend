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
     * Ví điểm W3: khách trả bằng điểm tại quầy (docs/WALLET_POINTS_PLAN.md §3.3 luật 10). Người bán =
     * {@code point_orders.seller_node_id}: root → {@code complex_net}; khu → chia theo % hoa hồng của
     * khu như mọi nguồn khác. {@code custodian_node_id} luôn = root (tiền nạp nằm ở tổ hợp).
     * {@code gross_amount} = phần điểm NẠP × mệnh giá — phần điểm thưởng là khuyến mại, không phải
     * doanh thu. {@code source_ref_id} = point_orders.id. Số dương.
     *
     * <p>Từ §7.17 doanh thu ghi lúc NẠP ({@link #POINT_TOPUP}), nên dòng này luôn đi kèm một dòng
     * {@link #POINT_SPEND_OFFSET} âm ở root: dòng này còn lại để đối soát với khu và thống kê theo người bán.</p>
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
    POINT_REDEMPTION_REVERSAL,

    /**
     * §7.17: bán điểm. Root bán ({@code zone_id} NULL, 100% {@code complex_net}), {@code gross_amount} = tiền
     * của lần nạp. {@code source_ref_id} = point_topups.id. Số dương.
     */
    POINT_TOPUP,

    /**
     * Huỷ lần nạp nhầm (nhân viên nạp sai). Đảo dấu POINT_TOPUP gốc, cùng {@code source_ref_id}. Số ÂM.
     * Không nằm trong {@link #isReversal()}: tiền trả lại khách, rời két thật.
     */
    POINT_TOPUP_VOID,

    /**
     * Đóng ví điểm: hoàn điểm nạp chưa tiêu cho khách. Root, số ÂM = điểm nạp × mệnh giá.
     * {@code source_ref_id} = point_ledger.id của dòng REFUND.
     */
    POINT_REFUND,

    /**
     * §7.17: dòng bù ở root cho mỗi khoản bán trả bằng điểm ({@link #POINT_REDEMPTION}, hoặc
     * {@link #MOOVPASS_TOPUP} trả bằng điểm). Tiền đã ghi doanh thu lúc nạp, nên dòng bán lúc tiêu phải trừ
     * lại ở root, nếu không tổng doanh thu của cây bị đếm hai lần. Phần của khu vẫn nằm ở dòng bán: tổ hợp
     * trả khu qua đối soát. {@code zone_id} NULL, số ÂM = gross của dòng bán.
     * {@code source_ref_id} = revenue_ledger.id của dòng bán.
     */
    POINT_SPEND_OFFSET,

    /** Huỷ đơn tiêu điểm: đảo POINT_SPEND_OFFSET gốc, cùng {@code source_ref_id}. Số dương. */
    POINT_SPEND_OFFSET_REVERSAL,

    /**
     * Rút lớp có trả lại một phần học phí (tín dụng vào ví điểm hoặc hoàn ngoài hệ thống), V52 / §12.6. Đảo TỪNG PHẦN
     * REGISTRATION_FEE gốc theo đúng số tiền trả lại, chia zone / complex cùng tỉ lệ dòng gốc. {@code source_ref_id} =
     * {@code enrollment_exits.id}. Số ÂM. Rút lớp không trả lại gì thì không có dòng này — doanh thu giữ nguyên.
     */
    ENROLLMENT_REFUND,
    /** Remaining value released from the old seller, including school credit liability. */
    ENROLLMENT_TRANSFER_OUT,
    /** Remaining sessions sold by the destination, funded by old tuition and any additional cash. */
    ENROLLMENT_TRANSFER_IN,
    /** Release legacy POINT_TOPUP revenue into tuition credit liability; ref = topup id. */
    POINT_CREDIT_MIGRATION;

    /**
     * Dòng đảo dấu khi huỷ, dùng cho bộ lọc custody hiện hành. Từ C12, breakdown
     * doanh thu theo chi nhánh và dashboard CEO cộng cả các dòng âm này vào thuần.
     */
    public boolean isReversal() {
        return this == REGISTRATION_REVERSAL || this == EVENT_TICKET_REVERSAL || this == ENROLLMENT_REFUND;
    }

    /**
     * C12: sources whose money movement equals the signed gross by nature, because tuition credit cannot be reused through them.
     * Writers default {@code cash_movement_amount} to gross for these. The custody queries in {@code RevenueLedgerRepository}
     * repeat this list as JPQL literals, and {@code RevenueSourceTypeCashTest} keeps the two in step.
     * Every other source (registration, session top-up, transfer, exit, credit migration) must state its cash movement explicitly;
     * a NULL there is "not classified" and stops the custody readers.
     * POINT_TOPUP channel CREDIT is a legacy exception: its writer overrides the default with zero cash movement.
     */
    public boolean cashEqualsGross() {
        return switch (this) {
            case MOOVPASS_STANDALONE, GUEST_ORDER, EVENT_TICKET, POINT_TOPUP, POINT_TOPUP_VOID, POINT_REFUND,
                 POINT_REDEMPTION, POINT_REDEMPTION_REVERSAL, POINT_SPEND_OFFSET, POINT_SPEND_OFFSET_REVERSAL -> true;
            default -> false;
        };
    }
}
