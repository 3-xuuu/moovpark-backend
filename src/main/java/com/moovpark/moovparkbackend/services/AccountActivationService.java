package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.ActivationChannel;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Kích hoạt tài khoản tạo hộ (import Excel, convert lead) — thay cho mật khẩu mặc định.
 *
 * <p>Vòng đời: {@link #issue} lúc tạo user (is_active=false, mật khẩu ngẫu nhiên)
 * → người dùng nhận link (EMAIL) hoặc mã in tay (CODE) → {@link #redeem} tự đặt mật
 * khẩu → is_active=true. Mã chỉ dùng 1 lần; phát lại = mã cũ vô hiệu.
 */
public interface AccountActivationService {

    /** Mã thô chỉ tồn tại trong bộ nhớ ở lượt gọi này — DB chỉ giữ hash. */
    record Issued(Integer userId, ActivationChannel channel, String rawCode, LocalDateTime expiresAt) {}

    /** Kết quả tra cứu để admin in danh sách mã: 1 dòng / 1 tài khoản chưa kích hoạt. */
    record PendingAccount(Integer userId, Integer parentId, String fullName, String phone, String email,
                          ActivationChannel channel, LocalDateTime expiresAt, LocalDateTime createdAt) {}

    /**
     * Phát mã cho user (vô hiệu mọi mã cũ). Kênh tự chọn: có email → EMAIL (gửi link sau
     * commit), không → CODE (không gửi gì, staff lấy mã qua {@link #reissueCode}).
     * Gọi TRONG transaction tạo user.
     */
    Issued issue(User user, Integer issuedByUserId);

    /** Staff phát lại mã CODE để in/giao tay (bất kể user có email hay không). */
    Issued reissueCode(Integer userId, Integer issuedByUserId);

    /** Như {@link #reissueCode} nhưng đi từ parentId + kiểm tra PH thuộc tenant của staff. */
    Issued reissueCodeForParent(Integer parentId, Integer rootPartnerId, Integer issuedByUserId);

    /** Người dùng gửi lại link qua email (chỉ khi tài khoản có email và chưa kích hoạt). */
    void resendEmail(String identifier, String clientIp);

    /**
     * Người dùng nhập (định danh + mã + mật khẩu mới). {@code identifier} = email hoặc SĐT
     * (bắt buộc với CODE; với link EMAIL có thể để trống vì token đủ dài).
     */
    void redeem(String identifier, String rawCode, String newPassword, String clientIp);

    /** Tài khoản PH chưa kích hoạt của 1 root tenant — cho màn in mã. */
    List<PendingAccount> pendingParents(Integer rootPartnerId);
}
