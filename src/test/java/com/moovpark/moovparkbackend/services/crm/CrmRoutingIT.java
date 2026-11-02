package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Chia khách mới theo quy tắc vùng: tỉnh → nước → ít khách mở nhất → để trống. */
class CrmRoutingIT extends CrmScopeTestSupport {

    @Autowired CrmRoutingService routingService;
    @Autowired CrmAuditEventRepository auditRepository;

    private Integer create(String country, String province) {
        return contactService.create(new CreateContact("rt-" + uid() + "@example.com", "TT " + uid(), "Lan", null, province, country,
                "test")).id();
    }

    private Integer ownerOf(Integer contactId) {
        return contactRepository.findById(contactId).orElseThrow().getOwnerUserId();
    }

    @Test
    @DisplayName("Khách Đà Nẵng → đúng sales của quy tắc Đà Nẵng, khách Huế → sales của quy tắc Huế; ghi owner_assigned_at và audit ROUTED")
    void routesBySubdivisionRule() {
        User danang = user("Đà Nẵng", UserRole.SYSTEM_SALES);
        User hue = user("Huế", UserRole.SYSTEM_SALES);
        territory(danang, "VN", UserRole.SYSTEM_SALES, false);
        territory(hue, "VN", UserRole.SYSTEM_SALES, false);
        rule("VN", "DA-NANG", danang);
        rule("VN", "HUE", hue);

        Integer a = create("VN", "TP. Đà Nẵng");
        Integer b = create("VN", "Thừa Thiên Huế");

        assertEquals(danang.getId(), ownerOf(a));
        assertEquals(hue.getId(), ownerOf(b));
        assertNotNull(contactRepository.findById(a).orElseThrow().getOwnerAssignedAt());
        assertEquals("DA-NANG", contactRepository.findById(a).orElseThrow().getSubdivisionCode());
        assertTrue(auditRepository.findAll().stream().anyMatch(e -> CrmAuditService.ROUTED.equals(e.getAction()) && a.equals(e.getContactId())));
    }

    @Test
    @DisplayName("Không có quy tắc cho tỉnh → chọn trong sales của nước, người ít khách mở nhất; bằng nhau lấy id nhỏ hơn")
    void fallsBackToLeastLoadedSalesOfCountry() {
        User busy = user("Bận", UserRole.SYSTEM_SALES);
        User free = user("Rảnh", UserRole.SYSTEM_SALES);
        territory(busy, "NZ", UserRole.SYSTEM_SALES, false);
        territory(free, "NZ", UserRole.SYSTEM_SALES, false);
        for (int i = 0; i < 3; i++) contact("nz" + uid(), "NZ", null, busy.getId());

        assertEquals(free.getId(), ownerOf(create("NZ", null)), "người ít khách mở hơn");

        // Hai người bằng nhau: id nhỏ hơn thắng. Tạo mới hai người chưa có khách nào ở nước khác.
        User first = user("Một", UserRole.SYSTEM_SALES);
        User second = user("Hai", UserRole.SYSTEM_SALES);
        territory(second, "FJ", UserRole.SYSTEM_SALES, false);
        territory(first, "FJ", UserRole.SYSTEM_SALES, false);
        assertEquals(Math.min(first.getId(), second.getId()), ownerOf(create("FJ", null)));
    }

    @Test
    @DisplayName("Khách đã chốt hoặc mất không tính vào số khách mở khi chia")
    void closedContactsDoNotCountAsLoad() {
        User withWon = user("Có khách thắng", UserRole.SYSTEM_SALES);
        User other = user("Khác", UserRole.SYSTEM_SALES);
        territory(withWon, "WS", UserRole.SYSTEM_SALES, false);
        territory(other, "WS", UserRole.SYSTEM_SALES, false);
        for (int i = 0; i < 3; i++) {
            Integer id = contact("ws" + uid(), "WS", null, withWon.getId());
            jdbc.update("UPDATE crm_contacts SET stage = 'WON' WHERE id = ?", id);
        }
        contact("ws" + uid(), "WS", null, other.getId());

        assertEquals(withWon.getId(), ownerOf(create("WS", null)), "3 khách đã thắng không tính, còn 0 khách mở so với 1");
    }

    @Test
    @DisplayName("Không có sales nào ở nước đó → để trống (hàng chờ của giám đốc)")
    void leavesUnassignedWhenNobodyCoversTheCountry() {
        assertNull(ownerOf(create("TO", null)));
    }

    @Test
    @DisplayName("Tài khoản bị khoá không được chọn")
    void skipsDisabledUsers() {
        User locked = user("Khoá", UserRole.SYSTEM_SALES);
        territory(locked, "VU", UserRole.SYSTEM_SALES, false);
        locked.setIsActive(false);
        userRepository.save(locked);

        assertNull(ownerOf(create("VU", null)));
    }

    @Test
    @DisplayName("Khách đã có người phụ trách giữ nguyên khi upsert lại (đồng bộ, nhập file)")
    void existingOwnerIsKept() {
        User owner = user("Chủ", UserRole.SYSTEM_SALES);
        User other = user("Khác", UserRole.SYSTEM_SALES);
        territory(owner, "PG", UserRole.SYSTEM_SALES, false);
        territory(other, "PG", UserRole.SYSTEM_SALES, false);
        String email = "keep-" + uid() + "@example.com";
        Integer id = contactService.upsert(new CrmContactService.UpsertCommand(email, "TT", "Lan", null, null, "PG",
                com.moovpark.moovparkbackend.models.enums.CrmSource.IMPORT, null, null, "nhập file")).contact().getId();
        Integer first = ownerOf(id);
        assertNotNull(first);

        contactService.upsert(new CrmContactService.UpsertCommand(email, "TT", "Lan", null, null, "PG",
                com.moovpark.moovparkbackend.models.enums.CrmSource.IMPORT, null, null, "nhập lại"));

        assertEquals(first, ownerOf(id));
    }

    @Test
    @DisplayName("Giám đốc chia lại khách chưa gán trong phạm vi; người không phải giám đốc bị từ chối")
    void managerReroutesUnassigned() {
        User director = user("GĐ", UserRole.SYSTEM_SALES);
        territory(director, "KI", UserRole.SYSTEM_SALES, true);
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        // Tạo khách TRƯỚC khi có rep để chúng chưa gán, rồi cho rep có vùng.
        String tag = "ki" + uid();
        Integer c1 = contact(tag, "KI", null, null);
        Integer c2 = contact(tag, "KI", null, null);
        territory(rep, "KI", UserRole.SYSTEM_SALES, false);

        var result = routingService.rerouteUnassigned(director, guard.scopeOf(director));

        assertTrue(result.routed() >= 2, "ít nhất hai khách của test này được chia");
        assertNotNull(ownerOf(c1));
        assertNotNull(ownerOf(c2));
        assertEquals(Set.of(director.getId(), rep.getId()).contains(ownerOf(c1)), true, "chia cho sales có vùng ở nước đó");
        assertThrows(ForbiddenException.class, () -> routingService.rerouteUnassigned(rep, guard.scopeOf(rep)));
    }

    @Test
    @DisplayName("Chia lại: khách của nước không có sales không chặn các nước khác, và chỉ chia nước giám đốc quản")
    void rerouteSkipsUnroutableAndStaysInManagedCountries() {
        User director = user("GĐ", UserRole.SYSTEM_SALES);
        territory(director, "BS", UserRole.SYSTEM_SALES, true);
        // Khách BS không ai nhận được (không có sales) nằm đầu danh sách chưa gán của nước, trước khách chia được.
        String tag = "bs" + uid();
        Integer stuck = contact(tag, "BS", null, null);
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        // Hai quy tắc kiểu khác nhau trong cùng nước: rule trỏ tới người đã khoá thì rơi xuống sales của nước.
        User locked = user("Khoá", UserRole.SYSTEM_SALES);
        territory(locked, "BS", UserRole.SYSTEM_SALES, false);
        rule("BS", null, locked);
        locked.setIsActive(false);
        userRepository.save(locked);
        territory(rep, "BS", UserRole.SYSTEM_SALES, false);
        Integer outsideManaged = contact(tag, "NZ", null, null);
        territory(user("Rep NZ", UserRole.SYSTEM_SALES), "NZ", UserRole.SYSTEM_SALES, false);

        var result = routingService.rerouteUnassigned(director, guard.scopeOf(director));

        // rep (hoặc director, cùng có vùng BS) nhận khách vì quy tắc cả nước chỉ trỏ tới tài khoản khoá.
        assertNotNull(ownerOf(stuck), "rơi xuống sales của nước khi mọi người trong quy tắc đã khoá");
        assertNull(ownerOf(outsideManaged), "nước NZ không thuộc phạm vi quản lý của giám đốc BS");
        assertTrue(result.routed() >= 1);
    }
}
