package com.moovpark.moovparkbackend.services.crm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Ràng buộc của V104_17 chạy trên DB thật (Flyway đã áp migration): các luật này là lưới an toàn cuối khi code có lỗi, nên
 * phải thử trực tiếp bằng SQL, không qua service. Mỗi test tự tạo và tự dọn account của mình.
 */
@SpringBootTest
@ActiveProfiles("test")
class CrmDealMigrationIT {

    @Autowired JdbcTemplate jdbc;

    private Integer account(String suffix) {
        return jdbc.queryForObject("INSERT INTO crm_accounts (name, name_key, country) VALUES (?, ?, 'VN') RETURNING id",
                Integer.class, "mig " + suffix, "mig " + suffix);
    }

    private void cleanup(Integer accountId) {
        jdbc.update("DELETE FROM crm_accounts WHERE id = ?", accountId); // deals đi theo (ON DELETE CASCADE)
    }

    @Test
    @DisplayName("Deal chỉ có closed_at khi đã đóng (WON/LOST), và ngược lại")
    void closedAtMatchesClosedStage() {
        Integer a = account(UUID.randomUUID().toString());
        try {
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "INSERT INTO crm_deals (account_id, country, currency, stage) VALUES (?, 'VN', 'VND', 'WON')", a));
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "INSERT INTO crm_deals (account_id, country, currency, stage, closed_at) VALUES (?, 'VN', 'VND', 'NEW', now())", a));
            jdbc.update("INSERT INTO crm_deals (account_id, country, currency, stage, closed_at) VALUES (?, 'VN', 'VND', 'WON', now())", a);
            jdbc.update("INSERT INTO crm_deals (account_id, country, currency, stage) VALUES (?, 'VN', 'VND', 'DEMO')", a);
        } finally {
            cleanup(a);
        }
    }

    @Test
    @DisplayName("Chỉ nhận VND/USD, giá trị không âm, giai đoạn nằm trong 6 giá trị")
    void currencyValueAndStageAreChecked() {
        Integer a = account(UUID.randomUUID().toString());
        try {
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "INSERT INTO crm_deals (account_id, country, currency) VALUES (?, 'SG', 'SGD')", a));
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "INSERT INTO crm_deals (account_id, country, currency, value) VALUES (?, 'VN', 'VND', -1)", a));
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "INSERT INTO crm_deals (account_id, country, currency, stage) VALUES (?, 'VN', 'VND', 'MAYBE')", a));
        } finally {
            cleanup(a);
        }
    }

    @Test
    @DisplayName("Xoá account kéo theo deal và lịch sử giai đoạn của nó")
    void deletingAccountCascadesToDeals() {
        Integer a = account(UUID.randomUUID().toString());
        Integer deal = jdbc.queryForObject(
                "INSERT INTO crm_deals (account_id, country, currency) VALUES (?, 'VN', 'VND') RETURNING id", Integer.class, a);
        jdbc.update("INSERT INTO crm_deal_stage_events (deal_id, to_stage) VALUES (?, 'NEW')", deal);

        cleanup(a);

        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM crm_deals WHERE id = ?", Integer.class, deal));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM crm_deal_stage_events WHERE deal_id = ?", Integer.class, deal));
    }

    @Test
    @DisplayName("Vòng đời của khách chỉ nhận 5 giá trị và mặc định là LEAD")
    void lifecycleIsConstrainedWithDefault() {
        String email = "mig-" + UUID.randomUUID() + "@test.local";
        String hash = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
        Integer id = jdbc.queryForObject(
                "INSERT INTO crm_contacts (email, email_hash, source) VALUES (?, ?, 'MANUAL') RETURNING id", Integer.class, email, hash);
        try {
            assertEquals("LEAD", jdbc.queryForObject("SELECT lifecycle FROM crm_contacts WHERE id = ?", String.class, id));
            assertThrows(DataIntegrityViolationException.class,
                    () -> jdbc.update("UPDATE crm_contacts SET lifecycle = 'HOT' WHERE id = ?", id));
        } finally {
            jdbc.update("DELETE FROM crm_contacts WHERE id = ?", id);
        }
    }
}
