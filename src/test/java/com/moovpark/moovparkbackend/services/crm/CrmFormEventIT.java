package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmFormKind;
import com.moovpark.moovparkbackend.models.enums.CrmFormTicketStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmFormSubmissionRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.crm.CrmFormEventService.EventSettings;
import com.moovpark.moovparkbackend.services.crm.CrmFormService.FormView;
import com.moovpark.moovparkbackend.services.crm.CrmFormService.SaveRequest;
import com.moovpark.moovparkbackend.services.crm.CrmFormSubmissionService.Result;
import com.moovpark.moovparkbackend.services.crm.CrmFormSubmissionService.Submit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Form sự kiện (Phase F2): số chỗ dưới tải đồng thời, danh sách chờ, huỷ và đôn, check-in, thư nhắc, xoá GDPR.
 *
 * <p>DB dùng chung giữa các lớp test nên mọi ca dùng email và slug riêng theo {@link #uid()}; kiểm số liệu theo từng form,
 * không đếm toàn bảng.</p>
 */
@SpringBootTest(properties = {"app.crm.forms.enabled=true", "app.crm.forms.events-enabled=true"})
@ActiveProfiles("test")
class CrmFormEventIT {

    @Autowired CrmFormService formService;
    @Autowired CrmFormEventService eventService;
    @Autowired CrmFormSubmissionService submitService;
    @Autowired CrmFormEventJob job;
    @Autowired CrmFormSubmissionRepository submissions;
    @Autowired CrmContactRepository contacts;
    @Autowired CrmGdprService gdpr;
    @Autowired UserRepository userRepository;
    @Autowired JdbcTemplate jdbc;
    @MockBean EmailService emailService;

    private static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private Integer actor() {
        String email = "event-admin-" + uid() + "@test.local";
        return userRepository.save(User.builder().username(email).email(email).password("{noop}x").fullName("Event admin")
                .isActive(true).roles(Set.of(UserRole.SYSTEM_ADMIN)).build()).getId();
    }

    private static String email() {
        return "ev-" + uid() + "@example.com";
    }

    /** Form sự kiện đã xuất bản: bắt đầu sau 3 ngày, có địa điểm và link online, {@code capacity} chỗ. */
    private FormView event(Integer actor, Integer capacity, boolean waitlist, List<Integer> reminders) {
        FormView created = formService.create(new SaveRequest(null, CrmFormKind.EVENT, "en", "Webinar " + uid(), null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null), actor);
        OffsetDateTime start = OffsetDateTime.now().plusDays(3);
        eventService.saveSettings(created.id(), new EventSettings(start, start.plusHours(2), "Asia/Ho_Chi_Minh", "Hà Nội, 12 Phố Huế",
                "https://meet.example.com/abc", capacity, waitlist, reminders, null), actor);
        return formService.publish(created.id(), actor);
    }

    private Result register(String slug, String email) {
        return submitService.submit(slug, new Submit(new HashMap<>(Map.of("name", "Khách " + uid(), "email", email)),
                "idem-" + uid() + uid(), null, null));
    }

    private CrmFormTicketStatus statusOf(String token) {
        return submissions.findByTicketToken(token).orElseThrow().getStatus();
    }

    private long count(Integer formId, CrmFormTicketStatus status) {
        return submissions.countByFormIdAndStatus(formId, status);
    }

    private void awaitMail(String to, int times) {
        verify(emailService, times(times)).sendEmailWithAttachment(eq(to), anyString(), anyString(), eq("event.ics"), any(byte[].class), anyString());
    }

    @Test
    @DisplayName("Form sự kiện mới có giờ mặc định; cài đặt sai bị từ chối; form thường không có khối sự kiện")
    void settings() {
        Integer actor = actor();
        FormView created = formService.create(new SaveRequest(null, CrmFormKind.EVENT, "en", "Ev " + uid(), null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null), actor);
        assertNotNull(created.event());
        assertNotNull(created.event().startsAt(), "giờ mặc định để thoả ràng buộc DB");
        assertEquals(List.of(1440, 60), created.event().reminderOffsetsMin());

        OffsetDateTime start = OffsetDateTime.now().plusDays(2);
        assertThrows(BusinessException.class, () -> eventService.saveSettings(created.id(),
                new EventSettings(start, start.minusHours(1), null, "x", null, null, null, null, null), actor), "kết thúc trước bắt đầu");
        assertThrows(BusinessException.class, () -> eventService.saveSettings(created.id(),
                new EventSettings(null, null, "Mars/Olympus", "x", null, null, null, null, null), actor), "múi giờ lạ");
        assertThrows(BusinessException.class, () -> eventService.saveSettings(created.id(),
                new EventSettings(null, null, null, "x", "http://insecure.example.com", null, null, null, null), actor), "link online phải https");
        assertThrows(BusinessException.class, () -> eventService.saveSettings(created.id(),
                new EventSettings(null, null, null, "x", null, 0, null, null, null), actor), "số chỗ 0");
        assertThrows(BusinessException.class, () -> eventService.saveSettings(created.id(),
                new EventSettings(null, null, null, "x", null, null, null, List.of(1), null), actor), "mốc nhắc dưới 5 phút");
        assertThrows(BusinessException.class, () -> formService.publish(created.id(), actor), "chưa có địa điểm thì không xuất bản được");

        eventService.saveSettings(created.id(), new EventSettings(start, null, "Europe/London", "London", null, 50, false, List.of(60, 1440, 60), null), actor);
        FormView saved = formService.get(created.id());
        assertEquals("Europe/London", saved.event().timezone());
        assertEquals(List.of(1440, 60), saved.event().reminderOffsetsMin(), "mốc nhắc sắp giảm dần, bỏ trùng");
        assertFalse(saved.event().waitlistEnabled());
        eventService.saveSettings(created.id(), new EventSettings(null, null, null, null, null, null, null, null, List.of("capacity")), actor);
        assertNull(formService.get(created.id()).event().capacity(), "clear gỡ sức chứa");

        FormView generic = formService.create(new SaveRequest(null, null, "en", "Gen " + uid(), null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null), actor);
        assertNull(generic.event());
        assertThrows(BusinessException.class, () -> eventService.saveSettings(generic.id(),
                new EventSettings(start, null, null, "x", null, null, null, null, null), actor));
    }

    @Test
    @DisplayName("20 người cùng đăng ký 5 chỗ: đúng 5 có chỗ, 15 vào danh sách chờ, không ai bị bán lố")
    void capacityHoldsUnderConcurrency() throws Exception {
        Integer actor = actor();
        FormView form = event(actor, 5, true, List.of());
        int n = 20;
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Result>> futures = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String email = email();
            futures.add(pool.submit(() -> {
                go.await();
                return register(form.slug(), email);
            }));
        }
        go.countDown();
        int registered = 0;
        int waitlisted = 0;
        for (Future<Result> f : futures) {
            Result r = f.get(60, TimeUnit.SECONDS);
            assertNotNull(r.ticketToken());
            if ("REGISTERED".equals(r.ticketStatus())) registered++;
            else if ("WAITLISTED".equals(r.ticketStatus())) waitlisted++;
        }
        pool.shutdown();
        assertEquals(5, registered);
        assertEquals(15, waitlisted);
        assertEquals(5, count(form.id(), CrmFormTicketStatus.REGISTERED));
        assertEquals(15, count(form.id(), CrmFormTicketStatus.WAITLISTED));
        assertEquals(20, jdbc.queryForObject("SELECT count(DISTINCT ticket_code) FROM crm_form_submissions WHERE form_id = ?", Integer.class, form.id()),
                "mỗi vé một mã ngắn riêng");
    }

    @Test
    @DisplayName("Huỷ vé thì người chờ lâu nhất được đôn lên và nhận thư kèm lịch; huỷ lại không đôn thêm")
    void cancelPromotesOldestWaiting() {
        Integer actor = actor();
        FormView form = event(actor, 1, true, List.of());
        String a = email();
        String b = email();
        String c = email();
        Result ra = register(form.slug(), a);
        Result rb = register(form.slug(), b);
        Result rc = register(form.slug(), c);
        assertEquals("REGISTERED", ra.ticketStatus());
        assertEquals("WAITLISTED", rb.ticketStatus());
        assertEquals("WAITLISTED", rc.ticketStatus());
        awaitMail(a, 1);
        verify(emailService, never()).sendEmailWithAttachment(eq(b), anyString(), anyString(), anyString(), any(byte[].class), anyString());

        eventService.cancelByToken(ra.ticketToken());
        assertEquals(CrmFormTicketStatus.CANCELLED, statusOf(ra.ticketToken()));
        assertEquals(CrmFormTicketStatus.REGISTERED, statusOf(rb.ticketToken()), "người chờ lâu nhất lên trước");
        assertEquals(CrmFormTicketStatus.WAITLISTED, statusOf(rc.ticketToken()));
        assertNotNull(submissions.findByTicketToken(rb.ticketToken()).orElseThrow().getPromotedAt());
        awaitMail(b, 1);

        eventService.cancelByToken(ra.ticketToken());
        assertEquals(CrmFormTicketStatus.WAITLISTED, statusOf(rc.ticketToken()), "huỷ lần hai không đôn thêm");
        assertEquals(1, count(form.id(), CrmFormTicketStatus.REGISTERED));
    }

    @Test
    @DisplayName("Đăng ký lại cùng email không tạo vé mới và không lộ token; người đã huỷ đăng ký lại được")
    void duplicateRegistration() {
        Integer actor = actor();
        FormView form = event(actor, 10, true, List.of());
        String email = email();
        Result first = register(form.slug(), email);
        Result again = register(form.slug(), email);
        assertEquals("ALREADY_REGISTERED", again.ticketStatus());
        assertNull(again.ticketToken(), "ai biết email cũng gửi được form, nên không trả token của vé cũ");
        assertEquals(1, submissions.countByFormId(form.id()));
        // Lần điền lại nằm trong hạn mức gửi lại vé (một thư mỗi vé mỗi 5 phút): chỉ có thư xác nhận ban đầu, không dội thêm.
        awaitMail(email, 1);
        assertFalse(eventService.claimPublicResend(submissions.findByTicketToken(first.ticketToken()).orElseThrow().getId()),
                "hạn mức gửi lại vé đã bị lần điền lại chiếm");

        eventService.cancelByToken(first.ticketToken());
        Result third = register(form.slug(), email);
        assertEquals("REGISTERED", third.ticketStatus());
        assertEquals(2, submissions.countByFormId(form.id()));
    }

    @Test
    @DisplayName("Hết chỗ và tắt danh sách chờ thì từ chối 409 và không tạo khách mới")
    void fullWithoutWaitlist() {
        Integer actor = actor();
        FormView form = event(actor, 1, false, List.of());
        register(form.slug(), email());
        String late = email();
        ConflictException ex = assertThrows(ConflictException.class, () -> register(form.slug(), late));
        assertEquals("CRM_FORM_FULL", ex.getErrorCode());
        assertTrue(contacts.findByEmail(late).isEmpty(), "bị từ chối sớm nên không đẻ khách rác");
    }

    @Test
    @DisplayName("Tăng số chỗ đôn người chờ; sự kiện đã diễn ra thì đóng đăng ký")
    void capacityIncreaseAndEnded() {
        Integer actor = actor();
        FormView form = event(actor, 1, true, List.of());
        register(form.slug(), email());
        Result w1 = register(form.slug(), email());
        Result w2 = register(form.slug(), email());
        assertEquals(1, count(form.id(), CrmFormTicketStatus.REGISTERED));

        eventService.saveSettings(form.id(), new EventSettings(null, null, null, null, null, 3, null, null, null), actor);
        assertEquals(CrmFormTicketStatus.REGISTERED, statusOf(w1.ticketToken()));
        assertEquals(CrmFormTicketStatus.REGISTERED, statusOf(w2.ticketToken()));

        jdbc.update("UPDATE crm_forms SET event_starts_at = now() - interval '3 hours', event_ends_at = now() - interval '1 hour' WHERE id = ?", form.id());
        BusinessException closed = assertThrows(BusinessException.class, () -> register(form.slug(), email()));
        assertEquals("CRM_FORM_CLOSED", closed.getErrorCode());
    }

    @Test
    @DisplayName("Sau khi sự kiện kết thúc: chủ vé không tự huỷ được (vé giữ nguyên để còn vào danh sách vắng mặt)")
    void selfCancelAfterEventEnded() {
        Integer actor = actor();
        FormView form = event(actor, 10, true, List.of());
        Result reg = register(form.slug(), email());
        jdbc.update("UPDATE crm_forms SET event_starts_at = now() - interval '3 hours', event_ends_at = now() - interval '1 hour' WHERE id = ?", form.id());
        ConflictException ended = assertThrows(ConflictException.class, () -> eventService.cancelByToken(reg.ticketToken()));
        assertEquals("CRM_TICKET_EVENT_ENDED", ended.getErrorCode());
        assertEquals(CrmFormTicketStatus.REGISTERED, statusOf(reg.ticketToken()));
    }

    @Test
    @DisplayName("Check-in bằng mã ngắn (gõ tay có khoảng trắng, chữ thường) và bằng token; quét lại vẫn thành công; chờ/huỷ bị từ chối; bỏ check-in được")
    void checkIn() {
        Integer actor = actor();
        FormView form = event(actor, 1, true, List.of());
        Result seated = register(form.slug(), email());
        Result waiting = register(form.slug(), email());
        String code = submissions.findByTicketToken(seated.ticketToken()).orElseThrow().getTicketCode();

        var first = eventService.checkIn(form.id(), (" " + code.substring(0, 4) + "-" + code.substring(4)).toLowerCase(), actor);
        assertEquals("ATTENDED", first.status());
        assertFalse(first.alreadyCheckedIn());
        var again = eventService.checkIn(form.id(), seated.ticketToken(), actor);
        assertTrue(again.alreadyCheckedIn(), "quét lại không báo lỗi");

        String waitCode = submissions.findByTicketToken(waiting.ticketToken()).orElseThrow().getTicketCode();
        assertEquals("CRM_TICKET_WAITLISTED", assertThrows(ConflictException.class, () -> eventService.checkIn(form.id(), waitCode, actor)).getErrorCode());
        assertThrows(ResourceNotFoundException.class, () -> eventService.checkIn(form.id(), "ZZZZZZZZ", actor));
        // Mã của form khác không dùng được ở form này.
        FormView other = event(actor, 5, true, List.of());
        assertThrows(ResourceNotFoundException.class, () -> eventService.checkIn(other.id(), code, actor));

        assertEquals("CRM_TICKET_ATTENDED", assertThrows(ConflictException.class, () -> eventService.cancelByToken(seated.ticketToken())).getErrorCode());
        Long id = submissions.findByTicketToken(seated.ticketToken()).orElseThrow().getId();
        eventService.undoCheckIn(form.id(), id, actor);
        assertEquals(CrmFormTicketStatus.REGISTERED, statusOf(seated.ticketToken()));
        eventService.cancelByToken(seated.ticketToken());
        assertEquals("CRM_TICKET_CANCELLED", assertThrows(ConflictException.class, () -> eventService.checkIn(form.id(), code, actor)).getErrorCode());
    }

    @Test
    @DisplayName("Trang vé: người chờ không thấy link online, vé có chỗ thấy; .ics đúng định dạng; QR chỉ cho vé có chỗ")
    void ticketViewAndIcs() {
        Integer actor = actor();
        FormView form = event(actor, 1, true, List.of());
        Result seated = register(form.slug(), email());
        Result waiting = register(form.slug(), email());

        var seatedView = eventService.ticket(seated.ticketToken());
        assertEquals("https://meet.example.com/abc", seatedView.onlineUrl());
        assertTrue(seatedView.canCancel());
        var waitingView = eventService.ticket(waiting.ticketToken());
        assertNull(waitingView.onlineUrl());
        assertNull(waitingView.googleCalendarUrl());

        String ics = new String(eventService.ics(seated.ticketToken()), StandardCharsets.UTF_8);
        assertTrue(ics.startsWith("BEGIN:VCALENDAR\r\n"));
        assertTrue(ics.contains("METHOD:PUBLISH\r\n") && ics.contains("DTSTART:") && ics.endsWith("END:VCALENDAR\r\n"));
        assertThrows(ResourceNotFoundException.class, () -> eventService.ics(waiting.ticketToken()));
        assertTrue(eventService.qr(seated.ticketToken(), 256).length > 100);
        assertThrows(ResourceNotFoundException.class, () -> eventService.qr(waiting.ticketToken(), 256));
        assertThrows(ResourceNotFoundException.class, () -> eventService.ticket("0".repeat(64)));
        assertThrows(ResourceNotFoundException.class, () -> eventService.ticket("short"));
    }

    @Test
    @DisplayName("Thư nhắc: chỉ người đã đăng ký TRƯỚC mốc nhắc, mỗi mốc đúng một lần; không nhắc người chờ hoặc đã huỷ")
    void reminders() {
        Integer actor = actor();
        FormView created = formService.create(new SaveRequest(null, CrmFormKind.EVENT, "en", "Nhắc " + uid(), null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null), actor);
        OffsetDateTime start = OffsetDateTime.now().plusMinutes(30);
        eventService.saveSettings(created.id(), new EventSettings(start, start.plusHours(2), "Asia/Ho_Chi_Minh", "Sảnh A", null, 2,
                true, List.of(60), null), actor);
        FormView form = formService.publish(created.id(), actor);

        String early = email();
        String late = email();
        String cancelled = email();
        String waiting = email();
        Result rEarly = register(form.slug(), early);
        Result rCancelled = register(form.slug(), cancelled);
        register(form.slug(), waiting); // sức chứa 2: người này vào danh sách chờ
        // Mốc nhắc 60 phút trước giờ đã qua 30 phút. Chỉ vé đăng ký trước mốc đó mới được nhắc.
        jdbc.update("UPDATE crm_form_submissions SET submitted_at = ? WHERE ticket_token IN (?, ?)", LocalDateTime.now().minusHours(3),
                rEarly.ticketToken(), rCancelled.ticketToken());
        eventService.cancelByToken(rCancelled.ticketToken()); // nhả chỗ cho người chờ (đăng ký sau mốc nên cũng không được nhắc)
        register(form.slug(), late); // đăng ký sau mốc nhắc (hết chỗ nên vào danh sách chờ)

        job.processDue(OffsetDateTime.now());
        job.processDue(OffsetDateTime.now()); // chạy lặp: không gửi trùng

        int claimed = jdbc.queryForObject("SELECT count(*) FROM crm_form_reminders_sent r JOIN crm_form_submissions s ON s.id = r.submission_id WHERE s.form_id = ?",
                Integer.class, form.id());
        assertEquals(1, claimed, "chỉ vé early được nhắc, đúng một lần");
        // early: 1 thư xác nhận + 1 thư nhắc, cùng gửi kèm lịch.
        awaitMail(early, 2);
        verify(emailService, never()).sendEmail(eq(cancelled), contains("Reminder"), anyString());
        verify(emailService, never()).sendEmailWithAttachment(eq(late), anyString(), anyString(), anyString(), any(byte[].class), anyString());
        // Người chờ được đôn (đăng ký sau mốc nhắc): chỉ nhận thư "có chỗ", không nhận thư nhắc.
        awaitMail(waiting, 1);
    }

    @Test
    @DisplayName("Gắn tag đã đến / vắng mặt sau sự kiện; trước giờ bắt đầu thì từ chối")
    void attendanceTags() {
        Integer actor = actor();
        FormView form = event(actor, 5, true, List.of());
        String came = email();
        String absent = email();
        Result rCame = register(form.slug(), came);
        register(form.slug(), absent);
        eventService.checkIn(form.id(), rCame.ticketToken(), actor);
        assertThrows(BusinessException.class, () -> eventService.tagAttendance(form.id(), actor), "sự kiện chưa bắt đầu");

        jdbc.update("UPDATE crm_forms SET event_starts_at = now() - interval '3 hours', event_ends_at = now() - interval '1 hour' WHERE id = ?", form.id());
        var tags = eventService.tagAttendance(form.id(), actor);
        assertEquals(1, tags.attended());
        assertEquals(1, tags.noShow());
        assertTrue(tags.attendedTag().endsWith("-attended") && tags.noShowTag().endsWith("-no-show"));
        List<String> cameTags = jdbc.queryForList("SELECT tag FROM crm_contact_tags WHERE contact_id = ?", String.class,
                contacts.findByEmail(came).orElseThrow().getId());
        List<String> absentTags = jdbc.queryForList("SELECT tag FROM crm_contact_tags WHERE contact_id = ?", String.class,
                contacts.findByEmail(absent).orElseThrow().getId());
        assertTrue(cameTags.contains(tags.attendedTag()) && !cameTags.contains(tags.noShowTag()), cameTags.toString());
        assertTrue(absentTags.contains(tags.noShowTag()) && !absentTags.contains(tags.attendedTag()), absentTags.toString());
        eventService.tagAttendance(form.id(), actor); // chạy lại an toàn
    }

    @Test
    @DisplayName("Xoá khách theo GDPR huỷ vé, thu token và đôn người chờ lên")
    void gdprEraseReleasesSeat() {
        Integer actor = actor();
        FormView form = event(actor, 1, true, List.of());
        String gone = email();
        Result seated = register(form.slug(), gone);
        Result waiting = register(form.slug(), email());
        Integer contactId = contacts.findByEmail(gone).orElseThrow().getId();

        gdpr.erase(contactId, "Yêu cầu xoá dữ liệu của chủ dữ liệu", actor);

        var sub = jdbc.queryForMap("SELECT status, ticket_token, ticket_code FROM crm_form_submissions WHERE contact_id = ?", contactId);
        assertEquals("CANCELLED", sub.get("status"));
        assertNull(sub.get("ticket_token"));
        assertNull(sub.get("ticket_code"));
        assertThrows(ResourceNotFoundException.class, () -> eventService.ticket(seated.ticketToken()));
        assertEquals(CrmFormTicketStatus.REGISTERED, statusOf(waiting.ticketToken()), "chỗ nhả ra được đôn cho người chờ");
        verify(emailService, atLeastOnce()).sendEmailWithAttachment(anyString(), anyString(), anyString(), eq("event.ics"), any(byte[].class), anyString());
    }
}
