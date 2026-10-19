package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.ConsentPurpose;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Sổ đồng ý xử lý dữ liệu theo từng mục đích (audit A13-01/Q37, nền cho C9). Append-only: mỗi lần phụ huynh
 * tick/bỏ tick hoặc nhân viên nhập phiếu giấy ghi một dòng mới — không update dòng cũ, để giữ lịch sử ai đồng
 * ý/rút đồng ý lúc nào. Trạng thái hiện tại = dòng mới nhất theo (parentId, purpose), xem
 * {@code ParentConsentService#status}.
 */
@Entity
@Table(name = "parent_consents")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ParentConsent extends BaseEntity {

    @Column(name = "parent_id", nullable = false)
    private Integer parentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "purpose", nullable = false, length = 32)
    private ConsentPurpose purpose;

    @Column(nullable = false)
    private boolean granted;

    /** WEBSITE | APP | STAFF | PAPER — nơi/cách thu được đồng ý. */
    @Column(length = 16)
    private String source;

    /** Phiên bản thông báo xử lý dữ liệu phụ huynh đã đọc lúc đồng ý; null = chưa gắn được (dữ liệu cũ). */
    @Column(name = "notice_version", length = 32)
    private String noticeVersion;

    /** Nhân viên nhập hộ (phiếu giấy); null = phụ huynh tự thao tác trên web/app. */
    @Column(name = "actor_user_id")
    private Integer actorUserId;
}
