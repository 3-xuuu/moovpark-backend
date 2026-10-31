package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Nút "Hiện": trả đủ thông tin kèm link gọi/Zalo, ghi nhật ký không chứa email/SĐT, và giới hạn mỗi người mỗi ngày.
 * Lớp riêng vì hạn mức đặt thấp (2) bằng thuộc tính test.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "app.crm.limits.reveal-per-day=2")
class CrmRevealIT {

    @Autowired CrmContactService contactService;
    @Autowired CrmRevealService revealService;
    @Autowired CrmContactRepository contactRepository;
    @Autowired CrmAuditEventRepository auditRepository;
    @Autowired UserRepository userRepository;

    private static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private Integer salesId() {
        return userRepository.save(User.builder().username("rv-" + uid() + "@test.local").email("rv-" + uid() + "@test.local")
                .password("{noop}x").fullName("sales").isActive(true).roles(Set.of(UserRole.SYSTEM_SALES)).build()).getId();
    }

    private CrmContact contact(String phone) {
        var d = contactService.create(new CreateContact("rv-" + uid() + "@example.com", "TT " + uid(), "Lan", phone,
                "Hà Nội", "VN", "Khách đưa danh thiếp"));
        return contactRepository.findById(d.id()).orElseThrow();
    }

    @Test
    @DisplayName("Hiện: trả email, SĐT, dạng E.164 và link tel:/Zalo; nhật ký ghi ai xem khách nào nhưng không chép email/SĐT")
    void revealReturnsLinksAndWritesAudit() {
        CrmContact c = contact("0901 234 567");
        Integer sales = salesId();

        var revealed = revealService.reveal(c.getId(), sales);

        assertEquals(c.getEmail(), revealed.email());
        assertEquals("0901 234 567", revealed.phone());
        assertEquals("84901234567", revealed.phoneE164());
        assertEquals("tel:+84901234567", revealed.telUri());
        assertEquals("https://zalo.me/84901234567", revealed.zaloUri());
        var event = auditRepository.findAll().stream()
                .filter(e -> CrmAuditService.CONTACT_REVEAL.equals(e.getAction()) && sales.equals(e.getActorUserId())).findFirst().orElseThrow();
        assertEquals(c.getId(), event.getContactId());
        assertFalse(event.getDetail().contains("@") || event.getDetail().contains("901"), "nhật ký không chứa email/SĐT: " + event.getDetail());
    }

    @Test
    @DisplayName("Khách không có số: vẫn hiện email, các trường điện thoại và link là null")
    void revealWithoutPhone() {
        CrmContact c = contact(null);

        var revealed = revealService.reveal(c.getId(), salesId());

        assertEquals(c.getEmail(), revealed.email());
        assertNull(revealed.phone());
        assertNull(revealed.telUri());
        assertNull(revealed.zaloUri());
    }

    @Test
    @DisplayName("Mỗi người tối đa 2 lần mỗi ngày (cấu hình test): lần thứ 3 bị 429; người khác không bị ảnh hưởng; bị chặn không ghi thêm nhật ký")
    void dailyLimitIsPerUser() {
        Integer first = salesId();
        Integer second = salesId();
        CrmContact c = contact("0901234567");

        revealService.reveal(c.getId(), first);
        revealService.reveal(c.getId(), first);
        assertThrows(RateLimitedException.class, () -> revealService.reveal(c.getId(), first));

        assertTrue(revealService.reveal(c.getId(), second).email().contains("@"));
        long firstEvents = auditRepository.findAll().stream()
                .filter(e -> CrmAuditService.CONTACT_REVEAL.equals(e.getAction()) && first.equals(e.getActorUserId())).count();
        assertEquals(2, firstEvents);
    }

    @Test
    @DisplayName("Gọi song song: hạn mức không bị vượt (6 request cùng lúc, hạn 2 -> đúng 2 thành công, đúng 2 dòng nhật ký)")
    void parallelRevealsCannotExceedTheLimit() throws Exception {
        Integer user = salesId();
        CrmContact c = contact("0901234567");
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(6);
        java.util.concurrent.CountDownLatch go = new java.util.concurrent.CountDownLatch(1);
        try {
            java.util.List<java.util.concurrent.Future<Boolean>> results = new java.util.ArrayList<>();
            for (int i = 0; i < 6; i++) {
                results.add(pool.submit(() -> {
                    go.await();
                    try {
                        revealService.reveal(c.getId(), user);
                        return true;
                    } catch (RateLimitedException limited) {
                        return false;
                    }
                }));
            }
            go.countDown();
            long ok = 0;
            for (var f : results) if (f.get()) ok++;

            assertEquals(2, ok, "đúng bằng hạn mức, dù chạy song song");
        } finally {
            pool.shutdown();
        }
        long events = auditRepository.findAll().stream()
                .filter(e -> CrmAuditService.CONTACT_REVEAL.equals(e.getAction()) && user.equals(e.getActorUserId())).count();
        assertEquals(2, events);
    }
}
