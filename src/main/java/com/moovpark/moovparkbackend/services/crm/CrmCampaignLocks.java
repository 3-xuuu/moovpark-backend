package com.moovpark.moovparkbackend.services.crm;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Khoá tuần tự việc xếp hàng chiến dịch. Một khoá duy nhất, không phải khoá từng khách: chiến dịch 20.000 người giữ
 * 20.000 khoá advisory sẽ đụng trần bảng khoá của Postgres ({@code max_locks_per_transaction × max_connections}).
 *
 * <p>Đánh đổi: các campaign xếp hàng lần lượt thay vì song song. Job chỉ chạy vài campaign mỗi tick nên chi phí thấp,
 * còn khoá từng bucket lại có thể deadlock khi hai campaign quét cùng tập khách theo thứ tự khác nhau. Khoá advisory
 * gắn với transaction hiện tại, tự nhả khi commit/rollback.</p>
 */
final class CrmCampaignLocks {

    private CrmCampaignLocks() {}

    static void lockQueue(JdbcTemplate jdbc) {
        jdbc.query("SELECT pg_advisory_xact_lock(hashtext('crm.campaign.queue'))", rs -> null);
    }
}
