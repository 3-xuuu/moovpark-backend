package com.moovpark.moovparkbackend.services.crm;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Tính mức sử dụng MoovOS của mọi account đã nối tenant bằng MỘT câu upsert theo tập hợp (không mỗi account một câu).
 *
 * <ul>
 *   <li>học sinh đang học: {@code students.root_tenant_id = partner_id} và {@code status = 'ACTIVE'};</li>
 *   <li>lớp đang mở: lớp chưa đóng ({@code closed_at IS NULL}) của tenant hoặc các nút con của nó (chi nhánh, khu);</li>
 *   <li>hoạt động gần nhất: {@code max(audit_logs.occurred_at)} theo tenant gốc (có index {@code (root_partner_id, occurred_at DESC)}).</li>
 * </ul>
 *
 * <p>WHY tính sẵn: ba phép đếm trên bảng lớn của tenant không nên chạy mỗi lần sales mở một hồ sơ. Idempotent, hai node
 * chạy cùng lúc chỉ tốn công thừa.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmAccountUsageService {

    private final JdbcTemplate jdbc;

    /** @return số account được tính lại */
    @org.springframework.transaction.annotation.Transactional
    public int recomputeAll() {
        // Account đã gỡ liên kết tenant: bỏ dòng cũ để số liệu của tenant trước không nằm lại mãi.
        jdbc.update("DELETE FROM crm_account_usage u WHERE NOT EXISTS (SELECT 1 FROM crm_accounts a WHERE a.id = u.account_id AND a.partner_id IS NOT NULL)");
        return jdbc.update("""
                WITH RECURSIVE tree(id, root_id) AS (
                    SELECT id, id FROM partners WHERE parent_id IS NULL
                    UNION ALL
                    SELECT p.id, t.root_id FROM partners p JOIN tree t ON p.parent_id = t.id
                )
                INSERT INTO crm_account_usage (account_id, partner_id, active_students, open_classes, last_activity_at, computed_at)
                SELECT a.id, a.partner_id,
                       (SELECT count(*) FROM students s WHERE s.root_tenant_id = a.partner_id AND s.status = 'ACTIVE'),
                       (SELECT count(*) FROM classes c JOIN tree t ON t.id = c.partner_id
                         WHERE t.root_id = a.partner_id AND c.closed_at IS NULL),
                       (SELECT max(l.occurred_at) FROM audit_logs l WHERE l.root_partner_id = a.partner_id),
                       now()
                FROM crm_accounts a WHERE a.partner_id IS NOT NULL
                ON CONFLICT (account_id) DO UPDATE SET partner_id = EXCLUDED.partner_id, active_students = EXCLUDED.active_students,
                    open_classes = EXCLUDED.open_classes, last_activity_at = EXCLUDED.last_activity_at,
                    computed_at = EXCLUDED.computed_at
                """);
    }
}
