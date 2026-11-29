package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.services.talent.TalentAdminDirectoryService.ClassDetail;
import com.moovpark.moovparkbackend.services.talent.TalentAdminDirectoryService.LiteDetail;
import com.moovpark.moovparkbackend.services.talent.TalentAdminDirectoryService.TutorDetail;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Danh sách chi tiết Talent của SYSTEM_ADMIN chạy trên PostgreSQL thật: ánh xạ cột, lọc, tìm kiếm, phân trang. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TalentAdminDirectoryIT {

    @Autowired TalentAdminDirectoryService service;
    @Autowired TalentAdminOverviewService overviewService;
    @Autowired JdbcTemplate jdbc;

    private int liteId;
    private int tutorId;
    private int classId;

    @BeforeEach
    void seed() {
        liteId = jdbc.queryForObject("INSERT INTO partners (name, partner_type, is_verified, tenant_kind, org_type) "
                + "VALUES ('Trung tâm Ánh Dương_100%', 'PARTNER', false, 'TALENT_LITE', 'CENTER') RETURNING id", Integer.class);
        jdbc.update("INSERT INTO partners (name, partner_type, is_verified, tenant_kind, org_type, status) "
                + "VALUES ('Trường Bị Khoá', 'PARTNER', false, 'TALENT_LITE', 'SCHOOL', 'SUSPENDED')");
        int wallet = jdbc.queryForObject("INSERT INTO talent_wallets (root_partner_id, currency_code, balance) VALUES (?, 'VND', 50000) RETURNING id",
                Integer.class, liteId);
        jdbc.update("INSERT INTO talent_wallet_ledger (wallet_id, entry_type, amount, balance_after, idempotency_key) "
                + "VALUES (?, 'BOOST', -20000, 30000, 'dir-it-1')", wallet);
        jdbc.update("INSERT INTO job_posts (partner_id, title, slug, employment_type, country, status) "
                + "VALUES (?, 'Gia sư Toán', 'gia-su-toan-dir-it', 'PART_TIME', 'VN', 'PUBLISHED')", liteId);
        tutorId = jdbc.queryForObject("INSERT INTO talent_profiles (email, full_name, headline) VALUES ('x@example.test', 'Nguyễn Gia Sư', 'Toán 9') RETURNING id",
                Integer.class);
        jdbc.update("INSERT INTO talent_certificates (talent_profile_id, name, verified_at) VALUES (?, 'IELTS 7.5', now())", tutorId);
        jdbc.update("INSERT INTO talent_roster (partner_id, talent_profile_id, status, invited_at) VALUES (?, ?, 'CONSENTED', now())", liteId, tutorId);
        classId = jdbc.queryForObject("INSERT INTO talent_classes (slug, subject, grade_levels, schedule_slots, fee_amount, fee_unit, parent_name, "
                + "parent_phone, parent_email, parent_email_hash, consented_at, status, expires_at) "
                + "VALUES ('lop-toan-dir-it', 'MATH', 'GRADE_9', 'MON_EVENING', 200000, 'SESSION', 'enc', 'enc', 'enc', 'h', now(), 'PUBLISHED', now() + interval '10 day') "
                + "RETURNING id", Integer.class);
        jdbc.update("INSERT INTO talent_class_takes (class_id, taker_type, taker_ref, status) VALUES (?, 'TUTOR', ?, 'PENDING')", classId, tutorId);
    }

    @Test
    @DisplayName("Lite: liệt kê, tìm kiếm có ký tự đặc biệt, lọc theo trạng thái, chi tiết")
    void lites() {
        assertThat(service.lites(null, null, null, null, null).total()).isEqualTo(2);
        // % và _ trong ô tìm kiếm là chữ thường, không phải mẫu khớp tuỳ ý.
        assertThat(service.lites("_100%", null, null, 0, 20).items()).hasSize(1);
        assertThat(service.lites("ánh%dương", null, null, 0, 20).items()).isEmpty();
        assertThat(service.lites(null, "suspended", null, 0, 20).items()).extracting("name").containsExactly("Trường Bị Khoá");
        assertThat(service.lites(null, null, "center", 0, 20).items()).hasSize(1);
        assertThatThrownBy(() -> service.lites(null, "BOGUS", null, 0, 20)).isInstanceOf(BusinessException.class);

        LiteDetail d = service.lite(liteId);
        assertThat(d.row().postsLive()).isEqualTo(1);
        assertThat(d.row().balance()).isEqualTo(50000L);
        assertThat(d.recentPosts()).hasSize(1);
        assertThat(d.recentLedger()).extracting("entryType").containsExactly("BOOST");
        assertThatThrownBy(() -> service.lite(-1)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Gia sư: lọc xác minh và công khai, chi tiết có chứng chỉ và trung tâm đăng hộ")
    void tutors() {
        assertThat(service.tutors("gia sư", null, null, 0, 20).items()).hasSize(1);
        assertThat(service.tutors(null, "yes", null, 0, 20).items()).isEmpty();
        assertThat(service.tutors(null, "no", "no", 0, 20).items()).hasSize(1);

        TutorDetail d = service.tutor(tutorId);
        assertThat(d.row().certificatesVerified()).isEqualTo(1);
        assertThat(d.row().centers()).isEqualTo(1);
        assertThat(d.certs()).extracting("name").containsExactly("IELTS 7.5");
        assertThat(d.centers()).extracting("name").containsExactly("Trung tâm Ánh Dương_100%");
    }

    @Test
    @DisplayName("Lớp phụ huynh: lọc trạng thái, chi tiết có danh sách bên nhận với tên gia sư")
    void classes() {
        assertThat(service.classes(null, "published", 0, 20).items()).hasSize(1);
        assertThat(service.classes(null, "closed", 0, 20).items()).isEmpty();

        ClassDetail d = service.talentClass(classId);
        assertThat(d.row().takes()).isEqualTo(1);
        assertThat(d.takes()).extracting("takerName").containsExactly("Nguyễn Gia Sư");
    }

    @Test
    @DisplayName("Sổ Credits: lọc theo loại dòng, loại tiền, tên trung tâm; phân trang")
    void ledger() {
        assertThat(service.ledger(null, "boost", "vnd", 0, 20).items()).hasSize(1);
        assertThat(service.ledger("ánh dương", null, null, 0, 20).total()).isEqualTo(1);
        assertThat(service.ledger(null, "TOPUP", null, 0, 20).items()).isEmpty();
        assertThat(service.ledger(null, null, null, 5, 5).items()).isEmpty();
        assertThatThrownBy(() -> service.ledger(null, "NOPE", null, 0, 20)).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Tổng quan: đếm đúng số đã gieo, doanh thu Credits tách theo loại tiền, đủ số ngày")
    void overview() {
        var o = overviewService.overview(30);
        assertThat(o.lite().total()).isEqualTo(2);
        assertThat(o.lite().suspended()).isEqualTo(1);
        assertThat(o.tutors().total()).isEqualTo(1);
        assertThat(o.classes().total()).isEqualTo(1);
        assertThat(o.daily()).hasSize(30);
        var vnd = o.credits().stream().filter(c -> c.currency().equals("VND")).findFirst().orElseThrow();
        assertThat(vnd.allTime().boost()).isEqualTo(20000L);
        assertThat(vnd.balance()).isEqualTo(50000L);
        assertThatThrownBy(() -> overviewService.overview(3)).isInstanceOf(BusinessException.class);
    }
}
