package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactSummary;
import com.moovpark.moovparkbackend.models.CrmTerritoryRule;
import com.moovpark.moovparkbackend.models.StaffTerritory;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmTerritoryRuleRepository;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Nền chung cho các test phạm vi/chia vùng/GDPR (Phase A). Bật {@code app.crm.scope-enabled} nên cả ba lớp con dùng
 * chung một Spring context.
 *
 * <p>DB test dùng chung giữa các lớp test, nên mỗi test: (1) lọc bằng một tag riêng khi so danh sách khách; (2) tự đặt
 * người phụ trách bằng SQL sau khi tạo khách (chia vùng tự động có thể đã gán người khác, kể cả sales còn sót lại từ lớp
 * test khác); (3) dọn vùng và quy tắc mình tạo sau mỗi test để không đổi phạm vi của test khác.</p>
 */
@SpringBootTest(properties = "app.crm.scope-enabled=true")
@ActiveProfiles("test")
abstract class CrmScopeTestSupport {

    @Autowired protected UserRepository userRepository;
    @Autowired protected StaffTerritoryRepository territoryRepository;
    @Autowired protected CrmTerritoryRuleRepository ruleRepository;
    @Autowired protected CrmContactRepository contactRepository;
    @Autowired protected CrmContactService contactService;
    @Autowired protected CrmAccessGuard guard;
    @Autowired protected JdbcTemplate jdbc;

    private final List<StaffTerritory> createdTerritories = new ArrayList<>();
    private final List<CrmTerritoryRule> createdRules = new ArrayList<>();
    /** Id quy tắc tạo qua service (không qua {@link #rule}); dọn sau mỗi test. */
    protected final List<Integer> createdRuleIdsToClean = new ArrayList<>();

    protected static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    @AfterEach
    void cleanScopeFixtures() {
        ruleRepository.deleteAllById(createdRuleIdsToClean);
        createdRuleIdsToClean.clear();
        ruleRepository.deleteAll(createdRules);
        territoryRepository.deleteAll(createdTerritories);
        createdRules.clear();
        createdTerritories.clear();
    }

    protected User user(String name, UserRole... roles) {
        String email = "scope-" + uid() + "@test.local";
        return userRepository.save(User.builder().username(email).email(email).password("{noop}x").fullName(name)
                .isActive(true).roles(Set.of(roles)).build());
    }

    protected StaffTerritory territory(User u, String country, UserRole role, boolean manager) {
        StaffTerritory t = territoryRepository.save(StaffTerritory.builder().userId(u.getId().longValue()).country(country)
                .role(role.name()).manager(manager).createdAt(LocalDateTime.now()).build());
        createdTerritories.add(t);
        return t;
    }

    protected CrmTerritoryRule rule(String country, String subdivision, User u) {
        CrmTerritoryRule r = ruleRepository.save(CrmTerritoryRule.builder().country(country).subdivisionCode(subdivision)
                .userId(u.getId()).build());
        createdRules.add(r);
        return r;
    }

    /** Tạo khách (có thể bị chia vùng tự động), gắn tag, rồi đặt người phụ trách đúng như test muốn. */
    protected Integer contact(String tag, String country, String province, Integer ownerOrNull) {
        Integer id = contactService.create(new CreateContact("sc-" + uid() + "@example.com", "TT " + uid(), "Lan", null,
                province, country, "test")).id();
        contactService.setTags(id, Set.of(tag));
        setOwner(id, ownerOrNull);
        return id;
    }

    protected void setOwner(Integer contactId, Integer ownerOrNull) {
        jdbc.update("UPDATE crm_contacts SET owner_user_id = ?, owner_assigned_at = ? WHERE id = ?", ownerOrNull,
                ownerOrNull == null ? null : java.sql.Timestamp.valueOf(LocalDateTime.now()), contactId);
    }

    protected ContactFilter tagFilter(String tag) {
        return new ContactFilter(null, null, null, null, null, null, null, null, null, tag, null);
    }

    /** Id khách mà người này thấy trong danh sách (qua đúng đường mà controller dùng), giới hạn theo tag. */
    protected Set<Integer> visibleIds(User viewer, String tag) {
        return contactService.search(tagFilter(tag), viewer.getId(), guard.scopeOf(viewer), 0, 100,
                        CrmContactService.ContactSort.UPDATED, Sort.Direction.DESC)
                .items().stream().map(ContactSummary::id).collect(Collectors.toSet());
    }
}
