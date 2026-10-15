package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.util.ArrayList;
import java.util.List;

/**
 * Parent â€” Phá»¥ huynh thuá»™c 1 Partner.
 */
@Entity
@Table(name = "parents")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Parent extends BaseEntity {

    @Column(name = "user_id")
    private Integer userId;

    /**
     * Phụ huynh đồng ý nhận tin ưu đãi / mời quay lại của trung tâm (V74). Mặc định CHƯA đồng ý; chỉ tin chiến dịch mời quay lại cần
     * cờ này (thông báo vận hành về con mình không cần).
     */
    @Column(name = "marketing_consent", nullable = false)
    private boolean marketingConsent;

    @Column(name = "marketing_consent_at")
    private java.time.LocalDateTime marketingConsentAt;

    /** APP (phụ huynh tự bật) | STAFF (nhân viên ghi nhận khi phụ huynh đồng ý trực tiếp). */
    @Column(name = "marketing_consent_source", length = 16)
    private String marketingConsentSource;

    @Column(name = "partner_id", nullable = false)
    private int partnerId;

    @Column(name = "full_name", columnDefinition = "VARCHAR(255)")
    private String fullName;

    /**
     * Mã hoá at rest (AES-256-GCM). Lễ tân tra cứu HS theo SĐT phụ huynh nên KHÔNG
     * search trực tiếp cột này được — tra qua 2 cột blind index bên dưới, tự đồng
     * bộ ở {@link #syncPhoneIndex()} mỗi lần persist/update (mọi đường ghi —
     * builder/setter/import — đều đi qua callback nên không cần sửa từng writer).
     * Xem {@link com.moovpark.moovparkbackend.utils.PhoneBlindIndex}.
     */
    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String phone;

    /** HMAC-SHA256(chữ số của phone) — tra cứu chính xác. NULL = row cũ chưa backfill. */
    @Column(name = "phone_hash", length = 64)
    private String phoneHash;

    /** 4 số cuối plaintext — tra cứu một phần (gõ đuôi số). */
    @Column(name = "phone_tail", length = 8)
    private String phoneTail;

    /**
     * Mã hoá at rest. findByEmail + search đi qua {@link #emailHash} (exact-match,
     * lowercase) — search một phần email không còn, gõ đủ email hoặc tìm theo tên.
     */
    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String email;

    /** HMAC-SHA256(lowercase email) — NULL = row cũ chưa backfill. */
    @Column(name = "email_hash", length = 64)
    private String emailHash;

    @PrePersist
    @PreUpdate
    void syncBlindIndexes() {
        var phoneIndex = com.moovpark.moovparkbackend.utils.PhoneBlindIndex.instance();
        if (phoneIndex != null) { // context chưa lên — backfill runner sẽ vá sau.
            this.phoneHash = phoneIndex.hash(phone);
            this.phoneTail = com.moovpark.moovparkbackend.utils.PhoneBlindIndex.tail(phone);
        }
        var idIndex = com.moovpark.moovparkbackend.utils.IdentityBlindIndex.instance();
        if (idIndex != null) this.emailHash = idIndex.hash(email);
    }

    /** Mã hoá at rest (AES-256-GCM) — địa chỉ không dùng cho tra cứu/search ở đâu. */
    @Column(columnDefinition = "TEXT")
    @Nationalized
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String address;

    /**
     * Ngôn ngữ PH tự chọn ở family-web (vi/en/…), NULL = chưa từng đổi. Dùng để
     * Moov AI viết nháp báo cáo đúng ngôn ngữ PH đọc (không phải ngôn ngữ giao
     * diện của GV/admin bấm "AI gợi ý") — xem ReportServiceImpl.generateAiDraft.
     */
    @Column(name = "preferred_lang", length = 8)
    private String preferredLang;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", insertable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @OneToMany(mappedBy = "parent", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ParentClass> parentClasses = new ArrayList<>();
}
