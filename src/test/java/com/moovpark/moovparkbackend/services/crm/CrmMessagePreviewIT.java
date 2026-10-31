package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** Q.5: xem trước thư 1-1 với dữ liệu của khách, gửi thử tới chính người bấm, giới hạn mỗi ngày. */
@SpringBootTest
@ActiveProfiles("test")
class CrmMessagePreviewIT {

    @Autowired CrmContactService contactService;
    @Autowired CrmTemplateService templateService;
    @Autowired CrmMessageService messageService;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired UserRepository userRepository;

    @MockBean MailGateway mailGateway;

    private static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private User sales(String fullName) {
        String email = "pv-" + uid() + "@test.local";
        return userRepository.save(User.builder().username(email).email(email).password("{noop}x").fullName(fullName)
                .isActive(true).roles(Set.of(UserRole.SYSTEM_SALES)).build());
    }

    private Integer contact() {
        return contactService.create(new CreateContact("pv-" + uid() + "@example.com", "Sao Mai", "Lan", null, "HN", "VN", "test")).id();
    }

    private Integer template(String subject, String body) {
        return templateService.create(new SaveTemplate("pv " + uid(), CrmTemplateKind.ONE_TO_ONE, subject, body), 1).id();
    }

    @Test
    void previewFillsVariablesFromContactAndSenderWithoutWritingAnything() {
        User rep = sales("Minh Trần");
        Integer contactId = contact();
        Integer templateId = template("Chào {{contact_name}}", "Từ {{sender_name}} tới {{center_name}}");
        long before = messageRepository.count();

        var out = messageService.preview(contactId, new SendMessage(templateId, null, null), rep.getId());

        assertEquals("Chào Lan", out.subject());
        assertTrue(out.html().contains("Từ Minh Trần tới Sao Mai"));
        assertEquals(List.of(), out.missing());
        assertEquals(before, messageRepository.count(), "xem trước không tạo dòng thư");
        verify(mailGateway, never()).send(any());
    }

    @Test
    void previewReportsMissingVariablesWithoutFallback() {
        User rep = sales("Minh");
        Integer contactId = contact();
        Integer templateId = template("s", "Người phụ trách {{owner_name}}, tỉnh {{province|chưa rõ}}");

        var out = messageService.preview(contactId, new SendMessage(templateId, null, null), rep.getId());

        assertEquals(List.of("owner_name"), out.missing(), "khách chưa có người phụ trách, còn biến có dự phòng thì không tính");
    }

    @Test
    void testSendGoesToActorOnlyWithTestPrefixAndCreatesNoMessageRow() {
        User rep = sales("Minh");
        Integer contactId = contact();
        Integer templateId = template("Chào {{contact_name}}", "Nội dung");
        long before = messageRepository.count();

        var result = messageService.sendTest(contactId, new SendMessage(templateId, null, null), rep.getId(), rep.getEmail());

        ArgumentCaptor<MailGateway.OutboundMail> sent = ArgumentCaptor.forClass(MailGateway.OutboundMail.class);
        verify(mailGateway).send(sent.capture());
        assertEquals(rep.getEmail(), sent.getValue().to(), "chỉ gửi tới người bấm, không bao giờ tới khách");
        assertEquals("[TEST] Chào Lan", sent.getValue().subject());
        assertFalse(sent.getValue().to().contains("example.com"));
        assertEquals(before, messageRepository.count(), "gửi thử không tạo dòng thư, không vào dòng thời gian của khách");
        assertFalse(result.realMail(), "provider mặc định ở test là log: chưa gửi thật");
    }

    @Test
    void testSendIsLimitedPerPersonPerDay() {
        User rep = sales("Minh");
        Integer contactId = contact();
        Integer templateId = template("s", "b");
        var request = new SendMessage(templateId, null, null);

        for (int i = 0; i < CrmMessageService.TEST_SENDS_PER_DAY; i++) {
            messageService.sendTest(contactId, request, rep.getId(), rep.getEmail());
        }
        var ex = assertThrows(BusinessException.class, () -> messageService.sendTest(contactId, request, rep.getId(), rep.getEmail()));

        assertEquals("CRM_TEST_LIMIT", ex.getErrorCode());
        verify(mailGateway, times(CrmMessageService.TEST_SENDS_PER_DAY)).send(any());
    }

    @Test
    void testSendWithoutActorEmailIsRejected() {
        Integer contactId = contact();
        var ex = assertThrows(BusinessException.class,
                () -> messageService.sendTest(contactId, new SendMessage(null, "s", "b"), 1, " "));

        assertEquals("CRM_TEST_NO_EMAIL", ex.getErrorCode());
        verify(mailGateway, never()).send(any());
    }

    @Test
    void queueOneToOneRejectsMailWithMissingVariablesOnTheServer() {
        User rep = sales("Minh");
        Integer contactId = contact();
        Integer templateId = template("s", "Người phụ trách {{owner_name}}");
        long before = messageRepository.count();

        var ex = assertThrows(BusinessException.class,
                () -> messageService.queueOneToOne(contactId, new SendMessage(templateId, null, null), rep.getId()));

        assertEquals("CRM_MESSAGE_MISSING_VARIABLES", ex.getErrorCode());
        assertEquals(before, messageRepository.count(), "không xếp hàng thư còn chỗ trống");
    }
}
