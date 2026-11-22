package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * AuditLog — vết 1 request GHI (POST/PUT/PATCH/DELETE) hoặc ĐỌC (GET) có JWT hợp lệ
 * trên hệ thống. Ghi bởi {@link com.moovpark.moovparkbackend.security.AuditLogFilter},
 * đọc qua {@link com.moovpark.moovparkbackend.services.AuditLogService}.
 *
 * WHY không map entity/action bị tác động (kiểu "Student #42 updated")?
 * -> Filter chạy ở tầng HTTP, không biết controller bên dưới đụng entity nào.
 *    Suy ra từ path (vd "/api/students/42") là đủ dùng cho mục đích audit
 *    ("ai gọi gì, lúc nào, từ đâu") mà không cần match từng controller.
 */
@Entity
@Table(name = "audit_logs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "occurred_at", nullable = false)
    @Builder.Default
    private LocalDateTime occurredAt = LocalDateTime.now();

    @Column(name = "actor_username")
    private String actorUsername;

    @Column(name = "actor_role")
    private String actorRole;

    @Column(name = "actor_partner_id")
    private Integer actorPartnerId;

    /** Root tenant (Center/Complex gốc) — zone con resolve lên cha để query gộp. */
    @Column(name = "root_partner_id")
    private Integer rootPartnerId;

    @Column(name = "http_method", nullable = false, length = 10)
    private String httpMethod;

    @Column(name = "path", nullable = false, length = 500)
    private String path;

    /** Query string thô (vd "partnerId=5&status=ACTIVE") — null nếu không có, xem V3 migration. */
    @Column(name = "query_string", length = 2000)
    private String queryString;

    @Column(name = "status_code", nullable = false)
    private Integer statusCode;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    /** TC-A-14: JSON {"field":{"before":..,"after":..}} for sensitive changes; null for plain request rows. */
    @Column(name = "change_detail", columnDefinition = "TEXT")
    private String changeDetail;
}
