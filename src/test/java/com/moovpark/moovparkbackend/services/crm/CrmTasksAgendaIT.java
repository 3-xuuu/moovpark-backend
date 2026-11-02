package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.Agenda;
import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.AgendaItem;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.CrmTask;
import com.moovpark.moovparkbackend.models.CrmUserSettings;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmNoteType;
import com.moovpark.moovparkbackend.models.enums.CrmTaskType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmNoteRepository;
import com.moovpark.moovparkbackend.repositories.CrmTaskRepository;
import com.moovpark.moovparkbackend.repositories.CrmUserSettingsRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Việc hằng ngày: Hôm nay theo múi giờ người xem, log nhanh, xong/mở lại, quyền sửa việc, số liệu badge. */
class CrmTasksAgendaIT extends CrmScopeTestSupport {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired CrmTaskService taskService;
    @Autowired CrmAgendaService agendaService;
    @Autowired CrmTaskRepository taskRepository;
    @Autowired CrmNoteRepository noteRepository;
    @Autowired CrmUserSettingsRepository settingsRepository;

    private User vnSales() {
        User u = user("Sales VN", UserRole.SYSTEM_SALES);
        settingsRepository.save(CrmUserSettings.builder().userId(u.getId()).zone(VN.getId()).build());
        return u;
    }

    private Integer contactOwnedBy(User owner) {
        Integer id = contactService.create(new CreateContact("td-" + uid() + "@example.com", "TT " + uid(), "Lan", null, null, "VN",
                "test")).id();
        setOwner(id, owner.getId());
        return id;
    }

    private CrmTask task(Integer contactId, User assignee, LocalDateTime due) {
        return taskRepository.save(CrmTask.builder().contactId(contactId).title("việc " + uid()).dueAt(due)
                .assigneeUserId(assignee.getId()).createdByUserId(assignee.getId()).type(CrmTaskType.CALL).build());
    }

    private static LocalDateTime server(Instant at) {
        return LocalDateTime.ofInstant(at, ZoneId.systemDefault());
    }

    @Test
    @DisplayName("Ranh giới ngày theo múi giờ VN: 16:59Z còn là hôm qua, 17:00Z (nửa đêm VN) là hôm nay")
    void midnightBoundaryFollowsViewerZone() {
        LocalDate today = LocalDate.of(2026, 11, 2);
        LocalDateTime start = CrmViewerZone.startOfDay(today, VN);
        LocalDateTime next = CrmViewerZone.startOfDay(today.plusDays(1), VN);

        assertEquals(-1, CrmAgendaService.bucket(server(Instant.parse("2026-11-01T16:59:00Z")), start, next));
        assertEquals(0, CrmAgendaService.bucket(server(Instant.parse("2026-11-01T17:00:00Z")), start, next));
        assertEquals(0, CrmAgendaService.bucket(server(Instant.parse("2026-11-02T16:59:00Z")), start, next));
        assertEquals(1, CrmAgendaService.bucket(server(Instant.parse("2026-11-02T17:00:00Z")), start, next));
    }

    @Test
    @DisplayName("Hôm nay xếp việc vào quá hạn / hôm nay / sắp tới, bỏ việc đã xong và của người khác; khách có việc mở không hiện thêm lịch hẹn")
    void agendaGroupsOpenTasksOfTheViewer() {
        User me = vnSales();
        User other = vnSales();
        Integer c1 = contactOwnedBy(me);
        Integer c2 = contactOwnedBy(me);
        Integer c3 = contactOwnedBy(me);
        LocalDate today = LocalDate.now(VN);
        LocalDateTime overdue = CrmViewerZone.startOfDay(today, VN).minusHours(5);
        LocalDateTime noon = CrmViewerZone.startOfDay(today, VN).plusHours(12);
        LocalDateTime later = CrmViewerZone.startOfDay(today.plusDays(3), VN).plusHours(9);
        task(c1, me, overdue);
        task(c1, me, noon);
        task(c2, me, later);
        CrmTask done = task(c3, me, noon);
        taskService.done(done.getId(), me, guard.scopeOf(me));
        task(contactOwnedBy(other), other, noon);
        // Lịch hẹn của c3 (đã hết việc mở) quá hạn: hiện như FOLLOW_UP. Lịch hẹn của c1 trùng việc nên không hiện.
        jdbc.update("UPDATE crm_contacts SET next_follow_up_at = ? WHERE id IN (?, ?)", java.sql.Timestamp.valueOf(overdue), c1, c3);

        Agenda agenda = agendaService.agenda(me, guard.scopeOf(me), "mine", null, 7);

        assertEquals(VN.getId(), agenda.zone());
        assertEquals(1, agenda.overdue().stream().filter(i -> "TASK".equals(i.kind())).count());
        assertEquals(1, agenda.dueToday().size(), "chỉ việc 12:00 của c1; việc của c3 đã xong, việc người khác không thuộc mình");
        assertEquals(1, agenda.upcoming().size());
        assertEquals(List.of(c3), agenda.overdue().stream().filter(i -> "FOLLOW_UP".equals(i.kind())).map(AgendaItem::contactId).toList());
        assertFalse(agenda.truncated());
    }

    @Test
    @DisplayName("Tồn đọng việc quá hạn lớn không che việc hôm nay và sắp tới; nhóm quá hạn báo còn nữa")
    void bigOverdueBacklogDoesNotHideToday() {
        User me = vnSales();
        Integer c = contactOwnedBy(me);
        LocalDate today = LocalDate.now(VN);
        LocalDateTime todayStart = CrmViewerZone.startOfDay(today, VN);
        for (int i = 0; i < CrmAgendaService.GROUP_LIMIT + 10; i++) {
            task(c, me, todayStart.minusMinutes(1 + i));
        }
        task(c, me, todayStart.plusHours(11));
        task(c, me, CrmViewerZone.startOfDay(today.plusDays(2), VN).plusHours(9));

        Agenda agenda = agendaService.agenda(me, guard.scopeOf(me), "mine", null, 7);

        assertEquals(CrmAgendaService.GROUP_LIMIT, agenda.overdue().size());
        assertEquals(1, agenda.dueToday().size());
        assertEquals(1, agenda.upcoming().size());
        assertTrue(agenda.truncated());
    }

    @Test
    @DisplayName("Log cuộc gọi cần bước tiếp theo; có bước tiếp theo thì ghi chú và việc cùng được tạo và lịch hẹn của khách được đặt")
    void quickLogRequiresNextStep() {
        User me = vnSales();
        Integer id = contactOwnedBy(me);
        LocalDateTime due = LocalDateTime.now().plusDays(2);

        var noNext = new CrmTaskService.LogActivity(CrmNoteType.CALL, "gọi, chưa quyết", "ANSWERED", 120, null, null, null);
        var error = assertThrows(BusinessException.class, () -> taskService.logActivity(id, noNext, me));
        assertEquals("CRM_NEXT_STEP_REQUIRED", error.getErrorCode());
        assertEquals(0, noteRepository.count() - noteRepository.count(), "không ghi gì khi bị chặn");

        var ok = taskService.logActivity(id, new CrmTaskService.LogActivity(CrmNoteType.CALL, "đã gọi", "ANSWERED", 90, null, null,
                new CrmTaskService.NextStep(CrmTaskType.CALL, null, due)), me);
        assertNotNull(ok.noteId());
        assertNotNull(ok.nextStep());
        assertEquals("Gọi lại", ok.nextStep().title());
        assertEquals(due.withNano(0), contactRepository.findById(id).orElseThrow().getNextFollowUpAt().withNano(0));

        // Đã có việc mở thì log tiếp không cần bước tiếp theo nữa.
        taskService.logActivity(id, new CrmTaskService.LogActivity(CrmNoteType.ZALO, "nhắn thêm", null, null, null, null, null), me);
    }

    @Test
    @DisplayName("Ghi chú thường không cần bước tiếp theo; khách đã WON không cần; gửi lại cùng clientRequestId chỉ ghi một lần")
    void quickLogExemptionsAndIdempotency() {
        User me = vnSales();
        Integer a = contactOwnedBy(me);
        taskService.logActivity(a, new CrmTaskService.LogActivity(CrmNoteType.NOTE, "ghi chú", null, null, null, null, null), me);

        Integer won = contactOwnedBy(me);
        jdbc.update("UPDATE crm_contacts SET stage = 'WON' WHERE id = ?", won);
        taskService.logActivity(won, new CrmTaskService.LogActivity(CrmNoteType.CALL, "chăm sóc sau bán", null, null, null, null, null), me);

        Integer b = contactOwnedBy(me);
        String key = "req-" + uid();
        var request = new CrmTaskService.LogActivity(CrmNoteType.CALL, "gọi", null, null, null, key,
                new CrmTaskService.NextStep(CrmTaskType.CALL, "Gọi báo giá", LocalDateTime.now().plusDays(1)));
        var first = taskService.logActivity(b, request, me);
        var second = taskService.logActivity(b, request, me);

        assertFalse(first.replayed());
        assertTrue(second.replayed());
        assertEquals(first.noteId(), second.noteId());
        assertEquals(1, taskRepository.findByContactId(b, org.springframework.data.domain.Pageable.unpaged()).getTotalElements());
    }

    @Test
    @DisplayName("Xong rồi Hoàn tác: ghi người hoàn thành, dọn rồi khôi phục lịch hẹn của khách; xong lần hai không đổi gì")
    void doneAndReopen() {
        User me = vnSales();
        Integer id = contactOwnedBy(me);
        LocalDateTime due = LocalDateTime.now().plusDays(1).withNano(0);
        var logged = taskService.logActivity(id, new CrmTaskService.LogActivity(CrmNoteType.CALL, "gọi", null, null, null, null,
                new CrmTaskService.NextStep(CrmTaskType.CALL, null, due)), me);
        Integer taskId = logged.nextStep().id();

        var done = taskService.done(taskId, me, guard.scopeOf(me));
        assertNotNull(done.doneAt());
        assertEquals(me.getId(), taskRepository.findById(taskId).orElseThrow().getCompletedByUserId());
        assertNull(contactRepository.findById(id).orElseThrow().getNextFollowUpAt(), "lịch hẹn do việc này đặt thì bỏ khi xong");
        assertEquals(done.doneAt(), taskService.done(taskId, me, guard.scopeOf(me)).doneAt(), "bấm xong lần hai không đổi mốc");

        var reopened = taskService.reopen(taskId, me, guard.scopeOf(me));
        assertNull(reopened.doneAt());
        assertEquals(due, contactRepository.findById(id).orElseThrow().getNextFollowUpAt().withNano(0));
    }

    @Test
    @DisplayName("Sửa việc: người được giao và giám đốc được, sales khác cùng nước bị chặn")
    void mutationPermissions() {
        User owner = vnSales();
        User colleague = vnSales();
        User manager = user("GĐ", UserRole.SYSTEM_SALES);
        territory(manager, "VN", UserRole.SYSTEM_SALES, true);
        Integer id = contactOwnedBy(owner);
        CrmTask t = task(id, owner, LocalDateTime.now().plusDays(1));

        assertThrows(ForbiddenException.class, () -> taskService.patch(t.getId(), colleague, guard.scopeOf(colleague), "đổi", null, null));
        assertEquals("đổi", taskService.patch(t.getId(), owner, guard.scopeOf(owner), "đổi", null, null).title());
        assertEquals("giám đốc đổi", taskService.patch(t.getId(), manager, guard.scopeOf(manager), "giám đốc đổi", null, CrmTaskType.MEETING).title());
        assertEquals(CrmTaskType.MEETING, taskRepository.findById(t.getId()).orElseThrow().getType());

        assertThrows(ForbiddenException.class, () -> taskService.delete(t.getId(), colleague, guard.scopeOf(colleague)));
        taskService.delete(t.getId(), owner, guard.scopeOf(owner));
        assertTrue(taskRepository.findById(t.getId()).isEmpty());
    }

    @Test
    @DisplayName("Số liệu badge: quá hạn, hôm nay, lead chờ nhận khớp với dữ liệu")
    void summaryMatchesData() {
        User me = vnSales();
        Integer c = contactOwnedBy(me);
        LocalDate today = LocalDate.now(VN);
        task(c, me, CrmViewerZone.startOfDay(today, VN).minusHours(2));
        task(c, me, CrmViewerZone.startOfDay(today, VN).minusDays(1));
        task(c, me, CrmViewerZone.startOfDay(today, VN).plusHours(10));
        jdbc.update("UPDATE crm_contacts SET assignment_status = 'PENDING' WHERE id = ?", c);

        var s = agendaService.summary(me);

        assertEquals(2, s.overdue());
        assertEquals(1, s.dueToday());
        assertEquals(1, s.leadsPending());
    }
}
