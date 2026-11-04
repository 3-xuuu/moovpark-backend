package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmSequenceRequests.CreateSequence;
import com.moovpark.moovparkbackend.dto.request.CrmSequenceRequests.EnrollContacts;
import com.moovpark.moovparkbackend.dto.request.CrmSequenceRequests.StepInput;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceKind;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceThreadMode;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.test.context.ActiveProfiles;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

/**
 * Outbox phải dựng thư từ contact MỚI NHẤT sau gate. Khe race: gate thấy email thật, nhưng biến contact cũ (email Zalo
 * giả) còn trong persistence context mà dựng mail sẽ gửi sai địa chỉ.
 */
@SpringBootTest(properties = {
        "app.crm.scope-enabled=true",
        "app.crm.sequence.enabled=true",
        "app.crm.sequence.auto-email-enabled=true",
        "app.crm.mail.guard.enabled=false"
})
@ActiveProfiles("test")
class CrmOutboxSequenceRaceIT extends CrmScopeTestSupport {

    @Autowired CrmSequenceService sequenceService;
    @Autowired CrmTemplateService templateService;
    @Autowired CrmOutboxService outboxService;
    @SpyBean CrmContactService contactServiceSpy;
    @MockBean MailGateway mailGateway;

    private LocalDateTime workNow() {
        LocalDate day = LocalDate.now();
        while (day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY) day = day.plusDays(1);
        return LocalDateTime.of(day, LocalTime.of(10, 0));
    }

    private User admin() {
        return user("Race Admin " + uid(), UserRole.SYSTEM_ADMIN);
    }

    @Test
    @DisplayName("prepare dựng thư bằng contact sau gate: email đổi fake→real trong khe vẫn gửi địa chỉ thật")
    void prepareUsesFreshContactAfterGate() {
        User admin = admin();
        Integer contactId = contact("race-" + uid(), "AQ", null, admin.getId());
        Integer templateId = templateService.create(new com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate(
                "Race " + uid(), CrmTemplateKind.ONE_TO_ONE, "Chào {{contact_name}}", "Nội dung"),
                admin.getId()).id();
        Integer sequenceId = sequenceService.create(new CreateSequence("Race " + uid(), "test", List.of(
                new StepInput("Một", null, 0, CrmSequenceKind.AUTO_EMAIL, templateId, CrmSequenceThreadMode.NEW))),
                admin).sequence().id();
        sequenceService.enroll(sequenceId, new EnrollContacts(List.of(contactId)), admin);
        Long enrollmentId = jdbc.queryForObject("SELECT id FROM crm_sequence_enrollments WHERE contact_id = ?",
                Long.class, contactId);
        LocalDateTime now = workNow();
        jdbc.update("""
                INSERT INTO crm_messages
                    (contact_id, sequence_enrollment_id, template_id, direction, status, from_address, subject,
                     html, text_body, sent_by_user_id, next_attempt_at, created_at)
                VALUES (?, ?, ?, 'OUT', 'QUEUED', 'sales@moovpark.com', 'Chào', '<p>x</p>', 'x', ?, ?, ?)
                """, contactId, enrollmentId, templateId, admin.getId(), Timestamp.valueOf(now), Timestamp.valueOf(now));
        Integer messageId = jdbc.queryForObject("SELECT id FROM crm_messages WHERE sequence_enrollment_id = ?",
                Integer.class, enrollmentId);
        String realEmail = contactServiceSpy.require(contactId).getEmail();
        String fakeEmail = "zalo-" + uid() + "@zalo.invalid";

        // Lần gọi 1 = gate làn; lần 2 = contact cũ mà prepare lỡ nạp; các lần sau = gate/prepare re-fetch.
        CrmContact stale = CrmContact.builder().id(contactId).email(fakeEmail).build();
        AtomicInteger calls = new AtomicInteger();
        doAnswer(inv -> {
            Integer id = inv.getArgument(0);
            if (id.equals(contactId) && calls.getAndIncrement() == 1) return stale;
            return inv.callRealMethod();
        }).when(contactServiceSpy).require(contactId);

        List<MailGateway.OutboundMail> sent = new CopyOnWriteArrayList<>();
        when(mailGateway.send(any())).thenAnswer(inv -> {
            MailGateway.OutboundMail mail = inv.getArgument(0);
            if (("crm-msg-" + messageId).equals(mail.idempotencyKey())) sent.add(mail);
            return new MailGateway.SendResult("re_" + UUID.randomUUID());
        });

        outboxService.processOutboxAt(now);

        assertFalse(sent.isEmpty(), "thư phải được gửi");
        assertEquals(realEmail, sent.get(0).to());
        assertEquals("SENT", jdbc.queryForObject("SELECT status FROM crm_messages WHERE id = ?", String.class, messageId));
    }
}
