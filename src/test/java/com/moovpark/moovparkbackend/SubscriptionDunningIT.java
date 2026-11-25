package com.moovpark.moovparkbackend;

import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.SubscriptionService;
import com.moovpark.moovparkbackend.services.payment.SubscriptionDunningService;
import com.moovpark.moovparkbackend.services.payment.SubscriptionExpiryJob;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** TC-F-04: dunning schedule, idempotency, downgrade after 7 days and restore on payment (real Postgres/Flyway). */
@SpringBootTest
@ActiveProfiles("test")
class SubscriptionDunningIT {

    @Autowired SubscriptionDunningService dunning;
    @Autowired SubscriptionExpiryJob expiryJob;
    @Autowired SubscriptionService subscriptions;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean EmailService email;

    @Test
    @DisplayName("Mail ngày 1/3/7 đúng một lần, hết 7 ngày hạ gói Free, thanh toán lại thì khôi phục")
    void reminders_demote_andRestoreOnPayment() {
        LocalDateTime due = LocalDateTime.now().minusDays(30).withNano(0);
        int partner = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, plan_name, is_trial, subscription_expiry, source_lang) "
                + "VALUES ('Dunning Tenant', 'CENTER', false, 'ROOT', 'Professional', false, ?, 'en') RETURNING id", Integer.class, due);
        String order = "DUN-" + UUID.randomUUID().toString().substring(0, 8);
        int inv = jdbc.queryForObject("INSERT INTO invoice_subscriptions (partner_id, order_id, email, total_amount, currency, payment_status, plan_name, "
                + "billing_period, purchase_type, created_at, due_date, einvoice_status, invoice_requested) VALUES (?, ?, 'owner@x.test', 3000000, 'VND', 'FAILED', 'Professional', 'MONTHLY', 'UPGRADE', ?, ?, 'NONE', false) RETURNING id",
                Integer.class, partner, order, due.minusDays(1), due);

        // before day 1: nothing
        assertThat(dunning.run(due.plusHours(12)).reminders()).isZero();
        // day 1, run twice -> exactly one mail
        assertThat(dunning.run(due.plusDays(1)).reminders()).isEqualTo(1);
        assertThat(dunning.run(due.plusDays(1).plusHours(5)).reminders()).isZero();
        verify(email, times(1)).sendEmail(eq("owner@x.test"), anyString(), anyString());
        assertThat(stage(inv)).isEqualTo(1);
        // day 2: still only the day-1 mail; day 3 -> second; day 7 -> third
        assertThat(dunning.run(due.plusDays(2)).reminders()).isZero();
        assertThat(dunning.run(due.plusDays(3)).reminders()).isEqualTo(1);
        assertThat(dunning.run(due.plusDays(7)).reminders()).isEqualTo(1);
        assertThat(dunning.run(due.plusDays(7)).reminders()).isZero();
        verify(email, times(3)).sendEmail(eq("owner@x.test"), anyString(), anyString());
        assertThat(plan(partner)).isEqualTo("Professional"); // exactly 7 days: not yet downgraded

        // expiry job must not demote while inside grace (30 days past expiry but invoice due only 7 days ago? use grace check)
        assertThat(dunning.inGrace(partnerEntity(partner), due.plusDays(7))).isTrue();

        // after the 7 days elapsed -> downgrade once
        var res = dunning.run(due.plusDays(8));
        assertThat(res.demotions()).isEqualTo(1);
        assertThat(plan(partner)).isEqualTo("Trial");
        assertThat(dunning.run(due.plusDays(9)).demotions()).isZero();
        assertThat(jdbc.queryForObject("SELECT dunning_demoted_at IS NOT NULL FROM invoice_subscriptions WHERE id = ?", Boolean.class, inv)).isTrue();
        verify(email, times(4)).sendEmail(eq("owner@x.test"), anyString(), anyString()); // 3 reminders + 1 downgrade notice

        // pay again: a FAILED order is terminal, so the retry is a NEW order; paying it restores the plan and closes dunning
        String retry = "RETRY-" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("INSERT INTO invoice_subscriptions (partner_id, order_id, email, total_amount, currency, payment_status, plan_name, billing_period, "
                + "purchase_type, created_at, einvoice_status, invoice_requested) VALUES (?, ?, 'owner@x.test', 3000000, 'VND', 'PENDING', 'Professional', 'MONTHLY', "
                + "'UPGRADE', now(), 'NONE', false)", partner, retry);
        subscriptions.applyPaidInvoice(retry, "TXN-1");
        assertThat(jdbc.queryForObject("SELECT dunning_closed_at IS NOT NULL FROM invoice_subscriptions WHERE id = ?", Boolean.class, inv)).isTrue();
        assertThat(plan(partner)).isEqualTo("Professional");
        assertThat(jdbc.queryForObject("SELECT subscription_expiry > now() FROM partners WHERE id = ?", Boolean.class, partner)).isTrue();
        assertThat(jdbc.queryForObject("SELECT is_trial FROM partners WHERE id = ?", Boolean.class, partner)).isFalse();
    }

    @Test
    @DisplayName("Thanh toán đơn khác của cùng tenant đóng dunning; trial/upgrade bỏ dở không bị nhắc hay hạ gói")
    void paymentClosesDunning_andNonRenewalsAreIgnored() {
        LocalDateTime due = LocalDateTime.now().minusDays(10).withNano(0);
        int paid = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, plan_name, is_trial, subscription_expiry) "
                + "VALUES ('Paid Tenant', 'CENTER', false, 'ROOT', 'Professional', false, ?) RETURNING id", Integer.class, due);
        int trial = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, plan_name, is_trial) "
                + "VALUES ('Trial Tenant', 'CENTER', false, 'ROOT', 'Trial', true) RETURNING id", Integer.class);
        int upgradeOnly = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, plan_name, is_trial, subscription_expiry) "
                + "VALUES ('Upgrade Tenant', 'CENTER', false, 'ROOT', 'Professional', false, ?) RETURNING id", Integer.class, LocalDateTime.now().plusDays(20));
        String mailTag = UUID.randomUUID().toString().substring(0, 6);
        insertInvoice(paid, "Professional", "FAILED", due, "paid-" + mailTag + "@x.test");
        insertInvoice(trial, "Professional", "FAILED", due, "trial-" + mailTag + "@x.test");
        insertInvoice(upgradeOnly, "Professional Plus", "PENDING", null, "up-" + mailTag + "@x.test");

        jdbc.update("UPDATE invoice_subscriptions SET dunning_closed_at = now() WHERE partner_id = ?", paid); // simulates closeOpenDunning after another order paid
        dunning.run(LocalDateTime.now());
        verify(email, times(0)).sendEmail(eq("paid-" + mailTag + "@x.test"), anyString(), anyString());
        verify(email, times(0)).sendEmail(eq("trial-" + mailTag + "@x.test"), anyString(), anyString());
        verify(email, times(0)).sendEmail(eq("up-" + mailTag + "@x.test"), anyString(), anyString());
        assertThat(plan(paid)).isEqualTo("Professional");
        assertThat(plan(upgradeOnly)).isEqualTo("Professional");
    }

    @Test
    @DisplayName("Gói trả phí hết hạn: job sinh hoá đơn gia hạn (due = ngày hết hạn) đúng một lần, sau đó nhắc/hạ gói theo lịch")
    void generatesRenewalInvoiceOnceAtExpiry() {
        jdbc.update("INSERT INTO subscription_plans (id,created_at,updated_at,code,display_name,features,is_active,is_purchasable,min_partners,sort_order) VALUES "
                + "(2,now(),now(),'PROFESSIONAL','Professional','[]',true,true,1,1) ON CONFLICT DO NOTHING");
        jdbc.update("INSERT INTO plan_pricing (id,base_price_sgd_cents,base_price_vnd,discount_percent,extra_partner_price_sgd_cents,extra_partner_price_vnd,plan_id,"
                + "student_block_price_sgd_cents,student_block_price_vnd,valid_from,yearly_discount_percent,base_price_eur_cents,extra_partner_price_eur_cents,"
                + "student_block_price_eur_cents,created_at) VALUES (2,11900,3000000,0,5000,1000000,2,2000,500000,now()-interval '1 day',10,10900,4500,1800,now()) ON CONFLICT DO NOTHING");
        LocalDateTime expiry = LocalDateTime.now().minusHours(12).withNano(0);
        int partner = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, plan_name, is_trial, subscription_expiry, country, partner_quota) "
                + "VALUES ('Renewal Tenant', 'CENTER', false, 'ROOT', 'Professional', false, ?, 'VN', 1) RETURNING id", Integer.class, expiry);
        assertThat(dunning.generateRenewalInvoices(LocalDateTime.now())).isGreaterThanOrEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM invoice_subscriptions WHERE partner_id = ? AND purchase_type = 'UPGRADE' AND payment_status = 'PENDING' AND due_date = ? AND plan_name = 'Professional'",
                Integer.class, partner, expiry)).isEqualTo(1);
        dunning.generateRenewalInvoices(LocalDateTime.now()); // second run: no duplicate
        assertThat(jdbc.queryForObject("SELECT count(*) FROM invoice_subscriptions WHERE partner_id = ?", Integer.class, partner)).isEqualTo(1);
    }

    @Test
    @DisplayName("Một tenant có hoá đơn gia hạn lỗi không ảnh hưởng tenant khác: vẫn nhận mail và dunning_stage được giữ (code review 25/11 nghi rollback-only, không tái hiện)")
    void failedRenewalInvoice_doesNotRollBackTheRun() {
        // tenant 1: paid plan that no longer exists -> prepareUpgradeCheckout throws while generating its renewal invoice
        LocalDateTime brokenExpiry = LocalDateTime.now().minusHours(2).withNano(0);
        int broken = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, plan_name, is_trial, subscription_expiry, country, partner_quota) "
                + "VALUES ('Broken Plan Tenant', 'CENTER', false, 'ROOT', 'NoSuchPlan', false, ?, 'VN', 1) RETURNING id", Integer.class, brokenExpiry);
        // tenant 2: healthy, one day overdue -> must get exactly the day-1 reminder in the same run
        LocalDateTime due = LocalDateTime.now().minusDays(1).minusHours(1).withNano(0);
        int healthy = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, plan_name, is_trial, subscription_expiry, source_lang) "
                + "VALUES ('Healthy Tenant', 'CENTER', false, 'ROOT', 'Professional', false, ?, 'en') RETURNING id", Integer.class, due);
        insertInvoice(healthy, "Professional", "FAILED", due, "healthy-owner@x.test");
        int inv = jdbc.queryForObject("SELECT id FROM invoice_subscriptions WHERE partner_id = ?", Integer.class, healthy);

        assertThat(dunning.run(LocalDateTime.now()).reminders()).isEqualTo(1);

        verify(email, times(1)).sendEmail(eq("healthy-owner@x.test"), anyString(), anyString());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM invoice_subscriptions WHERE partner_id = ?", Integer.class, broken))
                .as("the broken tenant must not get an invoice").isZero();
        assertThat(stage(inv)).isEqualTo(1); // the stage survives: the failing tenant must not undo this run
    }

    @Test
    @DisplayName("Hạ gói có lịch: hoá đơn gia hạn lập cho gói THẤP hơn, trả tiền thì đổi gói và xoá lịch (code review 25/11)")
    void scheduledDowngrade_isAppliedByTheRenewalInvoice() {
        jdbc.update("INSERT INTO subscription_plans (id,created_at,updated_at,code,display_name,features,is_active,is_purchasable,min_partners,sort_order) VALUES "
                + "(2,now(),now(),'PROFESSIONAL','Professional','[]',true,true,1,1) ON CONFLICT DO NOTHING");
        jdbc.update("INSERT INTO plan_pricing (id,base_price_sgd_cents,base_price_vnd,discount_percent,extra_partner_price_sgd_cents,extra_partner_price_vnd,plan_id,"
                + "student_block_price_sgd_cents,student_block_price_vnd,valid_from,yearly_discount_percent,base_price_eur_cents,extra_partner_price_eur_cents,"
                + "student_block_price_eur_cents,created_at) VALUES (2,11900,3000000,0,5000,1000000,2,2000,500000,now()-interval '1 day',10,10900,4500,1800,now()) ON CONFLICT DO NOTHING");
        LocalDateTime expiry = LocalDateTime.now().minusHours(12).withNano(0);
        int partner = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, plan_name, scheduled_plan_name, is_trial, subscription_expiry, country, partner_quota) "
                + "VALUES ('Downgrade Tenant', 'CENTER', false, 'ROOT', 'Professional Plus', 'Professional', false, ?, 'VN', 1) RETURNING id", Integer.class, expiry);

        assertThat(dunning.generateRenewalInvoices(LocalDateTime.now())).isGreaterThanOrEqualTo(1);
        // the renewal is billed for the scheduled LOWER plan, not for the plan being left
        assertThat(jdbc.queryForObject("SELECT count(*) FROM invoice_subscriptions WHERE partner_id = ? AND purchase_type = 'UPGRADE' AND payment_status = 'PENDING' AND plan_name = 'Professional'",
                Integer.class, partner)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM invoice_subscriptions WHERE partner_id = ? AND plan_name = 'Professional Plus'", Integer.class, partner)).isZero();
        // still on the old plan until the renewal is paid, and the second run adds no duplicate
        assertThat(plan(partner)).isEqualTo("Professional Plus");
        dunning.generateRenewalInvoices(LocalDateTime.now());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM invoice_subscriptions WHERE partner_id = ?", Integer.class, partner)).isEqualTo(1);

        // overdue reminders are sent for that invoice even though its plan differs from the current one
        jdbc.update("UPDATE invoice_subscriptions SET email = 'downgrade-owner@x.test' WHERE partner_id = ?", partner);
        LocalDateTime due = jdbc.queryForObject("SELECT due_date FROM invoice_subscriptions WHERE partner_id = ?", LocalDateTime.class, partner);
        dunning.run(due.plusDays(1)); // the run is global (other tenants of this shared test DB may be processed too): assert on this tenant only
        verify(email, times(1)).sendEmail(eq("downgrade-owner@x.test"), anyString(), anyString());

        // paying it switches the plan and clears the schedule
        String order = jdbc.queryForObject("SELECT order_id FROM invoice_subscriptions WHERE partner_id = ?", String.class, partner);
        subscriptions.applyPaidInvoice(order, "TXN-DOWNGRADE");
        assertThat(plan(partner)).isEqualTo("Professional");
        assertThat(jdbc.queryForObject("SELECT scheduled_plan_name IS NULL FROM partners WHERE id = ?", Boolean.class, partner)).isTrue();
    }

    @Test
    @DisplayName("Hạ gói có lịch nhưng không trả hoá đơn gia hạn: hết thời gian ân hạn thì về Trial và xoá lịch")
    void scheduledDowngrade_unpaidFallsToTrial() {
        LocalDateTime due = LocalDateTime.now().minusDays(30).withNano(0);
        int partner = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, plan_name, scheduled_plan_name, is_trial, subscription_expiry, source_lang) "
                + "VALUES ('Unpaid Downgrade Tenant', 'CENTER', false, 'ROOT', 'Professional Plus', 'Professional', false, ?, 'en') RETURNING id", Integer.class, due);
        insertInvoice(partner, "Professional", "FAILED", due, "unpaid-owner@x.test");

        dunning.run(due.plusDays(8)); // the due reminder goes first (the downgrade follows on the next run)
        assertThat(plan(partner)).isEqualTo("Professional Plus");
        dunning.run(due.plusDays(9));
        assertThat(plan(partner)).isEqualTo("Trial");
        assertThat(jdbc.queryForObject("SELECT scheduled_plan_name IS NULL FROM partners WHERE id = ?", Boolean.class, partner)).isTrue();
    }

    @Test
    @DisplayName("Một tenant làm prepareUpgradeCheckout ném lỗi không được làm rollback cả lượt sinh hoá đơn gia hạn (code review 25/11)")
    void renewalInvoiceGeneration_survivesOneTenantFailing() {
        jdbc.update("INSERT INTO subscription_plans (id,created_at,updated_at,code,display_name,features,is_active,is_purchasable,min_partners,sort_order) VALUES "
                + "(2,now(),now(),'PROFESSIONAL','Professional','[]',true,true,1,1) ON CONFLICT DO NOTHING");
        jdbc.update("INSERT INTO plan_pricing (id,base_price_sgd_cents,base_price_vnd,discount_percent,extra_partner_price_sgd_cents,extra_partner_price_vnd,plan_id,"
                + "student_block_price_sgd_cents,student_block_price_vnd,valid_from,yearly_discount_percent,base_price_eur_cents,extra_partner_price_eur_cents,"
                + "student_block_price_eur_cents,created_at) VALUES (2,11900,3000000,0,5000,1000000,2,2000,500000,now()-interval '1 day',10,10900,4500,1800,now()) ON CONFLICT DO NOTHING");
        LocalDateTime expiry = LocalDateTime.now().minusHours(3).withNano(0);
        // 'Professional Plus' has no plan/pricing row in this test database -> prepareUpgradeCheckout throws for this tenant
        int broken = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, plan_name, is_trial, subscription_expiry, country, partner_quota) "
                + "VALUES ('Failing Renewal Tenant', 'CENTER', false, 'ROOT', 'Professional Plus', false, ?, 'VN', 1) RETURNING id", Integer.class, expiry);
        int healthy = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, plan_name, is_trial, subscription_expiry, country, partner_quota) "
                + "VALUES ('Healthy Renewal Tenant', 'CENTER', false, 'ROOT', 'Professional', false, ?, 'VN', 1) RETURNING id", Integer.class, expiry);

        // must not throw UnexpectedRollbackException at commit, and the healthy tenant keeps its invoice
        dunning.generateRenewalInvoices(LocalDateTime.now());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM invoice_subscriptions WHERE partner_id = ?", Integer.class, healthy)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM invoice_subscriptions WHERE partner_id = ?", Integer.class, broken)).isZero();
    }

    @Test
    @DisplayName("Job chạy trễ nhiều ngày: gửi mail mốc cao nhất trước, hạ gói ở lần chạy kế tiếp (mail ngày 7 không bị nuốt)")
    void lateFirstRunSendsFinalReminderBeforeDowngrade() {
        LocalDateTime due = LocalDateTime.now().minusDays(20).withNano(0);
        int partner = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, plan_name, is_trial, subscription_expiry) "
                + "VALUES ('Late Tenant', 'CENTER', false, 'ROOT', 'Professional', false, ?) RETURNING id", Integer.class, due);
        insertInvoice(partner, "Professional", "PENDING", due, "late@x.test");
        var first = dunning.run(due.plusDays(9));
        assertThat(first.reminders()).isEqualTo(1);
        assertThat(first.demotions()).isZero();
        assertThat(plan(partner)).isEqualTo("Professional");
        var second = dunning.run(due.plusDays(10));
        assertThat(second.reminders()).isZero();
        assertThat(second.demotions()).isEqualTo(1);
        assertThat(plan(partner)).isEqualTo("Trial");
        verify(email, times(2)).sendEmail(eq("late@x.test"), anyString(), anyString());
    }

    @Test
    @DisplayName("SubscriptionExpiryJob giữ gói trả phí trong thời gian ân hạn dunning, quá hạn ân hạn thì hạ như cũ")
    void expiryJobHonoursGrace() {
        LocalDateTime expired = LocalDateTime.now().minusDays(2).withNano(0);
        LocalDateTime longExpired = LocalDateTime.now().minusDays(12).withNano(0);
        int inGrace = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, plan_name, is_trial, subscription_expiry) "
                + "VALUES ('Grace Tenant', 'CENTER', false, 'ROOT', 'Professional', false, ?) RETURNING id", Integer.class, expired);
        int noInvoice = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, operated_by, plan_name, is_trial, subscription_expiry) "
                + "VALUES ('Plain Expired', 'CENTER', false, 'ROOT', 'Professional', false, ?) RETURNING id", Integer.class, longExpired);
        insertInvoice(inGrace, "Professional", "PENDING", expired, "g@x.test");

        expiryJob.scanAndDemoteExpiredSubscriptions();

        assertThat(plan(inGrace)).isEqualTo("Professional");
        assertThat(plan(noInvoice)).isEqualTo("Trial");
    }

    private void insertInvoice(int partner, String plan, String status, LocalDateTime due, String mail) {
        jdbc.update("INSERT INTO invoice_subscriptions (partner_id, order_id, email, total_amount, currency, payment_status, plan_name, billing_period, purchase_type, created_at, due_date, einvoice_status, invoice_requested) "
                + "VALUES (?, ?, ?, 1000, 'VND', ?, ?, 'MONTHLY', 'UPGRADE', now(), ?, 'NONE', false)", partner, "O-" + UUID.randomUUID(), mail, status, plan, due);
    }

    private int stage(int invoiceId) {
        return jdbc.queryForObject("SELECT dunning_stage FROM invoice_subscriptions WHERE id = ?", Integer.class, invoiceId);
    }

    private String plan(int partnerId) {
        return jdbc.queryForObject("SELECT plan_name FROM partners WHERE id = ?", String.class, partnerId);
    }

    private com.moovpark.moovparkbackend.models.Partner partnerEntity(int id) {
        return jdbcPartner(id);
    }

    @Autowired com.moovpark.moovparkbackend.repositories.PartnerRepository partnerRepository;

    private com.moovpark.moovparkbackend.models.Partner jdbcPartner(int id) {
        return partnerRepository.findById(id).orElseThrow();
    }
}
