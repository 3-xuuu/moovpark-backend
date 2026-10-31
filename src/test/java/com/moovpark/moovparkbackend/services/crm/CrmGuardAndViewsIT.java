package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CampaignFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.SavedFilter;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Cầu dao tỷ lệ bounce/khiếu nại, dòng danh tính người gửi ở chân thư chiến dịch, và bộ lọc đã lưu.
 *
 * <p>Cầu dao đọc số liệu của cả bảng thư trong 7 ngày nên phụ thuộc dữ liệu các test khác trong cùng DB. Test này dựng
 * một lượng thư lớn đã bounce để chắc chắn vượt ngưỡng, và dọn bằng cách đưa {@code sentAt} về quá khứ xa khi xong.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "app.crm.mail.guard.min-sample=5")
class CrmGuardAndViewsIT {

    @Autowired CrmDeliverabilityGuard guard;
    @Autowired CrmContactService contactService;
    @Autowired CrmTemplateService templateService;
    @Autowired CrmCampaignService campaignService;
    @Autowired CrmMessageService messageService;
    @Autowired CrmOutboxService outboxService;
    @Autowired CrmSavedViewService savedViewService;
    @Autowired CrmContactRepository contactRepository;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired UserRepository userRepository;
    @Autowired com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository auditRepository;

    @MockBean MailGateway mailGateway;

    private String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private Integer newUserId() {
        return userRepository.save(User.builder().username("view-" + uid() + "@test.local").email("view-" + uid() + "@test.local")
                .password("{noop}x").fullName("v").isActive(true).roles(Set.of(UserRole.SYSTEM_MARKETING)).build()).getId();
    }

    private CrmContact contact(String group) {
        var d = contactService.create(new CreateContact("guard-" + uid() + "@example.com", "TT " + uid(), "Lan", null, "HN", "VN", "test"));
        contactService.setTags(d.id(), Set.of(group));
        return contactRepository.findById(d.id()).orElseThrow();
    }

    @Test
    @DisplayName("Chân thư chiến dịch có tên công ty + địa chỉ; thiếu cấu hình thì không tạo được chiến dịch (kiểm ở mục khác)")
    void campaignMailCarriesSenderIdentity() {
        String g = "g" + uid();
        contact(g);
        Integer templateId = templateService.create(new SaveTemplate("T " + uid(), CrmTemplateKind.CAMPAIGN, "S " + uid(), "Chào"), 1).id();

        var view = campaignService.create(new CreateCampaign("Đợt", templateId, new CampaignFilter(null, null, null, null, null, g, null), 1), 1);

        CrmMessage m = messageRepository.findByCampaignId(view.id()).get(0);
        assertTrue(m.getHtml().contains("Cong ty MoovPark Test, 1 Duong Thu Nghiem, Ha Noi"), m.getHtml());
        assertTrue(m.getHtml().contains("Huỷ đăng ký"));
    }

    @Test
    @DisplayName("Cầu dao: bounce cao thì chiến dịch bị giữ lại còn thư 1-1 vẫn đi; hết cửa sổ 7 ngày thì tự mở lại")
    void breakerPausesCampaignsOnlyAndRecovers() {
        List<MailGateway.OutboundMail> sent = new CopyOnWriteArrayList<>();
        when(mailGateway.send(any())).thenAnswer(inv -> {
            sent.add(inv.getArgument(0));
            return new MailGateway.SendResult("re_" + UUID.randomUUID());
        });
        String g = "g" + uid();
        String campaignSubject = "Camp-" + uid();
        String oneToOneSubject = "Mot-" + uid();
        CrmContact target = contact(g);
        Integer templateId = templateService.create(new SaveTemplate("T " + uid(), CrmTemplateKind.CAMPAIGN, campaignSubject, "Chào"), 1).id();
        var campaign = campaignService.create(new CreateCampaign("Đợt", templateId, new CampaignFilter(null, null, null, null, null, g, null), 1), 1);
        messageService.queueOneToOne(contact("g" + uid()).getId(), new SendMessage(null, oneToOneSubject, "Nội dung"), 1);

        // Dựng lịch sử xấu: 10 thư chiến dịch đã gửi, tất cả bounce => tỷ lệ 100% trong cửa sổ 7 ngày.
        // Mỗi thư một khách riêng vì (campaign_id, contact_id) là UNIQUE; dùng chung campaign thật vì có khoá ngoại.
        List<CrmMessage> bad = new java.util.ArrayList<>();
        for (int i = 0; i < 10; i++) {
            bad.add(messageRepository.save(CrmMessage.builder().contactId(contact("g" + uid()).getId()).campaignId(campaign.id())
                    .direction(CrmMessageDirection.OUT).status(CrmMessageStatus.BOUNCED).bounceType("Permanent").fromAddress("x")
                    .subject("old").sentAt(LocalDateTime.now()).build()));
        }
        try {
            assertTrue(guard.health().paused(), "tỷ lệ bounce phải kích hoạt cầu dao");
            assertTrue(guard.health().reason().startsWith("BOUNCE"), guard.health().reason());

            outboxService.processOutbox();

            assertTrue(sent.stream().anyMatch(m -> oneToOneSubject.equals(m.subject())), "thư 1-1 vẫn đi");
            assertFalse(sent.stream().anyMatch(m -> campaignSubject.equals(m.subject())), "thư chiến dịch bị giữ lại");
        } finally {
            // Đưa số liệu xấu ra khỏi cửa sổ 7 ngày để không ảnh hưởng test khác.
            bad.forEach(m -> { m.setSentAt(LocalDateTime.now().minusDays(30)); messageRepository.save(m); });
        }

        outboxService.processOutbox();
        assertTrue(sent.stream().anyMatch(m -> campaignSubject.equals(m.subject())), "hết cửa sổ thì chiến dịch được gửi tiếp");
    }

    /** Mười thư chiến dịch đã gửi đều bounce loại {@code bounceType}, mỗi thư một khách riêng (UNIQUE campaign+contact). */
    private List<CrmMessage> bouncedHistory(String bounceType) {
        String g = "g" + uid();
        contact(g);
        Integer templateId = templateService.create(new SaveTemplate("T " + uid(), CrmTemplateKind.CAMPAIGN, "S " + uid(), "Chào"), 1).id();
        var campaign = campaignService.create(new CreateCampaign("Đợt", templateId, new CampaignFilter(null, null, null, null, null, g, null), 1), 1);
        List<CrmMessage> history = new java.util.ArrayList<>();
        for (int i = 0; i < 10; i++) {
            history.add(messageRepository.save(CrmMessage.builder().contactId(contact("g" + uid()).getId()).campaignId(campaign.id())
                    .direction(CrmMessageDirection.OUT).status(CrmMessageStatus.BOUNCED).bounceType(bounceType).fromAddress("x")
                    .subject("old").sentAt(LocalDateTime.now()).build()));
        }
        return history;
    }

    @Test
    @DisplayName("Bounce tạm thời (hộp thư đầy) không kích hoạt cầu dao: chỉ bounce vĩnh viễn được đếm")
    void transientBouncesDoNotPause() {
        List<CrmMessage> history = bouncedHistory("Transient");
        try {
            assertFalse(guard.health().paused(), guard.health().toString());
        } finally {
            history.forEach(m -> { m.setSentAt(LocalDateTime.now().minusDays(30)); messageRepository.save(m); });
        }
    }

    @Test
    @DisplayName("Mở lại: bắt buộc lý do, ghi nhật ký cùng transaction, và cửa sổ đếm bắt đầu lại từ mốc mở")
    void resumeRestartsWindowAndWritesAudit() {
        List<CrmMessage> history = bouncedHistory("Permanent");
        Integer admin = newUserId();
        assertTrue(guard.health().paused());

        assertThrows(BusinessException.class, () -> guard.resume(admin, "ngắn"));
        var after = guard.resume(admin, "Đã lọc danh sách địa chỉ xấu");

        assertFalse(after.paused(), "số bounce cũ nằm trước mốc mở lại nên không còn được đếm");
        assertNotNull(after.resumedAt());
        var event = auditRepository.findAll().stream()
                .filter(e -> CrmAuditService.GUARD_RESUME.equals(e.getAction()) && admin.equals(e.getActorUserId())).findFirst().orElseThrow();
        assertTrue(event.getDetail().contains("Đã lọc danh sách địa chỉ xấu"), event.getDetail());
        assertTrue(event.getDetail().contains("BOUNCE_RATE"), event.getDetail());
        assertThrows(BusinessException.class, () -> guard.resume(admin, "Lần hai nhưng không còn bị dừng"),
                "không bị dừng thì không mở lại được");
        history.forEach(m -> { m.setSentAt(LocalDateTime.now().minusDays(30)); messageRepository.save(m); });
    }

    @Test
    @DisplayName("Bộ lọc đã lưu: lưu, đọc lại đúng hình dạng, mỗi người chỉ thấy và xoá của mình, có giới hạn")
    void savedViewsArePerUser() {
        Integer me = newUserId();
        Integer other = newUserId();
        var saved = savedViewService.create(me, "  Khách nóng Hà Nội  ",
                new SavedFilter("sao", CrmStage.DEMO, null, "Hà Nội", "vip", true, false, true));

        var mine = savedViewService.list(me);
        assertEquals(1, mine.size());
        assertEquals("Khách nóng Hà Nội", mine.get(0).name());
        assertEquals(CrmStage.DEMO, mine.get(0).filter().stage());
        assertEquals("vip", mine.get(0).filter().tag());
        assertTrue(savedViewService.list(other).isEmpty());

        assertThrows(ResourceNotFoundException.class, () -> savedViewService.delete(other, saved.id()));
        assertThrows(BusinessException.class, () -> savedViewService.create(me, "  ", new SavedFilter(null, null, null, null, null, null, null, null)));

        savedViewService.delete(me, saved.id());
        assertTrue(savedViewService.list(me).isEmpty());

        for (int i = 0; i < CrmSavedViewService.MAX_PER_USER; i++) {
            savedViewService.create(other, "v" + i, new SavedFilter(null, null, null, null, null, null, null, null));
        }
        assertThrows(BusinessException.class,
                () -> savedViewService.create(other, "thừa", new SavedFilter(null, null, null, null, null, null, null, null)));
    }
}
