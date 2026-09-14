package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * PaymentSenderInfo — người THỰC chuyển tiền, tách khỏi "người nộp trên hệ thống"
 * (parentId). Bố chuyển hộ mẹ, ông bà chuyển hộ cháu là chuyện thường; sao kê
 * ngân hàng hiện tên chủ tài khoản gửi, không hiện tên phụ huynh trong app.
 *
 * <p>Dùng chung cho {@code invoices} và {@code manual_payment_proofs} (cùng tên
 * cột, xem V20260914_01). Nguồn giá trị: PH tự khai lúc nộp ảnh (chưa xác thực —
 * UI phải ghi rõ) hoặc staff gõ từ sao kê lúc xác nhận tay. Luồng cổng online để
 * trống (vendor không trả tên người gửi theo cách thống nhất).</p>
 *
 * <p>Hibernate trả embedded = null khi mọi cột null — caller luôn null-check.</p>
 */
@Embeddable
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentSenderInfo {

    /** Tên chủ tài khoản gửi như hiện trên sao kê / biên lai. */
    @Column(name = "sender_name", length = 255)
    private String senderName;

    @Column(name = "sender_bank", length = 100)
    private String senderBank;

    /** 4 số cuối STK gửi — đủ để đối chiếu sao kê, không lưu cả số. */
    @Column(name = "sender_account_last4", length = 4)
    private String senderAccountLast4;

    /** Thời điểm chuyển theo người khai (khác submittedAt/confirmedAt của hệ thống). */
    @Column(name = "transferred_at")
    private LocalDateTime transferredAt;

    /** Mã giao dịch ngân hàng hoặc nội dung chuyển khoản. */
    @Column(name = "transfer_ref", length = 100)
    private String transferRef;

    /** Chuẩn hoá input tự khai: trim, rỗng → null, last4 chỉ giữ 4 ký tự cuối. Trả null nếu trống hết. */
    public static PaymentSenderInfo of(String senderName, String senderBank, String senderAccountLast4,
                                       LocalDateTime transferredAt, String transferRef) {
        String name = clean(senderName, 255);
        String bank = clean(senderBank, 100);
        String last4 = clean(senderAccountLast4, 64);
        if (last4 != null && last4.length() > 4) last4 = last4.substring(last4.length() - 4);
        String ref = clean(transferRef, 100);
        if (name == null && bank == null && last4 == null && transferredAt == null && ref == null) {
            return null;
        }
        return new PaymentSenderInfo(name, bank, last4, transferredAt, ref);
    }

    public boolean hasSenderName() {
        return senderName != null && !senderName.isBlank();
    }

    private static String clean(String value, int max) {
        if (value == null) return null;
        String v = value.trim();
        if (v.isEmpty()) return null;
        return v.length() > max ? v.substring(0, max) : v;
    }
}
