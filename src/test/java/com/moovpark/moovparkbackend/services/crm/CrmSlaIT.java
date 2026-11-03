package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.AddNote;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeStage;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmNoteType;
import com.moovpark.moovparkbackend.models.enums.CrmSlaStatus;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.EmailService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SLA phản hồi (Phase C): bắt đầu khi gán, phản hồi đúng hạn/muộn, khách gửi thư mới, job quá hạn và cảnh báo.
 *
 * <p>Mỗi test dùng một nước riêng để khách còn lại từ test khác không làm đổi người được chia. Job SLA tắt bằng delay
 * rất dài; test gọi {@code sweep} trực tiếp.</p>
 */
@SpringBootTest(properties = {"app.crm.scope-enabled=true", "app.crm.leads.enabled=false",
        "app.crm.sla.delay-ms=86400000", "app.crm.sla.initial-delay-ms=86400000"})
@ActiveProfiles("test")
class CrmSlaIT extends CrmScopeTestSupport {

    private static TimeZone previousZone;

    /** Các mốc LocalDateTime của test là giờ máy chủ; CI chạy UTC nên phải cố định múi giờ VN như prod. */
    @BeforeAll
    static void useVietnamZone() {
        previousZone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
    }

    @AfterAll
    static void restoreZone() {
        if (previousZone != null) TimeZone.setDefault(previousZone);
    }

    @MockBean EmailService emailService;
    @Autowired CrmSlaService slaService;
    @Autowired CrmActivityService activityService;

    /** Nước dùng chung cho cả lớp: mỗi test dọn vùng của mình nên chỉ còn sales đang tạo là ứng viên. */
    private String country() {
        return "AQ";
    }

    /** Ép người phụ trách để test phản hồi không phụ thuộc thứ tự chia lead. */
    private void assignTo(Integer contactId, User rep) {
        contactService.assignOwner(contactId, new com.moovpark.moovparkbackend.dto.request.CrmRequests.AssignOwner(rep.getId()),
                null, CrmScope.global(null));
    }

    private User sales(String name, String country, boolean manager) {
        User u = user(name, UserRole.SYSTEM_SALES);
        territory(u, country, UserRole.SYSTEM_SALES, manager);
        return u;
    }

    private Integer contactFor(String country) {
        return contactService.create(new CreateContact("sla-" + uid() + "@example.com", "TT " + uid(), "Lan", null, null,
                country, "test")).id();
    }

    private CrmContact reload(Integer id) {
        return contactRepository.findById(id).orElseThrow();
    }

    private long notifications(Integer userId, String type, Integer contactId) {
        return jdbc.queryForObject("SELECT count(*) FROM crm_notifications WHERE user_id = ? AND type = ? AND contact_id = ?",
                Long.class, userId, type, contactId);
    }

    private long notifications(Integer userId, String type) {
        return jdbc.queryForObject("SELECT count(*) FROM crm_notifications WHERE user_id = ? AND type = ?",
                Long.class, userId, type);
    }

    @Test
    @DisplayName("Gán khách bắt đầu SLA RUNNING, hạn tính theo giờ làm việc của nước khách")
    void assignmentStartsSla() {
        String cc = country();
        User rep = sales("Rep", cc, false);
        Integer id = contactFor(cc);

        CrmContact c = reload(id);
        assertEquals(rep.getId(), c.getOwnerUserId());
        assertEquals(CrmSlaStatus.RUNNING, c.getSlaStatus());
        assertNotNull(c.getSlaStartedAt());
        assertNotNull(c.getSlaDueAt());
        assertTrue(c.getSlaDueAt().isAfter(c.getSlaStartedAt()));
        assertNull(c.getFirstResponseAt());
    }

    @Test
    @DisplayName("Thứ 6 16:00 VN + 6 giờ làm việc = thứ 2 12:30 (qua cuối tuần)")
    void dueSkipsWeekend() {
        LocalDateTime friday = LocalDateTime.of(2026, 10, 30, 16, 0);
        assertEquals(LocalDateTime.of(2026, 11, 2, 12, 30), slaService.dueFor("VN", friday));
    }

    @Test
    @DisplayName("Log cuộc gọi của người phụ trách trước hạn chuyển MET và ghi first_response_at")
    void responseBeforeDueIsMet() {
        String cc = country();
        User rep = sales("Rep", cc, false);
        Integer id = contactFor(cc);
        assignTo(id, rep);

        activityService.addNote(id, new AddNote(CrmNoteType.CALL, "Đã gọi", null, null, "CONNECTED", 60, null), rep.getId());

        CrmContact c = reload(id);
        assertEquals(CrmSlaStatus.MET, c.getSlaStatus());
        assertNotNull(c.getFirstResponseAt());
        assertNull(c.getSlaBreachedAt());
    }

    @Test
    @DisplayName("Phản hồi sau hạn là BREACHED, không phải MET")
    void lateResponseIsBreached() {
        String cc = country();
        User rep = sales("Rep", cc, false);
        User manager = sales("Manager", cc, true);
        Integer id = contactFor(cc);
        assignTo(id, rep);
        jdbc.update("UPDATE crm_contacts SET sla_due_at = ? WHERE id = ?",
                Timestamp.valueOf(LocalDateTime.now().minusMinutes(5)), id);

        activityService.addNote(id, new AddNote(CrmNoteType.CALL, "Gọi muộn", null, null, null, null, null), rep.getId());

        CrmContact c = reload(id);
        assertEquals(CrmSlaStatus.BREACHED, c.getSlaStatus());
        assertNotNull(c.getFirstResponseAt());
        assertNotNull(c.getSlaBreachedAt());
        assertEquals(1, notifications(manager.getId(), CrmNotificationService.SLA_BREACHED, id),
                "phản hồi muộn phải báo giám đốc ngay, không đợi job");
    }

    @Test
    @DisplayName("Khách gửi thư mới mở lần đo mới, xoá phản hồi của lần trước")
    void customerMessageRestartsSla() {
        String cc = country();
        User rep = sales("Rep", cc, false);
        Integer id = contactFor(cc);
        assignTo(id, rep);
        activityService.addNote(id, new AddNote(CrmNoteType.CALL, "Đã gọi", null, null, null, null, null), rep.getId());
        assertEquals(CrmSlaStatus.MET, reload(id).getSlaStatus());

        LocalDateTime at = LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS).plusMinutes(1);
        slaService.onCustomerMessage(id, cc, rep.getId(), at);

        CrmContact c = reload(id);
        assertEquals(CrmSlaStatus.RUNNING, c.getSlaStatus());
        assertEquals(at, c.getSlaStartedAt());
        assertNull(c.getFirstResponseAt());
        assertTrue(c.getSlaDueAt().isAfter(at));
    }

    @Test
    @DisplayName("Khách gửi thêm tin khi SLA đang chạy không đẩy hạn ra")
    void repeatedCustomerMessageDoesNotExtendRunningSla() {
        String cc = country();
        User rep = sales("Rep", cc, false);
        Integer id = contactFor(cc);
        assignTo(id, rep);
        LocalDateTime started = reload(id).getSlaStartedAt();
        LocalDateTime due = reload(id).getSlaDueAt();

        slaService.onCustomerMessage(id, cc, rep.getId(), started.plusMinutes(1));

        CrmContact c = reload(id);
        assertEquals(started, c.getSlaStartedAt());
        assertEquals(due, c.getSlaDueAt());
    }

    @Test
    @DisplayName("Đổi nước khi SLA đang chạy tính lại hạn theo lịch nước mới, giữ mốc bắt đầu")
    void countryChangeRecalculatesDue() {
        String cc = country();
        User rep = sales("Rep", cc, false);
        Integer id = contactFor(cc);
        assignTo(id, rep);
        CrmContact c = reload(id);
        LocalDateTime started = c.getSlaStartedAt();

        c.setCountry("SG");
        slaService.recalcDueOn(c);

        assertEquals(started, c.getSlaStartedAt());
        assertEquals(slaService.dueFor("SG", started), c.getSlaDueAt());
    }

    @Test
    @DisplayName("Đóng deal WON/LOST xoá SLA của khách")
    void closingStageClearsSla() {
        String cc = country();
        User rep = sales("Rep", cc, false);
        Integer id = contactFor(cc);
        assignTo(id, rep);

        contactService.changeStage(id, new ChangeStage(CrmStage.WON, null, null), rep.getId());

        assertEquals(CrmSlaStatus.NONE, reload(id).getSlaStatus());
        assertNull(reload(id).getSlaDueAt());
    }

    @Test
    @DisplayName("Log cuộc gọi cũ trước lúc gán không được tính là phản hồi sớm")
    void backdatedLogIsClampedToSlaStart() {
        String cc = country();
        User rep = sales("Rep", cc, false);
        Integer id = contactFor(cc);
        assignTo(id, rep);
        LocalDateTime started = reload(id).getSlaStartedAt();

        activityService.addNote(id, new AddNote(CrmNoteType.CALL, "Gọi bù hôm qua", started.minusHours(2),
                null, null, null, null), rep.getId());

        assertFalse(reload(id).getFirstResponseAt().isBefore(started));
    }

    @Test
    @DisplayName("Chuyển sang người phụ trách khác mở lần đo mới, xoá phản hồi cũ")
    void reassignRestartsSla() {
        String cc = country();
        User first = sales("First", cc, false);
        User second = sales("Second", cc, false);
        Integer id = contactFor(cc);
        assignTo(id, first);
        activityService.addNote(id, new AddNote(CrmNoteType.CALL, "Đã gọi", null, null, null, null, null), first.getId());
        assertEquals(CrmSlaStatus.MET, reload(id).getSlaStatus());

        assignTo(id, second);

        CrmContact c = reload(id);
        assertEquals(second.getId(), c.getOwnerUserId());
        assertEquals(CrmSlaStatus.RUNNING, c.getSlaStatus());
        assertNull(c.getFirstResponseAt());
        assertTrue(c.getSlaDueAt().isAfter(c.getSlaStartedAt()));
    }

    @Test
    @DisplayName("Job chuyển quá hạn sang BREACHED, báo giám đốc nước đúng một lần")
    void jobMarksBreachedAndNotifiesManagerOnce() {
        String cc = country();
        sales("Rep", cc, false);
        User manager = sales("Manager", cc, true);
        Integer id = contactFor(cc);
        LocalDateTime now = LocalDateTime.of(2026, 11, 4, 10, 0);
        jdbc.update("UPDATE crm_contacts SET sla_started_at = ?, sla_due_at = ? WHERE id = ?",
                Timestamp.valueOf(now.minusHours(7)), Timestamp.valueOf(now.minusMinutes(5)), id);

        assertEquals(1, slaService.sweep(now));
        assertEquals(CrmSlaStatus.BREACHED, reload(id).getSlaStatus());
        assertNotNull(reload(id).getSlaBreachedAt());
        assertEquals(1, notifications(manager.getId(), CrmNotificationService.SLA_BREACHED, id));

        assertEquals(0, slaService.sweep(now), "chạy lại không báo thêm");
        assertEquals(1, notifications(manager.getId(), CrmNotificationService.SLA_BREACHED, id));
    }

    @Test
    @DisplayName("Bộ lọc sla=BREACHED chỉ trả khách còn mở đang quá hạn")
    void filterFindsBreachedContacts() {
        String cc = country();
        User rep = sales("Rep", cc, false);
        Integer id = contactFor(cc);
        jdbc.update("UPDATE crm_contacts SET sla_status = 'BREACHED', sla_breached_at = ? WHERE id = ?",
                Timestamp.valueOf(LocalDateTime.now()), id);

        var filter = new ContactFilter(null, null, null, null, null, null, null, null, null, null, null, null, "BREACHED");
        var page = contactService.search(filter, rep.getId(), CrmScope.global(null), 0, 100,
                CrmContactService.ContactSort.UPDATED, Sort.Direction.DESC);
        assertTrue(page.items().stream().anyMatch(c -> c.id().equals(id)));
    }

    @Test
    @DisplayName("Nhiều khách cùng nước quá hạn chỉ tạo một thông báo cho giám đốc")
    void jobGroupsBreachesPerManager() {
        String cc = country();
        sales("Rep", cc, false);
        User manager = sales("Manager", cc, true);
        Integer first = contactFor(cc);
        Integer second = contactFor(cc);
        LocalDateTime now = LocalDateTime.of(2026, 11, 4, 10, 0);
        jdbc.update("UPDATE crm_contacts SET sla_started_at = ?, sla_due_at = ? WHERE id IN (?, ?)",
                Timestamp.valueOf(now.minusHours(7)), Timestamp.valueOf(now.minusMinutes(5)), first, second);

        slaService.sweep(now);

        assertEquals(1, notifications(manager.getId(), CrmNotificationService.SLA_BREACHED));
    }

    @Test
    @DisplayName("Job báo trước cho giám đốc khi còn ít hơn 60 phút làm việc")
    void jobWarnsBeforeDue() {
        String cc = country();
        sales("Rep", cc, false);
        User manager = sales("Manager", cc, true);
        Integer id = contactFor(cc);
        LocalDateTime now = LocalDateTime.of(2026, 11, 4, 14, 0);
        jdbc.update("UPDATE crm_contacts SET sla_started_at = ?, sla_due_at = ? WHERE id = ?",
                Timestamp.valueOf(now.minusHours(5)), Timestamp.valueOf(now.plusMinutes(20)), id);

        slaService.sweep(now);

        assertEquals(CrmSlaStatus.RUNNING, reload(id).getSlaStatus());
        assertEquals(1, notifications(manager.getId(), CrmNotificationService.SLA_WARNING, id));
    }
}
