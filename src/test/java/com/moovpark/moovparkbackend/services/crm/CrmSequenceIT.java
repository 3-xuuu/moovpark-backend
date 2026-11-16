package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CampaignFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeStage;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage;
import com.moovpark.moovparkbackend.dto.request.CrmSequenceRequests.CreateSequence;
import com.moovpark.moovparkbackend.dto.request.CrmSequenceRequests.EnrollContacts;
import com.moovpark.moovparkbackend.dto.request.CrmSequenceRequests.StepInput;
import com.moovpark.moovparkbackend.dto.request.CrmSequenceRequests.UpdateSequence;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactSummary;
import com.moovpark.moovparkbackend.dto.response.CrmSequenceResponses.EnrollResult;
import com.moovpark.moovparkbackend.dto.response.CrmSequenceResponses.SequenceDetail;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmSequenceEnrollment;
import com.moovpark.moovparkbackend.models.CrmUserSettings;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceChannel;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceCloseReason;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceKind;
import com.moovpark.moovparkbackend.models.enums.CrmSequencePauseReason;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceThreadMode;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmSequenceEnrollmentRepository;
import com.moovpark.moovparkbackend.repositories.CrmUserSettingsRepository;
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
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Chuồi MANUAL (Phase 7a): tạo việc, chờ việc xong, chống trùng, giới hạn một chuỗi/khách, phạm vi quyền và các đường
 * dừng (trả lời, WON/LOST, archive, pause/stop).
 */
@SpringBootTest(properties = {
        "app.crm.scope-enabled=true",
        "app.crm.sequence.enabled=true",
        "app.crm.sequence.auto-email-enabled=true",
        "app.crm.sequence.daily-cap-per-owner=40",
        "app.crm.sequence.respect-campaign-cap=true",
        "app.crm.sequence.delay-ms=86400000",
        "app.crm.sequence.initial-delay-ms=86400000",
        // Cầu dao tắt để dữ liệu của lớp test khác không làm thư tự động bị dời 30 phút.
        "app.crm.mail.guard.enabled=false"
})
@ActiveProfiles("test")
class CrmSequenceIT extends CrmScopeTestSupport {

    private static TimeZone previousZone;

    /** Các mốc LocalDateTime của test là giờ máy chủ; CI chạy UTC nên cố định múi giờ VN như prod. */
    @BeforeAll
    static void useVietnamZone() {
        previousZone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
    }

    @AfterAll
    static void restoreZone() {
        if (previousZone != null) TimeZone.setDefault(previousZone);
    }

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired CrmSequenceService sequenceService;
    @Autowired CrmSequenceRunner runner;
    @Autowired CrmSequenceEnrollmentRepository enrollmentRepository;
    @Autowired CrmGdprService gdprService;
    @Autowired CrmZaloInboundService zaloInboundService;
    @Autowired CrmExportService exportService;
    @Autowired CrmOutboxService outboxService;
    @Autowired CrmTemplateService templateService;
    @Autowired CrmCampaignService campaignService;
    @Autowired CrmWebhookService webhookService;
    @Autowired CrmMessageService messageService;
    @Autowired CrmActivityService activityService;
    @Autowired CrmSequenceQuota sequenceQuota;
    @Autowired CrmUserSettingsRepository settingsRepository;
    @Autowired UnsubscribeTokenService unsubscribeTokens;
    @MockBean MailGateway mailGateway;

    /** Giờ làm việc cố định để runner không phụ thuộc lúc CI chạy (đêm/cuối tuần sẽ dời bước). */
    private LocalDateTime workNow() {
        LocalDate day = LocalDate.now();
        while (day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY) {
            // Keep the quota window at or before actual message creation, including weekend CI runs.
            day = day.minusDays(1);
        }
        return LocalDateTime.of(day, LocalTime.of(10, 0));
    }

    private User admin() {
        return user("Seq Admin " + uid(), UserRole.SYSTEM_ADMIN);
    }

    private SequenceDetail sequence(User actor, int... delays) {
        List<StepInput> steps = new ArrayList<>();
        for (int i = 0; i < delays.length; i++) {
            steps.add(new StepInput("Bước " + (i + 1), i == 0 ? CrmSequenceChannel.CALL : CrmSequenceChannel.ZALO,
                    delays[i]));
        }
        return sequenceService.create(new CreateSequence("Chuỗi " + uid(), "test", steps), actor);
    }

    private Integer oneToOneTemplate(User actor, String subject, String body) {
        return templateService.create(new SaveTemplate("Mẫu tự động " + uid(), CrmTemplateKind.ONE_TO_ONE,
                subject, body), actor.getId()).id();
    }

    private SequenceDetail autoSequence(User actor, Integer templateId, int... delays) {
        List<StepInput> steps = new ArrayList<>();
        for (int i = 0; i < delays.length; i++) {
            steps.add(new StepInput("Tự động " + (i + 1), null, delays[i], CrmSequenceKind.AUTO_EMAIL,
                    templateId, CrmSequenceThreadMode.NEW));
        }
        return sequenceService.create(new CreateSequence("Chuỗi tự động " + uid(), "test", steps), actor);
    }

    private List<Integer> messageIds(Long enrollmentId) {
        return jdbc.queryForList("SELECT id FROM crm_messages WHERE sequence_enrollment_id = ? ORDER BY id",
                Integer.class, enrollmentId);
    }

    private void sendOk() {
        when(mailGateway.send(any())).thenAnswer(inv -> new MailGateway.SendResult("re_" + UUID.randomUUID()));
    }

    private void insertSequenceSends(Integer contactId, Long enrollmentId, Integer sender, LocalDateTime at, int count) {
        jdbc.update("""
                INSERT INTO crm_messages
                    (contact_id, sequence_enrollment_id, direction, status, from_address, subject, html, text_body,
                     sent_by_user_id, sent_at, created_at)
                SELECT ?, ?, 'OUT', 'SENT', 'sales@moovpark.com', 'Đã gửi', '<p>x</p>', 'x', ?, ?, ?
                FROM generate_series(1, ?)
                """, contactId, enrollmentId, sender, Timestamp.valueOf(at), Timestamp.valueOf(at), count);
    }

    private static org.mockito.ArgumentMatcher<MailGateway.OutboundMail> forMessage(Integer id) {
        return mail -> ("crm-msg-" + id).equals(mail.idempotencyKey());
    }

    private Integer newContact(User owner, String country) {
        return contact("seq-" + uid(), country, null, owner.getId());
    }

    private Integer contactWithEmail(String email, User owner) {
        Integer id = contactService.create(new CreateContact(email, "TT " + uid(), "Lan", null,
                "Hà Nội", "VN", "test")).id();
        setOwner(id, owner.getId());
        return id;
    }

    private EnrollResult enroll(Integer sequenceId, Integer contactId, User actor) {
        return sequenceService.enroll(sequenceId, new EnrollContacts(List.of(contactId)), actor);
    }

    private Long enrollmentOf(Integer contactId) {
        return jdbc.queryForObject("SELECT id FROM crm_sequence_enrollments WHERE contact_id = ? "
                + "AND status IN ('ACTIVE', 'PAUSED')", Long.class, contactId);
    }

    private void setDue(Long enrollmentId, LocalDateTime at) {
        jdbc.update("UPDATE crm_sequence_enrollments SET next_run_at = ? WHERE id = ?",
                Timestamp.valueOf(at), enrollmentId);
    }

    private List<Integer> taskIds(Long enrollmentId) {
        return jdbc.queryForList("SELECT id FROM crm_tasks WHERE sequence_enrollment_id = ? ORDER BY id",
                Integer.class, enrollmentId);
    }

    private void markDone(Integer taskId, User by, LocalDateTime at) {
        jdbc.update("UPDATE crm_tasks SET done_at = ?, completed_by_user_id = ?, updated_at = ? WHERE id = ?",
                Timestamp.valueOf(at), by.getId(), Timestamp.valueOf(at), taskId);
    }

    private CrmSequenceEnrollment reload(Long enrollmentId) {
        return enrollmentRepository.findById(enrollmentId).orElseThrow();
    }

    private void runConcurrently(Runnable first, Runnable second) throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            var one = pool.submit(() -> {
                ready.countDown();
                start.await();
                first.run();
                return null;
            });
            var two = pool.submit(() -> {
                ready.countDown();
                start.await();
                second.run();
                return null;
            });
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            one.get(20, TimeUnit.SECONDS);
            two.get(20, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
    }

    private java.util.Set<Integer> contactIds(ContactFilter filter, User viewer, CrmScope scope) {
        return contactService.search(filter, viewer.getId(), scope, 0, 100,
                        CrmContactService.ContactSort.UPDATED, Sort.Direction.DESC)
                .items().stream().map(ContactSummary::id).collect(Collectors.toSet());
    }

    @Test
    @DisplayName("Hai bước MANUAL: tạo việc theo kênh, chờ xong mới sang bước kế, hết bước thì FINISHED")
    void manualStepsCreateTasksThenFinish() {
        User admin = admin();
        SequenceDetail seq = sequence(admin, 0, 0);
        Integer contactId = newContact(admin, "AQ");
        EnrollResult result = enroll(seq.sequence().id(), contactId, admin);
        assertEquals(1, result.enrolled());

        Long enrollmentId = enrollmentOf(contactId);
        LocalDateTime now = workNow();
        setDue(enrollmentId, now.minusMinutes(1));
        runner.runDue(now);

        List<Integer> tasks = taskIds(enrollmentId);
        assertEquals(1, tasks.size());
        assertEquals("SEQUENCE", jdbc.queryForObject("SELECT source FROM crm_tasks WHERE id = ?", String.class, tasks.get(0)));
        assertEquals("CALL", jdbc.queryForObject("SELECT type FROM crm_tasks WHERE id = ?", String.class, tasks.get(0)));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM crm_sequence_step_runs WHERE enrollment_id = ?",
                Integer.class, enrollmentId));
        CrmSequenceEnrollment waiting = reload(enrollmentId);
        assertEquals(CrmSequenceEnrollmentStatus.ACTIVE, waiting.getStatus());
        assertEquals(1, waiting.getCurrentStepNo());

        // Việc còn mở: chạy lại nhiều tick cũng không tạo việc thứ hai và không tự bỏ qua bước đang treo.
        runner.runDue(now.plusSeconds(5));
        runner.runDue(now.plusSeconds(10));
        assertEquals(1, taskIds(enrollmentId).size());

        markDone(tasks.get(0), admin, now);
        setDue(enrollmentId, now.minusMinutes(1));
        runner.runDue(now.plusSeconds(20));
        if (taskIds(enrollmentId).size() < 2) {
            setDue(enrollmentId, now.minusMinutes(1));
            runner.runDue(now.plusSeconds(30));
        }
        List<Integer> both = taskIds(enrollmentId);
        assertEquals(2, both.size());
        assertEquals("ZALO", jdbc.queryForObject("SELECT type FROM crm_tasks WHERE id = ?", String.class, both.get(1)));

        markDone(both.get(1), admin, now.plusSeconds(31));
        for (int i = 0; i < 3 && reload(enrollmentId).getStatus() != CrmSequenceEnrollmentStatus.FINISHED; i++) {
            setDue(enrollmentId, now.minusMinutes(1));
            runner.runDue(now.plusSeconds(40 + i));
        }
        CrmSequenceEnrollment finished = reload(enrollmentId);
        assertEquals(CrmSequenceEnrollmentStatus.FINISHED, finished.getStatus());
        assertEquals(CrmSequenceCloseReason.COMPLETED, finished.getCloseReason());
        assertEquals(2, taskIds(enrollmentId).size());
    }

    @Test
    @DisplayName("Crash/tick lặp: một bước chỉ một run một việc; hai tick song song cũng chỉ một việc")
    void duplicateTicksCreateOneTask() throws Exception {
        User admin = admin();
        SequenceDetail seq = sequence(admin, 0);
        Integer contactId = newContact(admin, "AQ");
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);
        LocalDateTime now = workNow();
        setDue(enrollmentId, now.minusMinutes(1));

        runner.runDue(now);
        runner.runDue(now.plusSeconds(1));
        assertEquals(1, taskIds(enrollmentId).size());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM crm_sequence_step_runs WHERE enrollment_id = ?",
                Integer.class, enrollmentId));

        // Hai tick song song trên một lượt mới: khoá dòng + unique run giữ đúng một việc.
        Integer other = newContact(admin, "AQ");
        enroll(seq.sequence().id(), other, admin);
        Long otherEnrollment = enrollmentOf(other);
        setDue(otherEnrollment, now.minusMinutes(1));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            var one = pool.submit(() -> runner.runDue(now.plusSeconds(2)));
            var two = pool.submit(() -> runner.runDue(now.plusSeconds(2)));
            one.get(20, TimeUnit.SECONDS);
            two.get(20, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, taskIds(otherEnrollment).size());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM crm_sequence_step_runs WHERE enrollment_id = ?",
                Integer.class, otherEnrollment));
    }

    @Test
    @DisplayName("Ngoài giờ làm: runner dời bước sang đầu giờ làm kế tiếp, không tạo việc cuối tuần")
    void runnerDefersOutsideWorkingHours() {
        User admin = admin();
        SequenceDetail seq = sequence(admin, 0);
        Integer contactId = newContact(admin, "AQ");
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);

        LocalDateTime saturdayMorning = LocalDateTime.of(2026, 11, 7, 10, 0);
        setDue(enrollmentId, saturdayMorning.minusMinutes(1));
        runner.runDue(saturdayMorning);

        assertEquals(0, taskIds(enrollmentId).size());
        CrmSequenceEnrollment deferred = reload(enrollmentId);
        assertEquals(CrmSequenceEnrollmentStatus.ACTIVE, deferred.getStatus());
        assertEquals(LocalDateTime.of(2026, 11, 9, 8, 0), deferred.getNextRunAt());
    }

    @Test
    @DisplayName("Mỗi khách tối đa một chuỗi mở; PAUSED vẫn chặn, STOPPED mới cho đăng ký chuỗi khác")
    void oneOpenEnrollmentPerContact() {
        User admin = admin();
        SequenceDetail first = sequence(admin, 0);
        SequenceDetail second = sequence(admin, 0);
        Integer contactId = newContact(admin, "AQ");

        assertEquals(1, sequenceService.enroll(first.sequence().id(),
                new EnrollContacts(List.of(contactId, contactId)), admin).enrolled());
        EnrollResult duplicate = enroll(second.sequence().id(), contactId, admin);
        assertEquals(0, duplicate.enrolled());
        assertEquals("ALREADY_ENROLLED", duplicate.skipped().get(0).reason());

        Long enrollmentId = enrollmentOf(contactId);
        sequenceService.pause(enrollmentId, admin);
        assertEquals(0, enroll(second.sequence().id(), contactId, admin).enrolled());

        sequenceService.stop(enrollmentId, admin);
        assertEquals(1, enroll(second.sequence().id(), contactId, admin).enrolled());
    }

    @Test
    @DisplayName("Đăng ký đúng 100 khách vẫn qua cổng giới hạn; 101 khách bị từ chối trước khi chạm DB")
    void enrollHundredAllowedMoreThanHundredRejected() {
        User admin = admin();
        SequenceDetail seq = sequence(admin, 0);
        List<Integer> hundred = IntStream.rangeClosed(1, 100).map(i -> -i).boxed().toList();
        EnrollResult allowed = sequenceService.enroll(seq.sequence().id(), new EnrollContacts(hundred), admin);
        assertEquals(0, allowed.enrolled());
        assertEquals(100, allowed.skipped().size());

        List<Integer> tooMany = IntStream.rangeClosed(1, 101).map(i -> -i).boxed().toList();
        BusinessException ex = assertThrows(BusinessException.class,
                () -> sequenceService.enroll(seq.sequence().id(), new EnrollContacts(tooMany), admin));
        assertEquals("CRM_SEQUENCE_ENROLL_LIMIT", ex.getErrorCode());
    }

    @Test
    @DisplayName("Scope: sales chỉ enroll khách của mình; giám đốc nước và admin enroll được")
    void salesOnlyEnrollOwnContacts() {
        User admin = admin();
        User repA = user("Rep A " + uid(), UserRole.SYSTEM_SALES);
        User repB = user("Rep B " + uid(), UserRole.SYSTEM_SALES);
        User manager = user("Mgr " + uid(), UserRole.SYSTEM_SALES);
        territory(manager, "AQ", UserRole.SYSTEM_SALES, true);
        SequenceDetail seq = sequence(admin, 0);

        Integer contactA = newContact(repA, "AQ");
        EnrollResult byB = enroll(seq.sequence().id(), contactA, repB);
        assertEquals(0, byB.enrolled());
        assertEquals("NOT_FOUND", byB.skipped().get(0).reason());

        assertEquals(1, enroll(seq.sequence().id(), contactA, repA).enrolled());

        Integer contactManager = newContact(repA, "AQ");
        assertEquals(1, enroll(seq.sequence().id(), contactManager, manager).enrolled());

        Integer contactAdmin = newContact(repA, "AQ");
        assertEquals(1, enroll(seq.sequence().id(), contactAdmin, admin).enrolled());
    }

    @Test
    @DisplayName("Pause/resume/stop cần owner, người đăng ký hoặc admin; sales ngoài phạm vi nhận 404")
    void pauseResumeStopPermission() {
        User admin = admin();
        User repA = user("Rep A " + uid(), UserRole.SYSTEM_SALES);
        User repB = user("Rep B " + uid(), UserRole.SYSTEM_SALES);
        SequenceDetail seq = sequence(admin, 0);
        Integer contactId = newContact(repA, "AQ");
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);

        assertThrows(ResourceNotFoundException.class, () -> sequenceService.pause(enrollmentId, repB));

        assertEquals(CrmSequenceEnrollmentStatus.PAUSED, sequenceService.pause(enrollmentId, repA).status());
        assertEquals(CrmSequencePauseReason.MANUAL, reload(enrollmentId).getPauseReason());
        assertEquals(CrmSequenceEnrollmentStatus.ACTIVE, sequenceService.resume(enrollmentId, repA).status());
        assertEquals(CrmSequenceEnrollmentStatus.STOPPED, sequenceService.stop(enrollmentId, repA).status());
        assertEquals(CrmSequenceCloseReason.MANUAL, reload(enrollmentId).getCloseReason());
    }

    @Test
    @DisplayName("Khách trả lời thật dừng chuỗi; WON/LOST dừng ở runner; thư tự động chỉ pause rồi tự mở")
    void repliesStageAndAutoReply() {
        User admin = admin();
        LocalDateTime now = workNow();

        SequenceDetail seq = sequence(admin, 0);
        Integer replied = newContact(admin, "AQ");
        enroll(seq.sequence().id(), replied, admin);
        sequenceService.onCustomerReply(replied, false, now);
        CrmSequenceEnrollment stopped = reload(enrollmentOfClosed(replied));
        assertEquals(CrmSequenceEnrollmentStatus.STOPPED, stopped.getStatus());
        assertEquals(CrmSequenceCloseReason.REPLIED, stopped.getCloseReason());

        Integer won = newContact(admin, "AQ");
        enroll(seq.sequence().id(), won, admin);
        Long wonEnrollment = enrollmentOf(won);
        jdbc.update("UPDATE crm_contacts SET stage = 'WON' WHERE id = ?", won);
        setDue(wonEnrollment, now.minusMinutes(1));
        runner.runDue(now);
        assertEquals(CrmSequenceEnrollmentStatus.STOPPED, reload(wonEnrollment).getStatus());
        assertEquals(CrmSequenceCloseReason.STAGE_CLOSED, reload(wonEnrollment).getCloseReason());

        Integer lost = newContact(admin, "AQ");
        enroll(seq.sequence().id(), lost, admin);
        Long lostEnrollment = enrollmentOf(lost);
        jdbc.update("UPDATE crm_contacts SET stage = 'LOST' WHERE id = ?", lost);
        setDue(lostEnrollment, now.minusMinutes(1));
        runner.runDue(now.plusSeconds(1));
        assertEquals(CrmSequenceCloseReason.STAGE_CLOSED, reload(lostEnrollment).getCloseReason());

        Integer auto = newContact(admin, "AQ");
        enroll(seq.sequence().id(), auto, admin);
        Long autoEnrollment = enrollmentOf(auto);
        sequenceService.onCustomerReply(auto, true, now);
        CrmSequenceEnrollment paused = reload(autoEnrollment);
        assertEquals(CrmSequenceEnrollmentStatus.PAUSED, paused.getStatus());
        assertEquals(CrmSequencePauseReason.AUTO_REPLY, paused.getPauseReason());
        assertNotNull(paused.getPausedUntil());
        assertTrue(paused.getPausedUntil().isAfter(now));

        jdbc.update("UPDATE crm_sequence_enrollments SET paused_until = ? WHERE id = ?",
                Timestamp.valueOf(now.minusMinutes(1)), autoEnrollment);
        setDue(autoEnrollment, now.minusMinutes(1));
        runner.runDue(now.plusSeconds(2));
        assertEquals(CrmSequenceEnrollmentStatus.ACTIVE, reload(autoEnrollment).getStatus());
    }

    private Long enrollmentOfClosed(Integer contactId) {
        return jdbc.queryForObject("SELECT id FROM crm_sequence_enrollments WHERE contact_id = ?",
                Long.class, contactId);
    }

    @Test
    @DisplayName("Archive dừng mọi lượt đang mở và chặn đăng ký mới")
    void archiveStopsOpenEnrollments() {
        User admin = admin();
        SequenceDetail seq = sequence(admin, 0);
        Integer contactId = newContact(admin, "AQ");
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);

        sequenceService.archive(seq.sequence().id(), admin);
        CrmSequenceEnrollment archived = reload(enrollmentId);
        assertEquals(CrmSequenceEnrollmentStatus.STOPPED, archived.getStatus());
        assertEquals(CrmSequenceCloseReason.ARCHIVED, archived.getCloseReason());

        Integer other = newContact(admin, "AQ");
        BusinessException ex = assertThrows(BusinessException.class,
                () -> enroll(seq.sequence().id(), other, admin));
        assertEquals("CRM_SEQUENCE_ARCHIVED", ex.getErrorCode());
        assertTrue(sequenceService.list(true, null, 0, 100).items().stream()
                .anyMatch(s -> s.id().equals(seq.sequence().id())));
    }

    @Test
    @DisplayName("PUT sai expectedVersion trả 409; đổi bước sau khi có khách đăng ký bị chặn")
    void updateVersionAndStepHistory() {
        User admin = admin();
        SequenceDetail created = sequence(admin, 0);
        Integer id = created.sequence().id();
        int version = created.sequence().version();

        SequenceDetail updated = sequenceService.update(id,
                new UpdateSequence(version, "Tên mới " + uid(), "mô tả", null), admin);
        assertEquals(version + 1, updated.sequence().version());
        ConflictException conflict = assertThrows(ConflictException.class,
                () -> sequenceService.update(id, new UpdateSequence(version, "Lại", null, null), admin));
        assertEquals("CRM_SEQUENCE_CONFLICT", conflict.getErrorCode());

        SequenceDetail stepsUpdated = sequenceService.update(id,
                new UpdateSequence(updated.sequence().version(), "Tên mới " + uid(), null,
                        List.of(new StepInput("Gửi email", CrmSequenceChannel.EMAIL, 2))), admin);
        assertEquals(version + 2, stepsUpdated.sequence().version());
        assertEquals(CrmSequenceChannel.EMAIL, stepsUpdated.steps().get(0).channel());

        Integer contactId = newContact(admin, "AQ");
        enroll(id, contactId, admin);
        BusinessException locked = assertThrows(BusinessException.class, () -> sequenceService.update(id,
                new UpdateSequence(stepsUpdated.sequence().version(), "Đổi bước", null,
                        List.of(new StepInput("Mới", CrmSequenceChannel.EMAIL, 1))), admin));
        assertEquals("CRM_SEQUENCE_HAS_ENROLLMENTS", locked.getErrorCode());
    }

    @Test
    @DisplayName("Stats đếm lượt và việc đã tạo/đã xong")
    void statsCountTasks() {
        User admin = admin();
        SequenceDetail seq = sequence(admin, 0);
        Integer contactId = newContact(admin, "AQ");
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);
        LocalDateTime now = workNow();
        setDue(enrollmentId, now.minusMinutes(1));
        runner.runDue(now);
        List<Integer> tasks = taskIds(enrollmentId);
        markDone(tasks.get(0), admin, now);

        var stats = sequenceService.stats(seq.sequence().id(), 30);
        assertEquals(1, stats.total());
        assertEquals(1, stats.active());
        assertEquals(1, stats.tasksCreated());
        assertEquals(1, stats.tasksDone());
        assertEquals(30, stats.windowDays());
        assertNull(stats.finishRate());

        // Dời mốc đăng ký ra ngoài cửa sổ: total vẫn toàn thời gian, enrolledLastDays = 0 và windowDays nói rõ.
        jdbc.update("UPDATE crm_sequence_enrollments SET created_at = ? WHERE id = ?",
                Timestamp.valueOf(now.minusDays(40)), enrollmentId);
        var outside = sequenceService.stats(seq.sequence().id(), 30);
        assertEquals(1, outside.total());
        assertEquals(0, outside.enrolledLastDays());
        assertEquals(30, outside.windowDays());
    }

    @Test
    @DisplayName("PAUSED vẫn bị đóng khi WON/LOST; unique open được nhả cho chuỗi mới")
    void pausedEnrollmentClosesOnWon() {
        User admin = admin();
        SequenceDetail first = sequence(admin, 0);
        SequenceDetail second = sequence(admin, 0);
        Integer contactId = newContact(admin, "AQ");
        enroll(first.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);
        sequenceService.pause(enrollmentId, admin);

        jdbc.update("UPDATE crm_contacts SET stage = 'WON' WHERE id = ?", contactId);
        runner.runDue(workNow());

        CrmSequenceEnrollment closed = reload(enrollmentId);
        assertEquals(CrmSequenceEnrollmentStatus.STOPPED, closed.getStatus());
        assertEquals(CrmSequenceCloseReason.STAGE_CLOSED, closed.getCloseReason());
        jdbc.update("UPDATE crm_contacts SET stage = 'NEW' WHERE id = ?", contactId);
        assertEquals(1, enroll(second.sequence().id(), contactId, admin).enrolled());
    }

    @Test
    @DisplayName("PAUSED vẫn bị đóng khi khách bị xoá dữ liệu, không giữ unique open")
    void pausedEnrollmentClosesOnErased() {
        User admin = admin();
        SequenceDetail seq = sequence(admin, 0);
        Integer contactId = newContact(admin, "AQ");
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);
        sequenceService.pause(enrollmentId, admin);
        jdbc.update("UPDATE crm_contacts SET erased_at = ? WHERE id = ?", Timestamp.valueOf(workNow()), contactId);

        runner.runDue(workNow());

        CrmSequenceEnrollment closed = reload(enrollmentId);
        assertEquals(CrmSequenceEnrollmentStatus.STOPPED, closed.getStatus());
        assertEquals(CrmSequenceCloseReason.CONTACT_ERASED, closed.getCloseReason());
    }

    @Test
    @DisplayName("Sales pause trong lúc AUTO_REPLY: đổi thành MANUAL, không bị tự mở sau 5 ngày")
    void manualPauseOverridesAutoReply() {
        User admin = admin();
        SequenceDetail seq = sequence(admin, 0);
        Integer contactId = newContact(admin, "AQ");
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);
        LocalDateTime now = workNow();

        sequenceService.onCustomerReply(contactId, true, now);
        assertEquals(CrmSequencePauseReason.AUTO_REPLY, reload(enrollmentId).getPauseReason());
        assertNotNull(reload(enrollmentId).getPausedUntil());

        sequenceService.pause(enrollmentId, admin);
        CrmSequenceEnrollment manual = reload(enrollmentId);
        assertEquals(CrmSequencePauseReason.MANUAL, manual.getPauseReason());
        assertNull(manual.getPausedUntil());

        sequenceService.resumeAutoPaused(now.plusDays(10));
        assertEquals(CrmSequenceEnrollmentStatus.PAUSED, reload(enrollmentId).getStatus());
        assertEquals(CrmSequencePauseReason.MANUAL, reload(enrollmentId).getPauseReason());
    }

    @Test
    @DisplayName("Khách trả lời Zalo cũng dừng chuỗi")
    void zaloReplyStopsSequence() throws Exception {
        User admin = admin();
        SequenceDetail seq = sequence(admin, 0);
        Integer contactId = newContact(admin, "AQ");
        String zaloId = "z" + uid();
        jdbc.update("UPDATE crm_contacts SET zalo_user_id = ? WHERE id = ?", zaloId, contactId);
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);

        String event = "{\"event_name\":\"user_send_text\",\"timestamp\":\""
                + System.currentTimeMillis() + "\",\"sender\":{\"id\":\"" + zaloId
                + "\"},\"message\":{\"msg_id\":\"m-" + uid() + "\",\"text\":\"Chào shop\"}}";
        assertEquals(CrmZaloInboundService.Outcome.APPLIED, zaloInboundService.handle(JSON.readTree(event)));

        CrmSequenceEnrollment stopped = reload(enrollmentId);
        assertEquals(CrmSequenceEnrollmentStatus.STOPPED, stopped.getStatus());
        assertEquals(CrmSequenceCloseReason.REPLIED, stopped.getCloseReason());
    }

    @Test
    @DisplayName("Archive và enroll chạy song song: hoặc enroll trước rồi bị archive dừng, hoặc bị chặn; không có lượt mở sót")
    void archiveEnrollRaceLeavesNoOpenEnrollment() throws Exception {
        User admin = admin();
        SequenceDetail seq = sequence(admin, 0);
        Integer contactId = newContact(admin, "AQ");
        AtomicReference<EnrollResult> enrolled = new AtomicReference<>();
        AtomicReference<RuntimeException> enrollError = new AtomicReference<>();

        runConcurrently(
                () -> {
                    try {
                        enrolled.set(enroll(seq.sequence().id(), contactId, admin));
                    } catch (RuntimeException ex) {
                        enrollError.set(ex);
                    }
                },
                () -> sequenceService.archive(seq.sequence().id(), admin));

        assertEquals(CrmSequenceStatus.ARCHIVED, sequenceService.detail(seq.sequence().id()).sequence().status());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM crm_sequence_enrollments "
                + "WHERE sequence_id = ? AND status IN ('ACTIVE', 'PAUSED')", Integer.class, seq.sequence().id()));
        if (enrollError.get() != null) {
            assertEquals("CRM_SEQUENCE_ARCHIVED", ((BusinessException) enrollError.get()).getErrorCode());
        } else {
            assertEquals(1, enrolled.get().enrolled());
        }
    }

    @Test
    @DisplayName("Hai chuỗi enroll cùng khách song song: ON CONFLICT giữ một lượt, bên thua nhận ALREADY_ENROLLED")
    void uniqueOpenRaceDoesNotRollbackBatch() throws Exception {
        User admin = admin();
        SequenceDetail one = sequence(admin, 0);
        SequenceDetail two = sequence(admin, 0);
        Integer contactId = newContact(admin, "AQ");
        AtomicReference<EnrollResult> first = new AtomicReference<>();
        AtomicReference<EnrollResult> second = new AtomicReference<>();
        AtomicReference<RuntimeException> failure = new AtomicReference<>();

        runConcurrently(
                () -> {
                    try {
                        first.set(enroll(one.sequence().id(), contactId, admin));
                    } catch (RuntimeException ex) {
                        failure.set(ex);
                    }
                },
                () -> {
                    try {
                        second.set(enroll(two.sequence().id(), contactId, admin));
                    } catch (RuntimeException ex) {
                        failure.set(ex);
                    }
                });

        assertNull(failure.get());
        assertEquals(1, first.get().enrolled() + second.get().enrolled());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM crm_sequence_enrollments "
                + "WHERE contact_id = ? AND status IN ('ACTIVE', 'PAUSED')", Integer.class, contactId));
        boolean skipped = first.get().skipped().stream().anyMatch(s -> s.reason().equals("ALREADY_ENROLLED"))
                || second.get().skipped().stream().anyMatch(s -> s.reason().equals("ALREADY_ENROLLED"));
        assertTrue(skipped);
    }

    @Test
    @DisplayName("GDPR erase và huỷ đăng ký đóng chuỗi ngay, không chờ runner")
    void gdprAndUnsubscribeStopSequences() {
        User admin = admin();
        SequenceDetail seq = sequence(admin, 0);

        Integer erasedContact = newContact(admin, "AQ");
        enroll(seq.sequence().id(), erasedContact, admin);
        Long erasedEnrollment = enrollmentOf(erasedContact);
        sequenceService.pause(erasedEnrollment, admin);
        gdprService.erase(erasedContact, "Yêu cầu xoá dữ liệu kiểm thử", admin.getId());
        assertEquals(CrmSequenceCloseReason.CONTACT_ERASED, reload(erasedEnrollment).getCloseReason());

        Integer unsubContact = newContact(admin, "AQ");
        enroll(seq.sequence().id(), unsubContact, admin);
        Long unsubEnrollment = enrollmentOf(unsubContact);
        contactService.unsubscribe(unsubContact);
        assertEquals(CrmSequenceEnrollmentStatus.STOPPED, reload(unsubEnrollment).getStatus());
        assertEquals(CrmSequenceCloseReason.UNSUBSCRIBED, reload(unsubEnrollment).getCloseReason());
    }

    @Test
    @DisplayName("Người cùng trung tâm trả lời: dừng mọi chuỗi mở của account")
    void replyStopsWholeAccount() {
        User admin = admin();
        SequenceDetail seq = sequence(admin, 0);
        Integer first = newContact(admin, "AQ");
        Integer second = newContact(admin, "AQ");
        Integer accountId = jdbc.queryForObject("SELECT account_id FROM crm_contacts WHERE id = ?", Integer.class, first);
        assertNotNull(accountId);
        jdbc.update("UPDATE crm_contacts SET account_id = ? WHERE id = ?", accountId, second);

        enroll(seq.sequence().id(), first, admin);
        enroll(seq.sequence().id(), second, admin);
        Long firstEnrollment = enrollmentOf(first);
        Long secondEnrollment = enrollmentOf(second);

        sequenceService.onCustomerReply(first, false, workNow());

        assertEquals(CrmSequenceCloseReason.REPLIED, reload(firstEnrollment).getCloseReason());
        assertEquals(CrmSequenceCloseReason.REPLIED, reload(secondEnrollment).getCloseReason());
    }


    @Test
    @DisplayName("Không giao việc cho marketing/người đã tắt: fallback hết người hợp lệ thì đóng ERROR, không tạo task")
    void invalidAssigneeClosesWithError() {
        User admin = admin();
        User marketing = user("Mkt " + uid(), UserRole.SYSTEM_MARKETING);
        SequenceDetail seq = sequence(marketing, 0);
        Integer contactId = contact("seq-" + uid(), "AQ", null, null);
        assertEquals(1, enroll(seq.sequence().id(), contactId, admin).enrolled());
        Long enrollmentId = enrollmentOf(contactId);
        LocalDateTime now = workNow();

        // Owner null; enrolledBy (admin) bị tắt; createdBy là marketing nên không được nhận việc.
        jdbc.update("UPDATE users SET is_active = false WHERE id = ?", admin.getId());
        setDue(enrollmentId, now.minusMinutes(1));
        runner.runDue(now);

        assertEquals(CrmSequenceEnrollmentStatus.STOPPED, reload(enrollmentId).getStatus());
        assertEquals(CrmSequenceCloseReason.ERROR, reload(enrollmentId).getCloseReason());
        assertEquals(0, taskIds(enrollmentId).size());
    }


    @Test
    @DisplayName("Filter 'Trong chuỗi': ACTIVE/PAUSED tính, STOPPED không; sequenceId đúng chuỗi; scope vẫn chặn")
    void contactFilterInSequence() {
        User admin = admin();
        User sales = user("Seq filter " + uid(), UserRole.SYSTEM_SALES);
        String group = "seqf-" + uid();
        SequenceDetail first = sequence(admin, 0);
        SequenceDetail second = sequence(admin, 0);

        Integer active = contact(group, "AQ", null, sales.getId());
        Integer paused = contact(group, "AQ", null, admin.getId());
        Integer stopped = contact(group, "AQ", null, admin.getId());
        Integer otherSequence = contact(group, "AQ", null, admin.getId());
        Integer none = contact(group, "AQ", null, admin.getId());

        assertEquals(1, enroll(first.sequence().id(), active, admin).enrolled());
        assertEquals(1, enroll(first.sequence().id(), paused, admin).enrolled());
        sequenceService.pause(enrollmentOf(paused), admin);
        assertEquals(1, enroll(first.sequence().id(), stopped, admin).enrolled());
        sequenceService.stop(enrollmentOf(stopped), admin);
        assertEquals(1, enroll(second.sequence().id(), otherSequence, admin).enrolled());

        ContactFilter anyOpen = new ContactFilter(null, null, null, null, null, null, null, null, null, group,
                null, null, null, true, null);
        ContactFilter thisSequence = new ContactFilter(null, null, null, null, null, null, null, null, null, group,
                null, null, null, null, first.sequence().id());
        ContactFilter noOpen = new ContactFilter(null, null, null, null, null, null, null, null, null, group,
                null, null, null, false, null);

        assertEquals(java.util.Set.of(active, paused, otherSequence),
                contactIds(anyOpen, admin, CrmScope.global(admin.getId())));
        assertEquals(java.util.Set.of(active, paused),
                contactIds(thisSequence, admin, CrmScope.global(admin.getId())));
        assertEquals(java.util.Set.of(stopped, none),
                contactIds(noOpen, admin, CrmScope.global(admin.getId())));
        assertEquals(java.util.Set.of(active, paused, stopped, otherSequence, none),
                contactIds(new ContactFilter(null, null, null, null, null, null, null, null, null, group),
                        admin, CrmScope.global(admin.getId())));

        assertEquals(java.util.Set.of(active), contactIds(anyOpen, sales, guard.scopeOf(sales)));

        // Export CSV phải dùng đúng spec/scope: cùng số dòng với danh sách, không lọt khách ngoài filter.
        String anyOpenCsv = exportService.exportContacts(anyOpen, false, null, admin, CrmScope.global(admin.getId()));
        assertEquals(4, anyOpenCsv.split("\r\n").length, "header + 3 khách đang mở");
        assertFalse(anyOpenCsv.contains("\r\n" + stopped + ","), "khách STOPPED không có trong CSV Trong chuỗi");

        String oneSequenceCsv = exportService.exportContacts(thisSequence, false, null, admin,
                CrmScope.global(admin.getId()));
        assertEquals(3, oneSequenceCsv.split("\r\n").length, "header + active + paused");

        String noOpenCsv = exportService.exportContacts(noOpen, false, null, admin, CrmScope.global(admin.getId()));
        assertEquals(3, noOpenCsv.split("\r\n").length, "header + stopped + chưa vào chuỗi");

        String scopedCsv = exportService.exportContacts(anyOpen, false, null, sales, guard.scopeOf(sales));
        assertEquals(2, scopedCsv.split("\r\n").length, "scope sales chỉ còn khách của mình");
        assertTrue(scopedCsv.contains("\r\n" + active + ","));
        assertFalse(scopedCsv.contains("\r\n" + paused + ","), "không lộ khách ngoài scope");
    }

    // ───────────────────────── Phase 7b: AUTO_EMAIL ─────────────────────────

    @Test
    @DisplayName("AUTO_EMAIL 2 bước: runner xếp thư, outbox gửi, bước kế tính từ lúc gửi, hết bước FINISHED")
    void autoEmailTwoStepsSendsThenFinishes() {
        User admin = admin();
        Integer templateId = oneToOneTemplate(admin, "Chào {{contact_name}}", "Nội dung cho {{center_name}}");
        SequenceDetail seq = autoSequence(admin, templateId, 0, 0);
        Integer contactId = newContact(admin, "AQ");
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);
        LocalDateTime now = workNow();
        setDue(enrollmentId, now.minusMinutes(1));
        sendOk();

        runner.runDue(now);
        List<Integer> first = messageIds(enrollmentId);
        assertEquals(1, first.size());
        assertEquals("QUEUED", jdbc.queryForObject("SELECT status FROM crm_messages WHERE id = ?", String.class,
                first.get(0)));
        assertNotNull(jdbc.queryForObject("SELECT sequence_enrollment_id FROM crm_messages WHERE id = ?",
                Long.class, first.get(0)));
        assertEquals("MESSAGE_QUEUED", jdbc.queryForObject(
                "SELECT status FROM crm_sequence_step_runs WHERE enrollment_id = ?", String.class, enrollmentId));
        String queuedHtml = jdbc.queryForObject("SELECT html FROM crm_messages WHERE id = ?", String.class, first.get(0));
        assertTrue(queuedHtml.contains("unsubscribe?t=3."), "chân thư tự động phải có link huỷ v3");

        outboxService.processOutboxAt(now);
        verify(mailGateway).send(argThat(mail -> ("crm-msg-" + first.get(0)).equals(mail.idempotencyKey())
                && mail.headers().getOrDefault("List-Unsubscribe", "").contains("?t=3.")
                && "List-Unsubscribe=One-Click".equals(mail.headers().get("List-Unsubscribe-Post"))));
        assertEquals("SENT", jdbc.queryForObject("SELECT status FROM crm_messages WHERE id = ?", String.class,
                first.get(0)));
        assertEquals(Timestamp.valueOf(now), jdbc.queryForObject("SELECT sent_at FROM crm_messages WHERE id = ?",
                Timestamp.class, first.get(0)));
        // Không làm mới "lần liên hệ cuối": thư tự động không phải sales vừa nói chuyện với khách.
        assertNull(jdbc.queryForObject("SELECT last_activity_at FROM crm_contacts WHERE id = ?", Timestamp.class,
                contactId));
        boolean systemInTimeline = activityService.timeline(contactId, 0, 50).items().stream()
                .anyMatch(i -> first.get(0).equals(i.messageId()) && i.isSystem());
        assertTrue(systemInTimeline, "thư tự động phải là dòng hệ thống trong timeline");

        runner.runDue(now.plusMinutes(1));
        List<Integer> both = messageIds(enrollmentId);
        assertEquals(2, both.size());
        assertEquals("QUEUED", jdbc.queryForObject("SELECT status FROM crm_messages WHERE id = ?", String.class,
                both.get(1)));
        outboxService.processOutboxAt(now.plusMinutes(2));
        runner.runDue(now.plusMinutes(3));

        CrmSequenceEnrollment finished = reload(enrollmentId);
        assertEquals(CrmSequenceEnrollmentStatus.FINISHED, finished.getStatus());
        assertEquals(CrmSequenceCloseReason.COMPLETED, finished.getCloseReason());
        assertEquals(2, messageIds(enrollmentId).size());
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM crm_sequence_step_runs "
                + "WHERE enrollment_id = ? AND status = 'COMPLETED'", Integer.class, enrollmentId));

        var stats = sequenceService.stats(seq.sequence().id(), 30);
        assertEquals(2, stats.sent());
        assertEquals(2, stats.stepStats().size());
        assertEquals(1, stats.stepStats().get(0).sent());
        assertEquals(1, stats.stepStats().get(1).sent());
        assertEquals(0.0, stats.replyRate());

        Integer repliedId = both.get(0);
        jdbc.update("UPDATE crm_messages SET replied_at = ? WHERE id = ?", Timestamp.valueOf(now), repliedId);
        var afterReply = sequenceService.stats(seq.sequence().id(), 30);
        assertEquals(1, afterReply.replied());
        assertEquals(0.5, afterReply.replyRate());
    }

    @Test
    @DisplayName("AUTO_EMAIL crash/2 tick/2 tick song song: một bước chỉ một thư")
    void autoEmailDuplicateTicksCreateOneMessage() throws Exception {
        User admin = admin();
        Integer templateId = oneToOneTemplate(admin, "Chào {{contact_name}}", "Nội dung");
        SequenceDetail seq = autoSequence(admin, templateId, 0);
        Integer contactId = newContact(admin, "AQ");
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);
        LocalDateTime now = workNow();
        setDue(enrollmentId, now.minusMinutes(1));

        runner.runDue(now);
        runner.runDue(now.plusSeconds(1));
        assertEquals(1, messageIds(enrollmentId).size());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM crm_sequence_step_runs WHERE enrollment_id = ?",
                Integer.class, enrollmentId));

        Integer other = newContact(admin, "AQ");
        enroll(seq.sequence().id(), other, admin);
        Long otherEnrollment = enrollmentOf(other);
        setDue(otherEnrollment, now.minusMinutes(1));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            var one = pool.submit(() -> runner.runDue(now.plusSeconds(2)));
            var two = pool.submit(() -> runner.runDue(now.plusSeconds(2)));
            one.get(20, TimeUnit.SECONDS);
            two.get(20, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, messageIds(otherEnrollment).size());
    }

    @Test
    @DisplayName("AUTO_EMAIL đã đủ 40 thư/sales/ngày: dời sang ngày làm việc kế, không tạo thư thứ 41")
    void autoEmailDailyCapDefersToNextWorkday() {
        User admin = admin();
        Integer templateId = oneToOneTemplate(admin, "Chào {{contact_name}}", "Nội dung");
        SequenceDetail seq = autoSequence(admin, templateId, 0);
        Integer contactId = newContact(admin, "AQ");
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);
        LocalDateTime now = workNow();
        jdbc.update("""
                INSERT INTO crm_messages
                    (contact_id, sequence_enrollment_id, direction, status, from_address, subject, html, text_body,
                     sent_by_user_id, sent_at, created_at)
                SELECT ?, ?, 'OUT', 'SENT', 'sales@moovpark.com', 'Đã gửi', '<p>x</p>', 'x', ?, ?, ?
                FROM generate_series(1, 40)
                """, contactId, enrollmentId, admin.getId(), Timestamp.valueOf(now), Timestamp.valueOf(now));
        setDue(enrollmentId, now.minusMinutes(1));

        runner.runDue(now);

        assertEquals(40, messageIds(enrollmentId).size());
        CrmSequenceEnrollment deferred = reload(enrollmentId);
        assertEquals(CrmSequenceEnrollmentStatus.ACTIVE, deferred.getStatus());
        assertTrue(deferred.getNextRunAt().isAfter(now.plusHours(8)),
                "hạn mức ngày phải dời sang ngày làm việc kế: " + deferred.getNextRunAt());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM crm_sequence_step_runs WHERE enrollment_id = ?",
                Integer.class, enrollmentId));

        // Outbox cũng phải tôn trọng trần: một thư đã QUEUED không được gửi khi sales đã gửi đủ 40 hôm nay.
        jdbc.update("""
                INSERT INTO crm_messages
                    (contact_id, sequence_enrollment_id, template_id, direction, status, from_address, subject,
                     html, text_body, sent_by_user_id, next_attempt_at, created_at)
                VALUES (?, ?, ?, 'OUT', 'QUEUED', 'sales@moovpark.com', 'Chờ', '<p>x</p>', 'x', ?, ?, ?)
                """, contactId, enrollmentId, templateId, admin.getId(), Timestamp.valueOf(now.plusMinutes(1)),
                Timestamp.valueOf(now.plusMinutes(1)));
        Integer queuedId = jdbc.queryForObject("SELECT id FROM crm_messages WHERE sequence_enrollment_id = ? "
                + "AND status = 'QUEUED'", Integer.class, enrollmentId);
        sendOk();
        outboxService.processOutboxAt(now.plusMinutes(1));
        assertEquals("QUEUED", jdbc.queryForObject("SELECT status FROM crm_messages WHERE id = ?", String.class,
                queuedId));
        assertTrue(jdbc.queryForObject("SELECT next_attempt_at FROM crm_messages WHERE id = ?", Timestamp.class,
                queuedId).toLocalDateTime().isAfter(now.plusHours(8)));
        verify(mailGateway, never()).send(argThat(forMessage(queuedId)));
    }

    @Test
    @DisplayName("AUTO_EMAIL ngoài giờ làm: dời sang đầu giờ làm kế tiếp, không tạo thư")
    void autoEmailOutsideWorkingHoursDefers() {
        User admin = admin();
        Integer templateId = oneToOneTemplate(admin, "Chào {{contact_name}}", "Nội dung");
        SequenceDetail seq = autoSequence(admin, templateId, 0);
        Integer contactId = newContact(admin, "AQ");
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);

        LocalDateTime saturdayMorning = LocalDateTime.of(2026, 11, 7, 10, 0);
        setDue(enrollmentId, saturdayMorning.minusMinutes(1));
        runner.runDue(saturdayMorning);

        assertEquals(0, messageIds(enrollmentId).size());
        assertEquals(LocalDateTime.of(2026, 11, 9, 8, 0), reload(enrollmentId).getNextRunAt());
    }

    @Test
    @DisplayName("Khách trả lời trước khi outbox gửi: thư tự động bị veto, chuỗi REPLIED")
    void autoEmailReplyVetoesQueuedMessage() {
        User admin = admin();
        Integer templateId = oneToOneTemplate(admin, "Chào {{contact_name}}", "Nội dung");
        SequenceDetail seq = autoSequence(admin, templateId, 0);
        Integer contactId = newContact(admin, "AQ");
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);
        LocalDateTime now = workNow();
        setDue(enrollmentId, now.minusMinutes(1));
        runner.runDue(now);
        Integer messageId = messageIds(enrollmentId).get(0);
        sendOk();

        sequenceService.onCustomerReply(contactId, false, now.plusSeconds(1));
        outboxService.processOutboxAt(now.plusSeconds(2));

        CrmSequenceEnrollment stopped = reload(enrollmentId);
        assertEquals(CrmSequenceEnrollmentStatus.STOPPED, stopped.getStatus());
        assertEquals(CrmSequenceCloseReason.REPLIED, stopped.getCloseReason());
        assertEquals("FAILED", jdbc.queryForObject("SELECT status FROM crm_messages WHERE id = ?", String.class,
                messageId));
        assertEquals("SEQUENCE_STOPPED", jdbc.queryForObject("SELECT failure_code FROM crm_messages WHERE id = ?",
                String.class, messageId));
        verify(mailGateway, never()).send(argThat(forMessage(messageId)));
    }

    @Test
    @DisplayName("Bounce vĩnh viễn và complaint dừng chuỗi qua webhook, kể cả thư tự động đã gửi")
    void bounceAndComplaintStopSequence() {
        User admin = admin();
        Integer templateId = oneToOneTemplate(admin, "Chào {{contact_name}}", "Nội dung");
        SequenceDetail seq = autoSequence(admin, templateId, 0);
        Integer bouncedContact = newContact(admin, "AQ");
        Integer complainedContact = newContact(admin, "AQ");
        enroll(seq.sequence().id(), bouncedContact, admin);
        enroll(seq.sequence().id(), complainedContact, admin);
        Long bouncedEnrollment = enrollmentOf(bouncedContact);
        Long complainedEnrollment = enrollmentOf(complainedContact);
        LocalDateTime now = workNow();
        setDue(bouncedEnrollment, now.minusMinutes(1));
        setDue(complainedEnrollment, now.minusMinutes(1));
        sendOk();
        runner.runDue(now);
        outboxService.processOutboxAt(now);

        String bouncedProvider = jdbc.queryForObject("SELECT provider_id FROM crm_messages WHERE sequence_enrollment_id = ?",
                String.class, bouncedEnrollment);
        String complainedProvider = jdbc.queryForObject("SELECT provider_id FROM crm_messages WHERE sequence_enrollment_id = ?",
                String.class, complainedEnrollment);
        webhookService.handle("msg_" + uid(), "{\"type\":\"email.bounced\",\"created_at\":\"2026-11-04T05:00:00Z\","
                + "\"data\":{\"email_id\":\"" + bouncedProvider + "\",\"bounce\":{\"type\":\"permanent\","
                + "\"message\":\"mailbox not found\"}}}");
        webhookService.handle("msg_" + uid(), "{\"type\":\"email.complained\",\"created_at\":\"2026-11-04T05:01:00Z\","
                + "\"data\":{\"email_id\":\"" + complainedProvider + "\"}}");

        assertEquals(CrmSequenceCloseReason.BOUNCED, reload(bouncedEnrollment).getCloseReason());
        assertEquals(CrmSequenceCloseReason.COMPLAINED, reload(complainedEnrollment).getCloseReason());
        assertEquals(CrmSequenceEnrollmentStatus.STOPPED, reload(bouncedEnrollment).getStatus());
        assertEquals(CrmSequenceEnrollmentStatus.STOPPED, reload(complainedEnrollment).getStatus());
    }

    @Test
    @DisplayName("Mẫu bị lưu trữ: trước khi xếp thư thì PAUSED TEMPLATE_ARCHIVED; sau khi xếp thì outbox veto rồi pause")
    void autoEmailTemplateArchivePauses() {
        User admin = admin();
        Integer templateId = oneToOneTemplate(admin, "Chào {{contact_name}}", "Nội dung");
        SequenceDetail seq = autoSequence(admin, templateId, 0);
        Integer contactId = newContact(admin, "AQ");
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);
        LocalDateTime now = workNow();
        setDue(enrollmentId, now.minusMinutes(1));
        templateService.archive(templateId);

        runner.runDue(now);
        assertEquals(0, messageIds(enrollmentId).size());
        CrmSequenceEnrollment paused = reload(enrollmentId);
        assertEquals(CrmSequenceEnrollmentStatus.PAUSED, paused.getStatus());
        assertEquals(CrmSequencePauseReason.TEMPLATE_ARCHIVED, paused.getPauseReason());

        // Nhánh sau khi thư đã xếp hàng: outbox thấy mẫu archived, đóng thư; runner lần sau pause lượt.
        User secondAdmin = admin();
        Integer secondTemplate = oneToOneTemplate(secondAdmin, "Chào {{contact_name}}", "Nội dung");
        SequenceDetail secondSeq = autoSequence(secondAdmin, secondTemplate, 0);
        Integer secondContact = newContact(secondAdmin, "AQ");
        enroll(secondSeq.sequence().id(), secondContact, secondAdmin);
        Long secondEnrollment = enrollmentOf(secondContact);
        setDue(secondEnrollment, now.minusMinutes(1));
        sendOk();
        runner.runDue(now.plusSeconds(1));
        Integer messageId = messageIds(secondEnrollment).get(0);
        templateService.archive(secondTemplate);
        outboxService.processOutboxAt(now.plusSeconds(2));

        assertEquals("FAILED", jdbc.queryForObject("SELECT status FROM crm_messages WHERE id = ?", String.class,
                messageId));
        assertEquals("TEMPLATE_ARCHIVED", jdbc.queryForObject("SELECT failure_code FROM crm_messages WHERE id = ?",
                String.class, messageId));
        verify(mailGateway, never()).send(argThat(forMessage(messageId)));
        runner.runDue(now.plusMinutes(2));
        CrmSequenceEnrollment secondPaused = reload(secondEnrollment);
        assertEquals(CrmSequenceEnrollmentStatus.PAUSED, secondPaused.getStatus());
        assertEquals(CrmSequencePauseReason.TEMPLATE_ARCHIVED, secondPaused.getPauseReason());
        assertEquals(0, secondPaused.getCurrentStepNo(), "trả con trỏ để resume chạy lại đúng bước");
    }

    @Test
    @DisplayName("Khách thiếu biến của mẫu: PAUSED MISSING_VARIABLES, không gửi thư có chỗ trống")
    void autoEmailMissingVariablesPauses() {
        User admin = admin();
        Integer templateId = oneToOneTemplate(admin, "Chào {{contact_name}}", "Nội dung");
        SequenceDetail seq = autoSequence(admin, templateId, 0);
        Integer contactId = newContact(admin, "AQ");
        jdbc.update("UPDATE crm_contacts SET contact_name = NULL WHERE id = ?", contactId);
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);
        LocalDateTime now = workNow();
        setDue(enrollmentId, now.minusMinutes(1));

        runner.runDue(now);

        assertEquals(0, messageIds(enrollmentId).size());
        CrmSequenceEnrollment paused = reload(enrollmentId);
        assertEquals(CrmSequenceEnrollmentStatus.PAUSED, paused.getStatus());
        assertEquals(CrmSequencePauseReason.MISSING_VARIABLES, paused.getPauseReason());
    }

    @Test
    @DisplayName("Khách vừa nhận chiến dịch trong 7 ngày: runner dời bước tự động; campaign cũng loại khách vừa nhận thư chuỗi")
    void campaignAndSequenceRespectSevenDayCap() {
        User admin = admin();
        String campaignGroup = "seqcap-cd-" + uid();
        String sequenceGroup = "seqcap-sq-" + uid();
        Integer contactId = contact(campaignGroup, "AQ", null, admin.getId());
        Integer templateId = oneToOneTemplate(admin, "Chào {{contact_name}}", "Nội dung");
        SequenceDetail seq = autoSequence(admin, templateId, 0);
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);
        LocalDateTime now = workNow();

        Integer campaignTemplate = templateService.create(new SaveTemplate("CD " + uid(), CrmTemplateKind.CAMPAIGN,
                "Bản tin " + uid(), "Xin chào {{contact_name}}"), admin.getId()).id();
        CampaignFilter campaignFilter = new CampaignFilter(null, null, null, null, null, campaignGroup, null);
        campaignService.create(new CreateCampaign("Đợt " + uid(), campaignTemplate, campaignFilter, 1), admin.getId(),
                CrmScope.global(admin.getId()));

        setDue(enrollmentId, now.minusMinutes(1));
        runner.runDue(now);
        assertEquals(0, messageIds(enrollmentId).size());
        assertTrue(reload(enrollmentId).getNextRunAt().isAfter(now.plusDays(6)));

        // Chiều ngược: khách vừa nhận thư chuỗi hôm nay bị campaign audience loại khỏi nhóm của mình.
        Integer sequenceContact = contact(sequenceGroup, "AQ", null, admin.getId());
        enroll(seq.sequence().id(), sequenceContact, admin);
        Long sequenceEnrollment = enrollmentOf(sequenceContact);
        jdbc.update("""
                INSERT INTO crm_messages
                    (contact_id, sequence_enrollment_id, direction, status, from_address, subject, html, text_body,
                     sent_by_user_id, sent_at, created_at)
                VALUES (?, ?, 'OUT', 'SENT', 'sales@moovpark.com', 'Tự động', '<p>x</p>', 'x', ?, ?, ?)
                """, sequenceContact, sequenceEnrollment, admin.getId(), Timestamp.valueOf(now), Timestamp.valueOf(now));
        CampaignFilter sequenceFilter = new CampaignFilter(null, null, null, null, null, sequenceGroup, null);
        var preview = campaignService.preview(new PreviewCampaign(campaignTemplate, sequenceFilter));
        assertEquals(1, preview.frequencyCapped());
        assertEquals(0, preview.eligible());
    }

    @Test
    @DisplayName("ACTIVE hẹn ngày xa vẫn đóng ngay khi WON/LOST; erased/unsub được sweep dù next_run_at tương lai")
    void futureActiveEnrollmentClosesOnStaleState() {
        User admin = admin();
        SequenceDetail first = sequence(admin, 0);
        SequenceDetail second = sequence(admin, 0);
        LocalDateTime future = workNow().plusDays(10);

        Integer wonContact = newContact(admin, "AQ");
        enroll(first.sequence().id(), wonContact, admin);
        Long wonEnrollment = enrollmentOf(wonContact);
        setDue(wonEnrollment, future);
        contactService.changeStage(wonContact, new ChangeStage(CrmStage.WON, null, null), admin.getId());
        assertEquals(CrmSequenceCloseReason.STAGE_CLOSED, reload(wonEnrollment).getCloseReason());
        assertEquals(CrmSequenceEnrollmentStatus.STOPPED, reload(wonEnrollment).getStatus());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM crm_sequence_enrollments WHERE contact_id = ? "
                + "AND status IN ('ACTIVE', 'PAUSED')", Integer.class, wonContact), "unique open phải được nhả");
        // Mở lại khách rồi đăng ký chuỗi mới: unique không còn giữ lượt cũ.
        contactService.changeStage(wonContact, new ChangeStage(CrmStage.NEW, null, null), admin.getId());
        assertEquals(1, enroll(second.sequence().id(), wonContact, admin).enrolled());

        Integer lostContact = newContact(admin, "AQ");
        enroll(first.sequence().id(), lostContact, admin);
        Long lostEnrollment = enrollmentOf(lostContact);
        setDue(lostEnrollment, future);
        contactService.changeStage(lostContact, new ChangeStage(CrmStage.LOST, "Giá cao", null), admin.getId());
        assertEquals(CrmSequenceCloseReason.STAGE_CLOSED, reload(lostEnrollment).getCloseReason());

        Integer erasedContact = newContact(admin, "AQ");
        enroll(first.sequence().id(), erasedContact, admin);
        Long erasedEnrollment = enrollmentOf(erasedContact);
        setDue(erasedEnrollment, future);
        jdbc.update("UPDATE crm_contacts SET erased_at = ? WHERE id = ?", Timestamp.valueOf(workNow()), erasedContact);
        runner.runDue(workNow());
        assertEquals(CrmSequenceCloseReason.CONTACT_ERASED, reload(erasedEnrollment).getCloseReason());

        Integer unsubContact = newContact(admin, "AQ");
        enroll(first.sequence().id(), unsubContact, admin);
        Long unsubEnrollment = enrollmentOf(unsubContact);
        setDue(unsubEnrollment, future);
        jdbc.update("UPDATE crm_contacts SET unsubscribed_at = ? WHERE id = ?", Timestamp.valueOf(workNow()),
                unsubContact);
        runner.runDue(workNow());
        assertEquals(CrmSequenceCloseReason.UNSUBSCRIBED, reload(unsubEnrollment).getCloseReason());
    }

    @Test
    @DisplayName("Email giả Zalo/null bị chặn ở enqueue và runner: PAUSED NO_EMAIL, không tạo thư")
    void autoEmailFakeZaloEmailPauses() {
        User admin = admin();
        Integer templateId = oneToOneTemplate(admin, "Chào {{contact_name}}", "Nội dung");
        SequenceDetail seq = autoSequence(admin, templateId, 0);
        Integer contactId = contactWithEmail("zalo-" + uid() + "@zalo.invalid", admin);
        assertEquals("GRANTED", jdbc.queryForObject("SELECT marketing_consent FROM crm_contacts WHERE id = ?",
                String.class, contactId));
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);
        LocalDateTime now = workNow();
        setDue(enrollmentId, now.minusMinutes(1));

        BusinessException direct = assertThrows(BusinessException.class, () -> messageService.enqueueSequence(
                new CrmMessageService.SequenceDraft(contactId, enrollmentId, templateId,
                        CrmSequenceThreadMode.NEW, admin.getId())));
        assertEquals("CRM_CONTACT_NO_EMAIL", direct.getErrorCode());
        assertFalse(CrmMessageService.hasDeliverableEmail(CrmContact.builder().email(null).build()));

        runner.runDue(now);
        assertEquals(0, messageIds(enrollmentId).size());
        CrmSequenceEnrollment paused = reload(enrollmentId);
        assertEquals(CrmSequenceEnrollmentStatus.PAUSED, paused.getStatus());
        assertEquals(CrmSequencePauseReason.NO_EMAIL, paused.getPauseReason());
    }

    @Test
    @DisplayName("Hạn mức ngày tính theo múi giờ sales, không theo nước khách")
    void quotaUsesOwnerTimezone() {
        User admin = admin();
        Integer templateId = oneToOneTemplate(admin, "Chào {{contact_name}}", "Nội dung");
        SequenceDetail seq = autoSequence(admin, templateId, 0);
        Integer contactId = newContact(admin, "AQ");
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);
        settingsRepository.save(CrmUserSettings.builder().userId(admin.getId()).zone("Pacific/Kiritimati")
                .updatedAt(workNow()).build());
        LocalDateTime now = workNow().withHour(20);

        // 12:00 giờ máy chủ: cùng ngày theo lịch VN của khách, nhưng đã sang ngày hôm sau theo Kiritimati (UTC+14).
        insertSequenceSends(contactId, enrollmentId, admin.getId(), now.minusHours(8), 40);
        assertEquals(0, sequenceQuota.countToday(admin.getId(), now));
        insertSequenceSends(contactId, enrollmentId, admin.getId(), now.minusHours(1), 1);
        assertEquals(1, sequenceQuota.countToday(admin.getId(), now));
    }

    @Test
    @DisplayName("Bước REPLY nối In-Reply-To/References vào thư đi gần nhất của luồng")
    void autoEmailReplyThreadsToLatestMessage() {
        User admin = admin();
        Integer templateId = oneToOneTemplate(admin, "Chào {{contact_name}}", "Nội dung");
        SequenceDetail seq = sequenceService.create(new CreateSequence("Chuỗi thread " + uid(), "test", List.of(
                new StepInput("Một", null, 0, CrmSequenceKind.AUTO_EMAIL, templateId, CrmSequenceThreadMode.NEW),
                new StepInput("Hai", null, 0, CrmSequenceKind.AUTO_EMAIL, templateId, CrmSequenceThreadMode.REPLY))),
                admin);
        Integer contactId = newContact(admin, "AQ");
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);
        LocalDateTime now = workNow();
        setDue(enrollmentId, now.minusMinutes(1));
        sendOk();

        runner.runDue(now);
        Integer first = messageIds(enrollmentId).get(0);
        jdbc.update("UPDATE crm_messages SET message_id = ? WHERE id = ?", "<thread-" + uid() + "@test>", first);
        String firstHeader = jdbc.queryForObject("SELECT message_id FROM crm_messages WHERE id = ?", String.class,
                first);
        outboxService.processOutboxAt(now);
        runner.runDue(now.plusMinutes(1));

        Integer second = messageIds(enrollmentId).get(1);
        assertEquals(firstHeader, jdbc.queryForObject("SELECT in_reply_to FROM crm_messages WHERE id = ?",
                String.class, second));
        assertTrue(jdbc.queryForObject("SELECT subject FROM crm_messages WHERE id = ?", String.class, second)
                .startsWith("Re: "));
        assertTrue(jdbc.queryForObject("SELECT references_header FROM crm_messages WHERE id = ?", String.class, second)
                .contains(firstHeader));
    }

    @Test
    @DisplayName("Outbox giữ thứ tự làn: 1-1 trước chuỗi, chuỗi trước chiến dịch")
    void outboxLaneOrderIsPriorityThenSequenceThenCampaign() {
        User admin = admin();
        LocalDateTime now = workNow();
        List<String> order = new CopyOnWriteArrayList<>();
        when(mailGateway.send(any())).thenAnswer(inv -> {
            MailGateway.OutboundMail mail = inv.getArgument(0);
            order.add(mail.idempotencyKey());
            return new MailGateway.SendResult("re_" + UUID.randomUUID());
        });

        Integer oneContact = newContact(admin, "AQ");
        Integer oneMessage = messageService.queueOneToOne(oneContact, new SendMessage(null, "1-1", "Nội dung"),
                admin.getId()).messageId();
        jdbc.update("UPDATE crm_messages SET next_attempt_at = ? WHERE id = ?", Timestamp.valueOf(now), oneMessage);

        Integer templateId = oneToOneTemplate(admin, "Chào {{contact_name}}", "Nội dung");
        SequenceDetail seq = autoSequence(admin, templateId, 0);
        Integer sequenceContact = newContact(admin, "AQ");
        enroll(seq.sequence().id(), sequenceContact, admin);
        Long enrollmentId = enrollmentOf(sequenceContact);
        setDue(enrollmentId, now.minusMinutes(1));
        runner.runDue(now);
        Integer sequenceMessage = messageIds(enrollmentId).get(0);

        String group = "lane-" + uid();
        Integer campaignContact = contact(group, "AQ", null, admin.getId());
        Integer campaignTemplate = templateService.create(new SaveTemplate("Lane " + uid(), CrmTemplateKind.CAMPAIGN,
                "Bản tin " + uid(), "Xin chào {{contact_name}}"), admin.getId()).id();
        CampaignFilter filter = new CampaignFilter(null, null, null, null, null, group, null);
        var campaign = campaignService.create(new CreateCampaign("Lane " + uid(), campaignTemplate, filter, 1),
                admin.getId(), CrmScope.global(admin.getId()));
        Integer campaignMessage = jdbc.queryForObject("SELECT id FROM crm_messages WHERE campaign_id = ?",
                Integer.class, campaign.id());

        outboxService.processOutboxAt(now.plusSeconds(5));

        int one = order.indexOf("crm-msg-" + oneMessage);
        int sequence = order.indexOf("crm-msg-" + sequenceMessage);
        int campaignIndex = order.indexOf("crm-msg-" + campaignMessage);
        assertTrue(one >= 0 && sequence >= 0 && campaignIndex >= 0, "cả ba làn phải được gửi: " + order);
        assertTrue(one < sequence, "1-1 phải trước chuỗi: " + order);
        assertTrue(sequence < campaignIndex, "chuỗi phải trước chiến dịch: " + order);
    }

    @Test
    @DisplayName("Hai runner song song ở ranh giới hạn mức: chỉ một thư thứ 40 được xếp, không vượt trần")
    void quotaRaceAtBoundaryQueuesOnlyOne() throws Exception {
        User admin = admin();
        Integer templateId = oneToOneTemplate(admin, "Chào {{contact_name}}", "Nội dung");
        SequenceDetail seq = autoSequence(admin, templateId, 0);
        Integer firstContact = newContact(admin, "AQ");
        Integer secondContact = newContact(admin, "AQ");
        enroll(seq.sequence().id(), firstContact, admin);
        enroll(seq.sequence().id(), secondContact, admin);
        Long firstEnrollment = enrollmentOf(firstContact);
        Long secondEnrollment = enrollmentOf(secondContact);
        LocalDateTime now = workNow();
        insertSequenceSends(firstContact, firstEnrollment, admin.getId(), now, 39);
        setDue(firstEnrollment, now.minusMinutes(1));
        setDue(secondEnrollment, now.minusMinutes(1));

        runConcurrently(() -> runner.runDue(now), () -> runner.runDue(now));

        int total = jdbc.queryForObject("SELECT count(*) FROM crm_messages WHERE sequence_enrollment_id IN (?, ?)",
                Integer.class, firstEnrollment, secondEnrollment);
        assertEquals(40, total, "39 thư cũ + đúng một thư mới");
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM crm_sequence_step_runs "
                + "WHERE enrollment_id IN (?, ?)", Integer.class, firstEnrollment, secondEnrollment));
    }

    @Test
    @DisplayName("Token huỷ v3 mang đúng lượt chuỗi; bấm huỷ dừng chuỗi và ghi số liệu vào thư gần nhất")
    void sequenceUnsubscribeTokenStopsEnrollment() {
        User admin = admin();
        Integer templateId = oneToOneTemplate(admin, "Chào {{contact_name}}", "Nội dung");
        SequenceDetail seq = autoSequence(admin, templateId, 0);
        Integer contactId = newContact(admin, "AQ");
        enroll(seq.sequence().id(), contactId, admin);
        Long enrollmentId = enrollmentOf(contactId);
        LocalDateTime now = workNow();
        setDue(enrollmentId, now.minusMinutes(1));
        sendOk();
        runner.runDue(now);
        Integer messageId = messageIds(enrollmentId).get(0);
        outboxService.processOutboxAt(now);

        String token = unsubscribeTokens.signSequence(contactId, enrollmentId);
        var parsed = unsubscribeTokens.parse(token).orElseThrow();
        assertEquals(contactId, parsed.contactId());
        assertEquals(enrollmentId, parsed.sequenceEnrollmentId());
        assertNull(parsed.campaignId());

        contactService.unsubscribe(parsed.contactId(), parsed.campaignId(), parsed.sequenceEnrollmentId());

        CrmSequenceEnrollment stopped = reload(enrollmentId);
        assertEquals(CrmSequenceEnrollmentStatus.STOPPED, stopped.getStatus());
        assertEquals(CrmSequenceCloseReason.UNSUBSCRIBED, stopped.getCloseReason());
        assertNotNull(jdbc.queryForObject("SELECT unsubscribed_at FROM crm_messages WHERE id = ?", Timestamp.class,
                messageId));
    }

}
