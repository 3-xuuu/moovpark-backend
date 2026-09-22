package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.CenterKeyConfig;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.MoovPassSource;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.CenterKeyConfigRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassSessionAdjustmentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * P0-10 (ROLE-AUDIT PHẦN 4, Đợt D) — nạp buổi MIỄN PHÍ vào MoovPass Session Pass:
 * nhân viên tối đa 5 buổi/lần, bắt buộc lý do, ghi lịch sử. Vượt 5 → 403, chỉ chủ
 * trường làm được. Cộng thêm phát hiện phụ (thuộc P0-11 nhưng cùng endpoint): nạp
 * CÓ thu tiền cũng phải nằm trong trần 20% so với giá niêm yết
 * (số buổi × {@code CenterKeyConfig.pricePerSession}) — trước đây hoàn toàn tự do.
 */
class P010MoovPassFreeSessionCapIT extends RoleAuditTestSupport {

    @Autowired MoovPassKeyRepository moovPassKeyRepository;
    @Autowired CenterKeyConfigRepository centerKeyConfigRepository;
    @Autowired MoovPassSessionAdjustmentRepository sessionAdjustmentRepository;

    @Test
    @DisplayName("P0-10a: RECEPTION nạp 6 buổi miễn phí (vượt trần 5) -> 403")
    void receptionExceedingFreeSessionCapIsBlocked() throws Exception {
        Partner center = rootCenter("A");
        User reception = staffOf(center, StaffRole.RECEPTION);
        MoovPassKey key = sessionPassKey(center);

        String body = "{\"additionalSessions\":6,\"note\":\"Bù buổi nghỉ lễ\"}";
        MvcResult r = mockMvc.perform(post("/api/partner/moovpass-keys/" + key.getId() + "/top-up")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(reception)))
                .andReturn();

        System.out.println("[P0-10a] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "Nhân viên nạp quá 5 buổi miễn phí/lần phải bị chặn (P0-10).");
    }

    @Test
    @DisplayName("P0-10b: RECEPTION nạp 5 buổi miễn phí kèm lý do -> 204, ghi lịch sử đúng")
    void receptionWithinCapAndReasonSucceedsAndLogsHistory() throws Exception {
        Partner center = rootCenter("B");
        User reception = staffOf(center, StaffRole.RECEPTION);
        MoovPassKey key = sessionPassKey(center);

        String body = "{\"additionalSessions\":5,\"note\":\"Bù buổi nghỉ lễ\"}";
        MvcResult r = mockMvc.perform(post("/api/partner/moovpass-keys/" + key.getId() + "/top-up")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(reception)))
                .andReturn();

        System.out.println("[P0-10b] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(204, r.getResponse().getStatus());

        var history = sessionAdjustmentRepository.findAll().stream()
                .filter(a -> a.getMoovPassKeyId().equals(key.getId())).toList();
        assertEquals(1, history.size(), "Phải ghi đúng 1 dòng lịch sử.");
        assertEquals(5, history.get(0).getAdditionalSessions());
        assertEquals("Bù buổi nghỉ lễ", history.get(0).getReason());
        assertEquals(reception.getId(), history.get(0).getGrantedByUserId());
    }

    @Test
    @DisplayName("P0-10c: RECEPTION nạp buổi miễn phí KHÔNG kèm lý do -> 400")
    void receptionWithoutReasonIsRejected() throws Exception {
        Partner center = rootCenter("C");
        User reception = staffOf(center, StaffRole.RECEPTION);
        MoovPassKey key = sessionPassKey(center);

        String body = "{\"additionalSessions\":2}";
        MvcResult r = mockMvc.perform(post("/api/partner/moovpass-keys/" + key.getId() + "/top-up")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(reception)))
                .andReturn();

        System.out.println("[P0-10c] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(400, r.getResponse().getStatus(), "Nạp buổi miễn phí phải bắt buộc lý do (P0-10).");
    }

    @Test
    @DisplayName("P0-10d: chủ trường (CENTER) nạp 50 buổi miễn phí vẫn được (không giới hạn)")
    void ownerCanGrantAnyNumberOfFreeSessions() throws Exception {
        Partner center = rootCenter("D");
        User owner = ownerUserOf(center);
        MoovPassKey key = sessionPassKey(center);

        String body = "{\"additionalSessions\":50,\"note\":\"Khuyến mãi khai trương\"}";
        MvcResult r = mockMvc.perform(post("/api/partner/moovpass-keys/" + key.getId() + "/top-up")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[P0-10d] status=" + r.getResponse().getStatus());
        assertNotEquals(403, r.getResponse().getStatus(),
                "Chủ trường không bị giới hạn số buổi miễn phí.");
    }

    @Test
    @DisplayName("P0-10e (phụ, thuộc P0-11): RECEPTION nạp CÓ thu tiền nhưng giảm quá 20% giá niêm yết -> 403")
    void receptionPaidTopUpExceedingDiscountCapIsBlocked() throws Exception {
        Partner center = rootCenter("E");
        User reception = staffOf(center, StaffRole.RECEPTION);
        MoovPassKey key = sessionPassKey(center);
        priceConfigFor(center, new BigDecimal("100000")); // 100k/buổi

        // 10 buổi = 1.000.000đ giá niêm yết. Trả 700.000đ = giảm 30% -> vượt trần 20%.
        String body = "{\"additionalSessions\":10,\"amount\":700000,\"note\":\"Ưu đãi\"}";
        MvcResult r = mockMvc.perform(post("/api/partner/moovpass-keys/" + key.getId() + "/top-up")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(reception)))
                .andReturn();

        System.out.println("[P0-10e] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "Nạp có thu tiền giảm quá 20% giá niêm yết phải bị chặn (P0-11, phát hiện phụ trong P0-10).");
    }

    @Test
    @DisplayName("P0-10f: RECEPTION nạp CÓ thu tiền trong trần 20% -> qua được")
    void receptionPaidTopUpWithinDiscountCapSucceeds() throws Exception {
        Partner center = rootCenter("F");
        User reception = staffOf(center, StaffRole.RECEPTION);
        MoovPassKey key = sessionPassKey(center);
        priceConfigFor(center, new BigDecimal("100000"));

        // 10 buổi = 1.000.000đ. Trả 850.000đ = giảm 15% -> trong trần 20%.
        String body = "{\"additionalSessions\":10,\"amount\":850000,\"note\":\"Ưu đãi nhỏ\",\"paymentMethod\":\"CASH\"}";
        MvcResult r = mockMvc.perform(post("/api/partner/moovpass-keys/" + key.getId() + "/top-up")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(reception)))
                .andReturn();

        System.out.println("[P0-10f] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertNotEquals(403, r.getResponse().getStatus(),
                "Giảm giá trong trần 20% phải qua được bình thường.");
    }

    private MoovPassKey sessionPassKey(Partner partner) {
        MoovPassKey key = MoovPassKey.builder()
                .partnerId(partner.getId())
                .source(MoovPassSource.STANDALONE_PURCHASE)
                .issuePrice(BigDecimal.ZERO)
                .passCategory(2)
                .passType(3)
                .durationDays(0)
                .totalSessions(10)
                .remainingSessions(10)
                .keyCode("QA-" + uid())
                .generatedAt(LocalDateTime.now())
                .build();
        return moovPassKeyRepository.save(key);
    }

    private void priceConfigFor(Partner center, BigDecimal pricePerSession) {
        CenterKeyConfig cfg = CenterKeyConfig.builder()
                .centerId(center.getId())
                .partnerId(center.getId())
                .passType(3)
                .price(pricePerSession)
                .currencyCode("VND")
                .pricePerSession(pricePerSession)
                .effectiveFrom(LocalDateTime.now().minusDays(1))
                .build();
        centerKeyConfigRepository.save(cfg);
    }
}
