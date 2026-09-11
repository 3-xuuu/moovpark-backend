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
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String phone;

    /** HMAC-SHA256(chữ số của phone) — tra cứu chính xác. NULL = row cũ chưa backfill. */
    @Column(name = "phone_hash", length = 64)
    private String phoneHash;

    /** 4 số cuối plaintext — tra cứu một phần (gõ đuôi số). */
    @Column(name = "phone_tail", length = 8)
    private String phoneTail;

    /**
     * WHY KHÔNG mã hoá email?
     * -> Dùng để đăng nhập + dedupe import (exact-match/UNIQUE ở User/Parent/Teacher/
     *    Partner/Staff...) và LIKE search. Cần blind index cho cả cụm bảng + đổi
     *    luồng login — việc riêng, chưa làm.
     */
    private String email;

    @PrePersist
    @PreUpdate
    void syncPhoneIndex() {
        var index = com.moovpark.moovparkbackend.utils.PhoneBlindIndex.instance();
        if (index == null) return; // context chưa lên — backfill runner sẽ vá sau.
        this.phoneHash = index.hash(phone);
        this.phoneTail = com.moovpark.moovparkbackend.utils.PhoneBlindIndex.tail(phone);
    }

    /** Mã hoá at rest (AES-256-GCM) — địa chỉ không dùng cho tra cứu/search ở đâu. */
    @Nationalized
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String address;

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
