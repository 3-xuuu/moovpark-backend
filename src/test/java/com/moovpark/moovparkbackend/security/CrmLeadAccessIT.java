package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.models.StaffTerritory;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import com.moovpark.moovparkbackend.services.crm.CrmContactService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Quyền của các API Phase L qua toàn bộ filter chain với JWT thật: nhận lead của người khác là 404, marketing không nhận
 * được, chỉ giám đốc/HQ xem được màn điều phối, thông báo là của riêng từng người.
 */
@TestPropertySource(properties = {"app.crm.scope-enabled=true", "app.crm.leads.enabled=true",
        "app.crm.leads.job-delay-ms=86400000", "app.crm.leads.stale-cron=-"})
class CrmLeadAccessIT extends RoleAuditTestSupport {

    private static final String BASE = "/api/admin/crm";

    @Autowired CrmContactService contactService;
    @Autowired CrmContactRepository contactRepository;
    @Autowired StaffTerritoryRepository territoryRepository;

    private final List<StaffTerritory> created = new ArrayList<>();

    @AfterEach
    void cleanTerritories() {
        territoryRepository.deleteAll(created);
        created.clear();
    }

    private User sales(String country, boolean manager) {
        User u = user("lead-sales", UserRole.SYSTEM_SALES);
        created.add(territoryRepository.save(StaffTerritory.builder().userId(u.getId().longValue()).country(country)
                .role(UserRole.SYSTEM_SALES.name()).manager(manager).createdAt(LocalDateTime.now()).build()));
        return u;
    }

    private int status(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, User as) throws Exception {
        if (as != null) request.header("Authorization", bearer(as));
        return mockMvc.perform(request).andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("Rep B bấm Nhận lead của Rep A → 404; Rep A nhận được → 200; marketing → 403; chưa đăng nhập bị chặn")
    void acceptIsOnlyForTheAssignee() throws Exception {
        User a = sales("NC", false);
        Integer id = contactService.create(new CreateContact("la-" + uid() + "@example.com", "TT " + uid(), "Lan", null, null, "NC",
                "test")).id();
        // Chỉ một sales trong nước nên chắc chắn A là người được giao.
        assertEquals(a.getId(), contactRepository.findById(id).orElseThrow().getOwnerUserId());
        User b = sales("NC", false);

        assertEquals(404, status(post(BASE + "/contacts/" + id + "/accept"), b));
        assertEquals(403, status(post(BASE + "/contacts/" + id + "/accept"), user("mkt", UserRole.SYSTEM_MARKETING)));
        assertTrue(Set.of(401, 403).contains(status(post(BASE + "/contacts/" + id + "/accept"), null)));
        assertEquals(200, status(post(BASE + "/contacts/" + id + "/accept"), a));
        assertEquals("ACCEPTED", contactRepository.findById(id).orElseThrow().getAssignmentStatus());
    }

    @Test
    @DisplayName("Màn Điều phối lead: sales thường và giám đốc 200, admin 200, marketing 403")
    void boardIsForManagersOnly() throws Exception {
        User manager = sales("NC", true);
        User rep = sales("NC", false);

        // UAT 10.2.1: REP vẫn mở được bảng lead để thấy lead của mình.
        assertEquals(200, status(get(BASE + "/leads/board"), rep));
        assertEquals(403, status(get(BASE + "/leads/board"), user("mkt", UserRole.SYSTEM_MARKETING)));
        assertEquals(200, status(get(BASE + "/leads/board"), manager));
        assertEquals(200, status(get(BASE + "/leads/board"), user("adm", UserRole.SYSTEM_ADMIN)));
        assertEquals(403, status(get(BASE + "/leads/board?country=VN"), manager), "giám đốc NC không xem được nước VN");
    }

    @Test
    @DisplayName("UAT 10.2.1: sales không gắn vùng vẫn thấy lead chưa gán từ form website")
    void landlessSalesSeesUnassignedPool() throws Exception {
        User rep = user("crm-landless", UserRole.SYSTEM_SALES);
        String name = "Lead Pool " + uid();
        Integer id = contactService.create(new CreateContact("pool-" + uid() + "@example.com", name, "Pool",
                null, null, "ZZ", "test")).id();
        assertTrue(contactRepository.findById(id).orElseThrow().getOwnerUserId() == null);
        String body = mockMvc.perform(get(BASE + "/contacts?size=100").header("Authorization", bearer(rep)))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(body.contains(name));
    }

    @Test
    @DisplayName("Thông báo và cài đặt: mọi vai CRM đọc được của chính mình; người ngoài CRM bị chặn")
    void notificationsAreOwnedByCaller() throws Exception {
        assertEquals(200, status(get(BASE + "/notifications"), user("mkt", UserRole.SYSTEM_MARKETING)));
        assertEquals(200, status(get(BASE + "/notifications"), sales("NC", false)));
        assertEquals(200, status(get(BASE + "/settings/me"), sales("NC", false)));
        assertEquals(204, status(post(BASE + "/notifications/read").contentType(MediaType.APPLICATION_JSON).content("{}"),
                sales("NC", false)));
        assertEquals(403, status(get(BASE + "/notifications"), user("tch", UserRole.TEACHER)));
    }
}
