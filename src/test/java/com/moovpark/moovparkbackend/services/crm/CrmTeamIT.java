package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmLeadAssignment;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.crm.CrmTeamService.CreateMember;
import com.moovpark.moovparkbackend.services.crm.CrmTeamService.LockMember;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;

/**
 * Màn "Đội của tôi": giám đốc nước tạo / khoá / mở / gửi lại mật khẩu cho sales của nước mình, và xem tổng quan đội.
 *
 * <p>Chạy với cờ phạm vi TẮT (mặc định prod): giám đốc vẫn phải thấy cả nước. Nước VN có danh mục tỉnh trong DB test;
 * TH dùng làm "nước khác". DB dùng chung giữa các lớp nên chỉ assert theo id vừa tạo.</p>
 */
@SpringBootTest(properties = {"app.crm.scope-enabled=false", "app.crm.leads.enabled=true", "app.crm.team.daily-create-cap=2"})
@ActiveProfiles("test")
class CrmTeamIT extends CrmScopeTestSupport {

    @Autowired CrmTeamService team;
    @Autowired CrmAssignmentService assignments;
    @Autowired com.moovpark.moovparkbackend.repositories.CrmLeadAssignmentRepository assignmentRepository;
    @MockBean EmailService emailService;

    private User director(String country) {
        User u = user("Giám đốc " + country, UserRole.SYSTEM_SALES);
        territory(u, country, UserRole.SYSTEM_SALES, true);
        return u;
    }

    private User sales(String name, String country) {
        User u = user(name, UserRole.SYSTEM_SALES);
        territory(u, country, UserRole.SYSTEM_SALES, false);
        return u;
    }

    private List<String> vnProvinces() {
        return jdbc.queryForList("SELECT code FROM crm_subdivisions WHERE country = 'VN' AND active ORDER BY code LIMIT 2", String.class);
    }

    private String email() {
        return "team-" + uid() + "@test.local";
    }

    private Integer deal(User owner, String country, String currency) {
        String suffix = uid();
        Integer accountId = jdbc.queryForObject("""
                INSERT INTO crm_accounts (name, name_key, country, owner_user_id) VALUES (?, ?, ?, ?) RETURNING id
                """, Integer.class, "Team Center " + suffix, "team-center-" + suffix, country, owner.getId());
        return jdbc.queryForObject("""
                INSERT INTO crm_deals (account_id, owner_user_id, country, currency, value) VALUES (?, ?, ?, ?, 0) RETURNING id
                """, Integer.class, accountId, owner.getId(), country, currency);
    }

    @Test
    @DisplayName("Giám đốc VN tạo sales VN kèm 2 tỉnh; không tạo được ở nước khác; sales thường không tạo được; vượt trần bị chặn")
    void createMember_rules() {
        User boss = director("VN");
        User rep = sales("Rep", "VN");
        List<String> provinces = vnProvinces();

        var created = team.create(boss, new CreateMember("Nhân viên mới", email(), "0901", "VN", provinces));
        assertEquals(List.of("VN"), created.countries());
        assertFalse(created.manager());
        assertEquals(provinces.size(), created.coverage().size());
        User saved = userRepository.findById(created.userId()).orElseThrow();
        assertEquals(java.util.Set.of(UserRole.SYSTEM_SALES), saved.getRoles());
        verify(emailService).sendNewAccountEmail(eq(saved.getEmail()), anyString(), anyString(), anyString());
        assertEquals(1L, jdbc.queryForObject(
                "SELECT count(*) FROM crm_notifications WHERE type = 'TEAM_MEMBER_CREATED' AND dedupe_key LIKE ?",
                Long.class, "team-created:" + created.userId() + "%") > 0 ? 1L : 0L, "admin được báo");

        assertThrows(ForbiddenException.class, () -> team.create(boss, new CreateMember("X", email(), null, "TH", List.of())));
        assertThrows(ForbiddenException.class, () -> team.create(rep, new CreateMember("X", email(), null, "VN", List.of())));
        assertThrows(BusinessException.class, () -> team.create(boss, new CreateMember("Trùng", saved.getEmail(), null, "VN", List.of())));

        team.create(boss, new CreateMember("Thứ hai", email(), null, "VN", List.of()));
        BusinessException limit = assertThrows(BusinessException.class,
                () -> team.create(boss, new CreateMember("Thứ ba", email(), null, "VN", List.of())));
        assertEquals("TEAM_CREATE_LIMIT", limit.getErrorCode());
    }

    @Test
    @DisplayName("Khoá: khách, deal, việc, tỉnh chuyển sang người nhận; lead chờ nhận được chia lại; tài khoản bị tắt")
    void lock_handsOverWork() {
        User boss = director("VN");
        User leaving = sales("Người nghỉ", "VN");
        User taker = sales("Người nhận", "VN");
        String province = vnProvinces().get(0);
        Integer ruleId = jdbc.queryForObject("""
                INSERT INTO crm_territory_rules (country, subdivision_code, user_id, created_by_user_id, created_at)
                VALUES ('VN', ?, ?, ?, now()) RETURNING id
                """, Integer.class, province, leaving.getId(), boss.getId());
        createdRuleIdsToClean.add(ruleId);
        Integer owned = contact("lock-" + uid(), "VN", null, leaving.getId());
        jdbc.update("UPDATE crm_contacts SET assignment_status = 'ACCEPTED' WHERE id = ?", owned);
        Integer dealId = deal(leaving, "VN", "VND");
        Integer pendingContact = contact("lock-p-" + uid(), "VN", null, null);
        CrmContact pc = contactRepository.findById(pendingContact).orElseThrow();
        assignments.offer(pc, leaving.getId(), CrmLeadAssignment.VIA_MANAGER, boss.getId(), 1);

        var result = team.lock(boss, leaving.getId(), new LockMember(taker.getId()));

        assertFalse(userRepository.findById(leaving.getId()).orElseThrow().isEnabled());
        assertEquals(taker.getId(), jdbc.queryForObject("SELECT owner_user_id FROM crm_contacts WHERE id = ?", Integer.class, owned));
        assertEquals(taker.getId(), jdbc.queryForObject("SELECT owner_user_id FROM crm_deals WHERE id = ?", Integer.class, dealId));
        assertEquals(taker.getId(), jdbc.queryForObject("SELECT user_id FROM crm_territory_rules WHERE id = ?", Integer.class, ruleId));
        assertTrue(assignmentRepository.findByToUserIdAndStatus(leaving.getId(), CrmLeadAssignment.PENDING).isEmpty());
        assertNotEquals(leaving.getId(), jdbc.queryForObject("SELECT owner_user_id FROM crm_contacts WHERE id = ?", Integer.class, pendingContact));
        assertEquals(1, result.leadsReleased());
        assertTrue(result.contactsMoved() >= 1 && result.dealsMoved() == 1);

        team.unlock(boss, leaving.getId());
        assertTrue(userRepository.findById(leaving.getId()).orElseThrow().isEnabled());
    }

    @Test
    @DisplayName("Khoá khi người nhận đã có luật cùng tỉnh: không lỗi trùng; bàn giao cho admin (không có vùng sales) thì luật bị xoá, không mồ côi")
    void lock_territoryRules_noDuplicateNoOrphan() {
        User boss = director("VN");
        User leaving = sales("Nghỉ", "VN");
        User taker = sales("Nhận", "VN");
        User admin = user("HQ", UserRole.SYSTEM_ADMIN);
        String province = vnProvinces().get(0);
        for (User u : new User[]{leaving, taker}) {
            createdRuleIdsToClean.add(jdbc.queryForObject("""
                    INSERT INTO crm_territory_rules (country, subdivision_code, user_id, created_by_user_id, created_at)
                    VALUES ('VN', ?, ?, ?, now()) RETURNING id
                    """, Integer.class, province, u.getId(), boss.getId()));
        }
        team.lock(boss, leaving.getId(), new LockMember(taker.getId()));
        assertEquals(0L, jdbc.queryForObject("SELECT count(*) FROM crm_territory_rules WHERE user_id = ?", Long.class, leaving.getId()));
        assertEquals(1L, jdbc.queryForObject("SELECT count(*) FROM crm_territory_rules WHERE user_id = ? AND country = 'VN'", Long.class, taker.getId()));

        User other = sales("Nghỉ hai", "VN");
        createdRuleIdsToClean.add(jdbc.queryForObject("""
                INSERT INTO crm_territory_rules (country, subdivision_code, user_id, created_by_user_id, created_at)
                VALUES ('VN', ?, ?, ?, now()) RETURNING id
                """, Integer.class, province, other.getId(), boss.getId()));
        team.lock(admin, other.getId(), new LockMember(admin.getId()));
        assertEquals(0L, jdbc.queryForObject("SELECT count(*) FROM crm_territory_rules WHERE user_id IN (?, ?)", Long.class,
                other.getId(), admin.getId()), "luật không chuyển sang admin vì admin không có vùng sales");
    }

    @Autowired com.moovpark.moovparkbackend.services.StaffTerritoryService territoryService;

    @Test
    @DisplayName("Bỏ vùng sales ở một nước xoá luôn luật tỉnh của người đó ở nước ấy")
    void removeTerritory_cleansRules() {
        User boss = director("VN");
        User rep = sales("Rep", "VN");
        Integer ruleId = jdbc.queryForObject("""
                INSERT INTO crm_territory_rules (country, subdivision_code, user_id, created_by_user_id, created_at)
                VALUES ('VN', ?, ?, ?, now()) RETURNING id
                """, Integer.class, vnProvinces().get(0), rep.getId(), boss.getId());
        territoryService.removeTerritory(rep.getId().longValue(), "vn", "SYSTEM_SALES");
        assertEquals(0L, jdbc.queryForObject("SELECT count(*) FROM crm_territory_rules WHERE id = ?", Long.class, ruleId));
    }

    @Test
    @DisplayName("Không khoá được giám đốc khác, admin, sales có vùng ngoài nước mình; người nhận khác nước bị từ chối")
    void lock_guards() {
        User boss = director("VN");
        User otherBoss = director("VN");
        User admin = user("HQ", UserRole.SYSTEM_ADMIN);
        User mixed = sales("Hai nước", "VN");
        territory(mixed, "TH", UserRole.SYSTEM_SALES, false);
        User rep = sales("Rep", "VN");
        User thai = sales("Thai", "TH");

        assertThrows(ForbiddenException.class, () -> team.lock(boss, otherBoss.getId(), null));
        assertThrows(ForbiddenException.class, () -> team.lock(boss, admin.getId(), null));
        assertThrows(ResourceNotFoundException.class, () -> team.lock(boss, mixed.getId(), null));
        assertThrows(ResourceNotFoundException.class, () -> team.lock(boss, thai.getId(), null));
        assertThrows(BusinessException.class, () -> team.lock(boss, rep.getId(), new LockMember(thai.getId())));
        assertTrue(userRepository.findById(rep.getId()).orElseThrow().isEnabled(), "lần khoá lỗi không tắt tài khoản");
    }

    @Test
    @DisplayName("Gửi lại mật khẩu tạm: email đi tới nhân viên, tối đa 3 lần/ngày")
    void resetPassword_limit() {
        User boss = director("VN");
        User rep = sales("Rep", "VN");
        String before = userRepository.findById(rep.getId()).orElseThrow().getPassword();
        team.resetPassword(boss, rep.getId());
        assertNotEquals(before, userRepository.findById(rep.getId()).orElseThrow().getPassword());
        verify(emailService, atLeastOnce()).sendNewAccountEmail(eq(rep.getEmail()), anyString(), anyString(), anyString());
        team.resetPassword(boss, rep.getId());
        team.resetPassword(boss, rep.getId());
        BusinessException limit = assertThrows(BusinessException.class, () -> team.resetPassword(boss, rep.getId()));
        assertEquals("TEAM_PASSWORD_LIMIT", limit.getErrorCode());
    }

    @Test
    @DisplayName("Tổng quan: từng sales của nước mình, doanh thu chốt theo tiền tệ; sales nước khác không có; sales thường bị chặn")
    void overview_perRep() {
        User boss = director("VN");
        User rep = sales("Rep có deal", "VN");
        User idle = sales("Rep chưa làm", "VN");
        User thai = sales("Thai", "TH");
        Integer won = deal(rep, "VN", "VND");
        jdbc.update("UPDATE crm_deals SET stage = 'WON', value = 5000000, won_value = 5000000, closed_at = now() WHERE id = ?", won);
        deal(rep, "VN", "VND");
        deal(thai, "TH", "USD");

        var overview = team.overview(boss, null, LocalDate.now().withDayOfMonth(1), LocalDate.now());
        var mine = overview.reps().stream().filter(r -> r.userId().equals(rep.getId())).findFirst().orElseThrow();
        var vnd = mine.money().stream().filter(m -> m.currency().equals("VND")).findFirst().orElseThrow();
        assertEquals(1, vnd.won());
        assertEquals(0, new BigDecimal("5000000").compareTo(vnd.wonValue()));
        assertEquals(1, vnd.openDeals());
        assertTrue(overview.reps().stream().anyMatch(r -> r.userId().equals(idle.getId())), "người chưa có số liệu vẫn hiện");
        assertFalse(overview.reps().stream().anyMatch(r -> r.userId().equals(thai.getId())));

        assertThrows(ForbiddenException.class, () -> team.overview(rep, null, null, null));
        assertThrows(ForbiddenException.class, () -> team.members(rep, null));
    }
}
