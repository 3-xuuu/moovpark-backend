package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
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
import com.moovpark.moovparkbackend.models.CrmSequenceEnrollment;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceChannel;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceCloseReason;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSequencePauseReason;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmSequenceEnrollmentRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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

/**
 * Chuồi MANUAL (Phase 7a): tạo việc, chờ việc xong, chống trùng, giới hạn một chuỗi/khách, phạm vi quyền và các đường
 * dừng (trả lời, WON/LOST, archive, pause/stop).
 */
@SpringBootTest(properties = {
        "app.crm.scope-enabled=true",
        "app.crm.sequence.enabled=true",
        "app.crm.sequence.delay-ms=86400000",
        "app.crm.sequence.initial-delay-ms=86400000"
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

    /** Giờ làm việc cố định để runner không phụ thuộc lúc CI chạy (đêm/cuối tuần sẽ dời bước). */
    private LocalDateTime workNow() {
        LocalDate day = LocalDate.now();
        while (day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY) {
            day = day.plusDays(1);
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

    private Integer newContact(User owner, String country) {
        return contact("seq-" + uid(), country, null, owner.getId());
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

}
