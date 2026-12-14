package com.moovpark.moovparkbackend.models.enums;

/**
 * Loại dòng sổ ví phí Talent ({@code talent_wallet_ledger.entry_type}). Cố ý KHÔNG có loại hoàn / rút tiền: số dư
 * không ra khỏi ví.
 *
 * <ul>
 *   <li>{@link #TOPUP} — nạp qua cổng thanh toán nền tảng (+). ref = {@code invoice_subscriptions.id}.</li>
 *   <li>{@link #FEE} — phí của một buổi gia sư Talent đã dạy (−). ref = buổi + placement.</li>
 *   <li>{@link #FEE_REVERSAL} — buổi đã tính phí rồi bị huỷ: trả đúng phí của buổi đó vào ví (+).</li>
 *   <li>{@link #EXTRA_POST} / {@link #BOOST} / {@link #UNLOCK_CONTACT} — Talent Lite trả Credits theo hành động (−): tin thứ 4
 *       trở đi, đẩy tin 7 ngày, mở liên hệ gia sư chủ động tìm.</li>
 *   <li>{@link #HOME_SLOT} — suất "Lên trang chủ" 7 ngày (−), đã gồm Đẩy top.</li>
 *   <li>{@link #BUMP} — "Làm mới tin": kéo tin tự nhiên lên đầu danh sách (−), tối đa 1 lần mỗi ngày.</li>
 *   <li>{@link #EXPIRY} — Credits của một lô hết hạn 12 tháng (−), một dòng cho mỗi lô.</li>
 * </ul>
 */
public enum TalentWalletEntryType {
    TOPUP,
    FEE,
    FEE_REVERSAL,
    EXTRA_POST,
    BOOST,
    UNLOCK_CONTACT,
    HOME_SLOT,
    BUMP,
    EXPIRY;

    /** Các loại trừ Credits theo hành động của Lite — {@code TalentWalletService.charge} chỉ nhận những loại này. */
    public boolean isLiteCharge() {
        return this == EXTRA_POST || this == BOOST || this == UNLOCK_CONTACT || this == HOME_SLOT || this == BUMP;
    }
}
