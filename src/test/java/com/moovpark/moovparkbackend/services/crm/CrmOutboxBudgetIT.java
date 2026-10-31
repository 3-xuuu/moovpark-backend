package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Hạn thời gian của một lần chạy outbox được kiểm TỪNG thư. Lớp riêng vì hạn đặt rất ngắn (100 ms) bằng thuộc tính test,
 * nên cần một Spring context riêng.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "app.crm.mail.outbox-run-budget-ms=100")
class CrmOutboxBudgetIT {

    @Autowired CrmContactService contactService;
    @Autowired CrmMessageService messageService;
    @Autowired CrmOutboxService outboxService;
    @Autowired CrmMessageRepository messageRepository;

    @MockBean MailGateway mailGateway;

    @Test
    @DisplayName("Hết hạn giữa lô thì dừng ngay, không gửi nốt cả lô: thư chậm 250 ms, hạn 100 ms, 5 thư xếp hàng -> chỉ gửi 1")
    void runStopsMidBatchWhenBudgetIsSpent() {
        when(mailGateway.send(any())).thenAnswer(inv -> {
            Thread.sleep(250); // Resend chậm
            return new MailGateway.SendResult("re_" + UUID.randomUUID());
        });
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            var c = contactService.create(new CreateContact("bud-" + UUID.randomUUID() + "@example.com", "TT", "Lan", null,
                    "Hà Nội", "VN", "test"));
            ids.add(messageService.queueOneToOne(c.id(), new SendMessage(null, "Chào", "Nội dung"), 1).messageId());
        }

        int sent = outboxService.processOutbox();

        assertEquals(1, sent, "chỉ thư đầu kịp gửi trong hạn");
        assertEquals(4, ids.stream().filter(id -> messageRepository.findById(id).orElseThrow().getStatus() == CrmMessageStatus.QUEUED).count(),
                "4 thư còn lại chờ tick sau, không bị bỏ");
    }
}
