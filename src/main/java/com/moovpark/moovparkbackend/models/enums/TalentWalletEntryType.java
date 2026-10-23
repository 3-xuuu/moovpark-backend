package com.moovpark.moovparkbackend.models.enums;

/**
 * Loại dòng sổ ví phí Talent ({@code talent_wallet_ledger.entry_type}). Cố ý KHÔNG có loại hoàn / rút tiền: số dư
 * không ra khỏi ví.
 *
 * <ul>
 *   <li>{@link #TOPUP} — nạp qua cổng thanh toán nền tảng (+). ref = {@code invoice_subscriptions.id}.</li>
 *   <li>{@link #FEE} — phí của một buổi gia sư Talent đã dạy (−). ref = buổi + placement.</li>
 *   <li>{@link #FEE_REVERSAL} — buổi đã tính phí rồi bị huỷ: trả đúng phí của buổi đó vào ví (+).</li>
 * </ul>
 */
public enum TalentWalletEntryType {
    TOPUP,
    FEE,
    FEE_REVERSAL
}
