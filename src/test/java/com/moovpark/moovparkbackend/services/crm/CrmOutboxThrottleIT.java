package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CampaignFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignView;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Trần gửi chiến dịch trên DB thật. Lớp riêng (một Spring context riêng, một DB riêng) vì trần mỗi phút đặt rất thấp:
 * nếu dùng chung với test khác, số thư các test kia đã gửi sẽ ăn vào hạn mức và làm kết quả phụ thuộc thứ tự chạy.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {"app.crm.campaign.per-minute=3", "app.crm.campaign.daily-caps=1000"})
class CrmOutboxThrottleIT {

    @Autowired CrmContactService contactService;
    @Autowired CrmTemplateService templateService;
    @Autowired CrmCampaignService campaignService;
    @Autowired CrmMessageService messageService;
    @Autowired CrmOutboxService outboxService;
    @Autowired CrmMessageRepository messageRepository;

    @MockBean MailGateway mailGateway;

    @Test
    @DisplayName("Thư 1-1 đi ngay dù có chiến dịch 30 người; chiến dịch chỉ đi đúng 3 thư/phút")
    void oneToOneBypassesCampaignCap() {
        when(mailGateway.send(any())).thenAnswer(inv -> new MailGateway.SendResult("re_" + UUID.randomUUID()));
        String group = "g" + UUID.randomUUID().toString().substring(0, 8);
        for (int i = 0; i < 30; i++) {
            var detail = contactService.create(new CreateContact("thr-" + UUID.randomUUID() + "@example.com", "TT " + i, "Lan",
                    null, "Hà Nội", "VN", "test"));
            contactService.setTags(detail.id(), Set.of(group));
        }
        Integer templateId = templateService.create(new SaveTemplate("Throttle " + group, CrmTemplateKind.CAMPAIGN,
                "Chiến dịch " + group, "Xin chào {{contact_name}}"), 1).id();
        CampaignView campaign = campaignService.create(new CreateCampaign("Đợt lớn", templateId,
                new CampaignFilter(null, null, null, null, null, group, null), 30), 1);
        var one = contactService.create(new CreateContact("one-" + UUID.randomUUID() + "@example.com", "TT 1-1", "Lan",
                null, "Hà Nội", "VN", "test"));
        Integer oneToOneId = messageService.queueOneToOne(one.id(), new SendMessage(null, "Chào", "Nội dung"), 1).messageId();

        int sent = outboxService.processOutbox();

        assertEquals(CrmMessageStatus.SENT, messageRepository.findById(oneToOneId).orElseThrow().getStatus(),
                "thư 1-1 không phải xếp sau 30 thư chiến dịch");
        List<CrmMessage> messages = messageRepository.findByCampaignId(campaign.id());
        assertEquals(3, messages.stream().filter(m -> m.getStatus() == CrmMessageStatus.SENT).count(), "trần 3 thư/phút");
        assertEquals(27, messages.stream().filter(m -> m.getStatus() == CrmMessageStatus.QUEUED).count());
        assertEquals(4, sent);
        assertEquals(CrmCampaignStatus.SENDING, campaignService.get(campaign.id()).status());

        assertEquals(0, outboxService.processOutbox(), "trong cùng phút đó đã hết hạn mức, không gửi thêm");
        assertEquals(27, messageRepository.findByCampaignId(campaign.id()).stream()
                .filter(m -> m.getStatus() == CrmMessageStatus.QUEUED).count());
    }
}
