package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.AssignOwner;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeStage;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactCounts;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactSummary;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tab "Mới / Chưa gán / Của tôi / Tất cả" của danh sách khách: lọc theo ngày tạo, sắp theo ngày tạo, số đếm trên tab. */
@SpringBootTest
@ActiveProfiles("test")
class CrmContactTabsIT {

    @Autowired CrmContactService contactService;
    @Autowired UserRepository userRepository;
    @Autowired JdbcTemplate jdbc;

    private static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private Integer contact(String group) {
        var d = contactService.create(new CreateContact("tab-" + uid() + "@example.com", "TT " + uid(), "Lan", null,
                "Hà Nội", "VN", "test"));
        contactService.setTags(d.id(), Set.of(group));
        return d.id();
    }

    /** created_at không cập nhật được qua JPA (updatable=false), nên lùi ngày tạo bằng SQL. */
    private void createdDaysAgo(Integer id, int days) {
        jdbc.update("UPDATE crm_contacts SET created_at = now() - make_interval(days => ?) WHERE id = ?", days, id);
    }

    private List<Integer> ids(ContactFilter f, CrmContactService.ContactSort sort, Sort.Direction dir) {
        return contactService.search(f, null, 0, 100, sort, dir).items().stream().map(ContactSummary::id).toList();
    }

    private static ContactFilter byTag(String tag, CrmStage stage, Integer createdWithinDays) {
        return new ContactFilter(null, stage, null, null, null, null, null, null, null, tag, createdWithinDays);
    }

    @Test
    @DisplayName("createdWithinDays chỉ giữ khách tạo gần đây; sắp theo ngày tạo giảm dần đưa khách mới nhất lên đầu")
    void createdWindowAndSort() {
        String g = "g" + uid();
        Integer old = contact(g);
        Integer mid = contact(g);
        Integer fresh = contact(g);
        createdDaysAgo(old, 90);
        createdDaysAgo(mid, 10);

        assertEquals(Set.of(mid, fresh), Set.copyOf(ids(byTag(g, null, 30), CrmContactService.ContactSort.CREATED, Sort.Direction.DESC)));
        assertEquals(List.of(fresh, mid, old), ids(byTag(g, null, null), CrmContactService.ContactSort.CREATED, Sort.Direction.DESC));
        assertEquals(List.of(old, mid, fresh), ids(byTag(g, null, null), CrmContactService.ContactSort.CREATED, Sort.Direction.ASC));
    }

    @Test
    @DisplayName("Số ngày tạo âm bị từ chối CRM_FILTER_INVALID")
    void negativeCreatedWindowIsRejected() {
        assertEquals("CRM_FILTER_INVALID", assertThrows(BusinessException.class,
                () -> ids(byTag("x", null, -1), CrmContactService.ContactSort.UPDATED, Sort.Direction.DESC)).getErrorCode());
    }

    @Test
    @DisplayName("ContactSummary có ngày tạo để cột Ngày tạo hiển thị")
    void summaryCarriesCreatedAt() {
        String g = "g" + uid();
        Integer id = contact(g);

        ContactSummary s = contactService.search(byTag(g, null, null), null, 0, 10).items().stream()
                .filter(it -> it.id().equals(id)).findFirst().orElseThrow();

        assertNotNull(s.createdAt());
    }

    @Test
    @DisplayName("Số đếm trên tab khớp đúng danh sách: Mới = giai đoạn Mới + trong 30 ngày, Chưa gán, Của tôi, Tất cả")
    void countsMatchLists() {
        User sales = userRepository.save(User.builder().username("tab-" + uid() + "@test.local").email("tab-" + uid() + "@test.local")
                .password("{noop}x").fullName("sales").isActive(true).roles(Set.of(UserRole.SYSTEM_SALES)).build());
        ContactCounts before = contactService.counts(sales.getId(), 30);

        String g = "g" + uid();
        Integer freshUnassigned = contact(g);
        Integer freshMine = contact(g);
        Integer oldNew = contact(g);
        Integer advanced = contact(g);
        contactService.assignOwner(freshMine, new AssignOwner(sales.getId()));
        createdDaysAgo(oldNew, 60);
        contactService.changeStage(advanced, new ChangeStage(CrmStage.DEMO, null), 1);

        ContactCounts after = contactService.counts(sales.getId(), 30);

        // Mới: freshUnassigned + freshMine (oldNew quá 30 ngày, advanced đã qua giai đoạn Mới).
        assertEquals(before.fresh() + 2, after.fresh());
        // Chưa gán: 3 khách chưa có người phụ trách (freshMine đã gán).
        assertEquals(before.unassigned() + 3, after.unassigned());
        assertEquals(before.mine() + 1, after.mine());
        assertEquals(before.all() + 4, after.all());
        // Con số trên tab bằng tổng danh sách khi bấm vào tab.
        assertEquals(after.fresh(), contactService.search(byTag(null, CrmStage.NEW, 30), sales.getId(), 0, 1).total());
        assertEquals(after.all(), contactService.search(byTag(null, null, null), sales.getId(), 0, 1).total());
        assertEquals(Set.of(freshUnassigned, freshMine),
                Set.copyOf(ids(byTag(g, CrmStage.NEW, 30), CrmContactService.ContactSort.CREATED, Sort.Direction.DESC)));
    }
}
