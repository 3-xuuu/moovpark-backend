package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * Cài đặt riêng của người dùng CRM. Không có dòng nghĩa là mọi giá trị là mặc định (không vắng mặt, ngôn ngữ theo nước).
 */
@Entity
@Table(name = "crm_user_settings")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmUserSettings {

    @Id
    @Column(name = "user_id")
    private Integer userId;

    @Column(name = "display_name", length = 120)
    private String displayName;

    /** Chữ ký chữ tự do kiểu cũ. Chỉ dùng khi người dùng chưa điền các ô chữ ký có cấu trúc bên dưới. */
    @Column(columnDefinition = "TEXT")
    private String signature;

    /** Chức danh trong chữ ký, ví dụ "Chuyên viên kinh doanh". */
    @Column(name = "job_title", length = 80)
    private String jobTitle;

    @Column(length = 30)
    private String phone;

    /** Số Zalo; chữ ký dựng link {@code https://zalo.me/<số>}. */
    @Column(length = 30)
    private String zalo;

    /** Một dòng ngắn cuối chữ ký (giờ làm việc, lời chào...). */
    @Column(name = "signature_note", length = 300)
    private String signatureNote;

    /** Đã điền ít nhất một ô chữ ký có cấu trúc: từ đó bỏ qua chữ ký tự do kiểu cũ. */
    public boolean hasStructuredSignature() {
        return notBlank(jobTitle) || notBlank(phone) || notBlank(zalo) || notBlank(signatureNote);
    }

    private static boolean notBlank(String v) {
        return v != null && !v.isBlank();
    }

    @Column(length = 40)
    private String zone;

    @Column(length = 10)
    private String locale;

    /** Mã ngôn ngữ cách nhau dấu phẩy, ví dụ {@code vi,en}. Đọc qua {@link #languageList()}. */
    @Column(length = 100)
    private String languages;

    @Column(name = "away_from")
    private LocalDateTime awayFrom;

    @Column(name = "away_until")
    private LocalDateTime awayUntil;

    /** Giờ nhận tóm tắt sáng theo giờ địa phương của người dùng; null = 08:00. */
    @Column(name = "digest_at")
    private java.time.LocalTime digestAt;

    @Column(name = "notification_prefs", columnDefinition = "TEXT")
    private String notificationPrefs;

    /** Phần trước @ của địa chỉ trả lời, ví dụ {@code lan.nguyen}. Sinh lười ở lần gửi đầu, luôn chữ thường, duy nhất. */
    @Column(name = "reply_alias", length = 64)
    private String replyAlias;

    /** Bản sao thư khách trả lời về hộp thư của sales: {@code OFF}, {@code NOTIFY} (chỉ báo có thư) hoặc {@code FULL}. */
    @Column(name = "reply_copy", nullable = false, length = 10)
    @Builder.Default
    private String replyCopy = "NOTIFY";

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    public List<String> languageList() {
        if (languages == null || languages.isBlank()) return List.of();
        return Arrays.stream(languages.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    /** Đang vắng mặt tại {@code now}: không được chia lead mới. {@code awayUntil} trống nghĩa là vắng tới khi tự tắt. */
    public boolean awayAt(LocalDateTime now) {
        if (awayFrom == null && awayUntil == null) return false;
        boolean started = awayFrom == null || !now.isBefore(awayFrom);
        boolean notEnded = awayUntil == null || now.isBefore(awayUntil);
        return started && notEnded;
    }
}
