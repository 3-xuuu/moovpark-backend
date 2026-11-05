package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeConsent;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.enums.CrmConsent;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ô tuỳ chọn "nhận tin" ở form web, theo double opt-in: tick chỉ gửi email xác nhận; đồng ý chỉ có khi khách bấm link.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CrmFormOptInIT {

    @Autowired CrmInquiryService inquiryService;
    @Autowired CrmContactService contactService;
    @Autowired CrmContactRepository contactRepository;
    @Autowired UnsubscribeTokenService tokens;
    @Autowired MockMvc mockMvc;

    @MockBean EmailService emailService;

    private static String freshEmail() {
        return "optin-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    private CrmContact reload(String email) {
        return contactRepository.findByEmail(email).orElseThrow();
    }

    private CrmContactService.OptInOutcome confirmByToken(String token) {
        var claim = tokens.parseConfirm(token).orElseThrow();
        return contactService.confirmFormOptIn(claim.contactId(), claim.emailFingerprint());
    }

    private String confirmLinkSentTo(String email) {
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailService, times(1)).sendEmail(eq(email), anyString(), body.capture());
        Matcher m = Pattern.compile("confirm-newsletter\\?t=([^\"'<\\s]+)").matcher(body.getValue());
        assertTrue(m.find(), "email xác nhận có link: " + body.getValue());
        return m.group(1);
    }

    @Test
    @DisplayName("Tick ô nhận tin: gửi email xác nhận nhưng CHƯA đồng ý; bấm link (POST) mới thành GRANTED và gỡ tag")
    void tickSendsConfirmationAndOnlyClickGrants() {
        String email = freshEmail();
        inquiryService.recordWebInquiry("Chị Mai", email, "VN", "TT Web", "Hỏi giá", "Cho em hỏi giá", true);

        assertEquals(CrmConsent.NOT_GIVEN, reload(email).getMarketingConsent(), "tick chưa phải đồng ý");
        String token = confirmLinkSentTo(email);

        assertEquals(CrmContactService.OptInOutcome.CONFIRMED, confirmByToken(token));
        CrmContact after = reload(email);
        assertEquals(CrmConsent.GRANTED, after.getMarketingConsent());
        assertTrue(after.getConsentBasis().contains("double opt-in"));
        assertFalse(contactService.detail(after.getId()).tags().contains(CrmInquiryService.NO_NEWSLETTER_TAG));
        assertEquals(CrmContactService.OptInOutcome.ALREADY, contactService.confirmFormOptIn(after.getId(), UnsubscribeTokenService.emailFingerprint(email)), "bấm lại vẫn êm");
    }

    @Test
    @DisplayName("Không tick: không gửi email xác nhận, vẫn NOT_GIVEN")
    void noTickNoEmail() {
        String email = freshEmail();
        inquiryService.recordWebInquiry("Chị Mai", email, "VN", "TT Web", "Hỏi giá", "Cho em hỏi giá", false);

        verify(emailService, never()).sendEmail(eq(email), anyString(), anyString());
        assertEquals(CrmConsent.NOT_GIVEN, reload(email).getMarketingConsent());
    }

    @Test
    @DisplayName("Gửi form lại trong 24 giờ không gửi thêm email xác nhận (chặn dùng form làm máy gửi thư rác)")
    void cooldownPreventsRepeatedMails() {
        String email = freshEmail();
        for (int i = 0; i < 3; i++) {
            inquiryService.recordWebInquiry("Chị Mai", email, "VN", "TT Web", "Hỏi giá", "Lần " + i, true);
        }
        confirmLinkSentTo(email); // verify(times(1)) bên trong
    }

    @Test
    @DisplayName("Khách đã rút lại đồng ý không bật lại được bằng link cũ")
    void withdrawnCustomerStaysWithdrawn() {
        String email = freshEmail();
        inquiryService.recordWebInquiry("Chị Mai", email, "VN", "TT Web", "Hỏi giá", "Hỏi", true);
        String token = confirmLinkSentTo(email);
        CrmContact c = reload(email);
        contactService.changeConsent(c.getId(), new ChangeConsent(CrmConsent.WITHDRAWN, "khách gọi điện rút lại"), 1, false);

        assertEquals(CrmContactService.OptInOutcome.NOT_ELIGIBLE, confirmByToken(token));
        assertEquals(CrmConsent.WITHDRAWN, reload(email).getMarketingConsent());
    }

    @Test
    @DisplayName("HTTP: GET chỉ hiện nút và KHÔNG ghi đồng ý (máy quét mở link); POST mới ghi; token sai và token huỷ đăng ký bị từ chối")
    void httpFlowAndTokenSeparation() throws Exception {
        String email = freshEmail();
        inquiryService.recordWebInquiry("Chị Mai", email, "VN", "TT Web", "Hỏi giá", "Hỏi", true);
        String token = confirmLinkSentTo(email);
        int id = reload(email).getId();

        mockMvc.perform(get("/api/public/crm/confirm-newsletter").param("t", token)).andExpect(status().isOk());
        assertEquals(CrmConsent.NOT_GIVEN, reload(email).getMarketingConsent(), "GET không được ghi đồng ý");

        mockMvc.perform(post("/api/public/crm/confirm-newsletter").param("t", "rác")).andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/public/crm/confirm-newsletter").param("t", tokens.sign(id))).andExpect(status().isBadRequest());
        assertEquals(CrmConsent.NOT_GIVEN, reload(email).getMarketingConsent(), "token huỷ đăng ký không xác nhận được đồng ý");

        mockMvc.perform(post("/api/public/crm/confirm-newsletter").param("t", token)).andExpect(status().isOk());
        assertEquals(CrmConsent.GRANTED, reload(email).getMarketingConsent());

        // Và ngược lại: token xác nhận không dùng để huỷ đăng ký.
        mockMvc.perform(post("/api/public/crm/unsubscribe").param("t", token)).andExpect(status().isBadRequest());
        assertEquals(CrmConsent.GRANTED, reload(email).getMarketingConsent());
    }

    @Test
    @DisplayName("Email của khách đổi sau khi gửi link: link cũ không ghi đồng ý cho địa chỉ mới")
    void linkDiesWhenEmailChanges() {
        String email = freshEmail();
        inquiryService.recordWebInquiry("Chị Mai", email, "VN", "TT Web", "Hỏi giá", "Hỏi", true);
        String token = confirmLinkSentTo(email);
        CrmContact c = reload(email);
        c.setEmail(freshEmail());
        contactRepository.save(c);

        assertEquals(CrmContactService.OptInOutcome.NOT_ELIGIBLE, confirmByToken(token));
        assertEquals(CrmConsent.NOT_GIVEN, contactRepository.findById(c.getId()).orElseThrow().getMarketingConsent());
    }

    @Test
    @DisplayName("Token xác nhận bị sửa hạn hoặc dấu vân tay thì chữ ký sai; token hết hạn bị từ chối")
    void tamperedOrExpiredTokenRejected() {
        String email = freshEmail();
        String token = tokens.signConfirm(1, email);
        assertTrue(tokens.parseConfirm(token).isPresent());

        String[] p = token.split("\\.");
        String otherExp = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("9999999999".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertTrue(tokens.parseConfirm(p[0] + "." + p[1] + "." + otherExp + "." + p[3] + "." + p[4]).isEmpty(), "sửa hạn");
        assertTrue(tokens.parseConfirm(p[0] + "." + p[1] + "." + p[2] + "." + UnsubscribeTokenService.emailFingerprint("khac@example.com") + "." + p[4]).isEmpty(), "sửa vân tay");
    }

    @Test
    @DisplayName("Email không phải đúng một địa chỉ (nhiều người nhận) thì không gửi thư xác nhận")
    void malformedAddressGetsNoMail() {
        String bad = "a-" + UUID.randomUUID().toString().substring(0, 6) + "@example.com,example.org";
        inquiryService.recordWebInquiry("Chị Mai", bad, "VN", "TT Web", "Hỏi giá", "Hỏi", true);
        verify(emailService, never()).sendEmail(anyString(), anyString(), anyString());
    }
}
