package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmConsent;
import com.moovpark.moovparkbackend.models.enums.CrmEmailKind;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmFormSubmissionRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.crm.CrmFormFields.Field;
import com.moovpark.moovparkbackend.services.crm.CrmFormFields.Target;
import com.moovpark.moovparkbackend.services.crm.CrmFormFields.Type;
import com.moovpark.moovparkbackend.services.crm.CrmFormService.FormView;
import com.moovpark.moovparkbackend.services.crm.CrmFormService.SaveRequest;
import com.moovpark.moovparkbackend.services.crm.CrmFormSubmissionService.Submit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Form công khai của CRM (Phase F1a): tạo, xuất bản, người ngoài điền và đi vào CRM đúng cách.
 *
 * <p>DB dùng chung giữa các lớp test nên mọi ca dùng email, SĐT và slug riêng theo {@link #uid()}.</p>
 */
@SpringBootTest(properties = "app.crm.forms.enabled=true")
@ActiveProfiles("test")
class CrmFormIT {

    @Autowired CrmFormService formService;
    @Autowired CrmFormSubmissionService submitService;
    @Autowired CrmFormSubmissionRepository submissions;
    @Autowired CrmContactRepository contacts;
    @Autowired CrmGdprService gdpr;
    @Autowired UserRepository userRepository;
    @Autowired JdbcTemplate jdbc;
    @MockBean EmailService emailService;

    private static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private Integer actor() {
        String email = "form-admin-" + uid() + "@test.local";
        return userRepository.save(User.builder().username(email).email(email).password("{noop}x").fullName("Form admin")
                .isActive(true).roles(Set.of(UserRole.SYSTEM_ADMIN)).build()).getId();
    }

    private static SaveRequest req(String title, List<Field> fields) {
        return new SaveRequest(null, null, "vi", title, null, fields, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null);
    }

    private static SaveRequest patch(Integer maxResponses, Boolean onePerEmail, Boolean receipt, String receiptSubject, String receiptBody,
                                     List<String> tags) {
        return new SaveRequest(null, null, null, null, null, null, null, null, null, null, null, null, maxResponses, onePerEmail,
                receipt, receiptSubject, receiptBody, tags, null, null);
    }

    private FormView published(Integer actor, List<Field> fields, SaveRequest settings) {
        FormView created = formService.create(req("Hội thảo " + uid(), fields), actor);
        if (settings != null) formService.update(created.id(), settings, actor);
        return formService.publish(created.id(), actor);
    }

    private static List<Field> defaults(boolean withConsent) {
        List<Field> f = new ArrayList<>(List.of(
                new Field("name", Type.SHORT_TEXT, "Họ tên", null, true, Target.CONTACT_NAME, List.of()),
                new Field("email", Type.EMAIL, "Email", null, false, Target.EMAIL, List.of()),
                new Field("phone", Type.PHONE, "SĐT", null, false, Target.PHONE, List.of()),
                new Field("center", Type.SHORT_TEXT, "Trung tâm", null, false, Target.CENTER_NAME, List.of()),
                new Field("country", Type.COUNTRY, "Nước", null, false, Target.COUNTRY, List.of())));
        if (withConsent) f.add(new Field("ok", Type.CONSENT, "Tôi muốn nhận tin", null, false, null, List.of()));
        return f;
    }

    private Submit submit(Map<String, Object> answers) {
        return new Submit(new HashMap<>(answers), "idem-" + uid() + uid(), null, null);
    }

    private static String email() {
        return "form-" + uid() + "@example.com";
    }

    private static String phone() {
        return "09" + (10_000_000 + (int) (Math.random() * 89_999_999));
    }

    @Test
    @DisplayName("Khách mới từ form: nguồn FORM, chưa đồng ý nhận tin, có tag form, ghi chú nguồn, thư đến, điểm; gửi lại cùng mã không tạo lượt mới")
    void newContactFromForm() {
        Integer actor = actor();
        FormView form = published(actor, defaults(false), patch(null, null, null, null, null, List.of("webinar-12")));
        String email = email();

        var result = submitService.submit(form.slug(), new Submit(Map.of("name", "Chị Mai", "email", email, "center", "TT Mai",
                "country", "VN"), "idem-replay-1234", Map.of("utm_source", "zalo", "evil", "x"), "https://x.test/p?token=secret#a"));

        assertNotNull(result);
        CrmContact c = contacts.findByEmail(email).orElseThrow();
        assertEquals(CrmSource.FORM, c.getSource());
        assertEquals(CrmConsent.NOT_GIVEN, c.getMarketingConsent());
        assertEquals("TT Mai", c.getCenterName());
        assertEquals("VN", c.getCountry());
        List<String> tags = jdbc.queryForList("SELECT tag FROM crm_contact_tags WHERE contact_id = ?", String.class, c.getId());
        assertTrue(tags.contains("webinar-12"));
        assertTrue(tags.contains("form-" + form.slug()));
        assertTrue(c.getSourceNote().startsWith("Form: "));
        assertTrue(c.getScore() >= 10, "mỗi lượt form +10 điểm");
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM crm_messages WHERE contact_id = ? AND direction = 'IN' AND from_address = 'contact-form'",
                Integer.class, c.getId()));
        var sub = submissions.findByFormIdAndIdempotencyKey(form.id(), "idem-replay-1234").orElseThrow();
        assertTrue(sub.getAnswers().contains("Chị Mai"));
        assertEquals("https://x.test/p", sub.getReferrer(), "referrer bỏ query và fragment");
        assertEquals("{\"utm_source\":\"zalo\"}", sub.getUtm(), "chỉ giữ khoá utm chuẩn");

        submitService.submit(form.slug(), new Submit(Map.of("name", "Chị Mai", "email", email), "idem-replay-1234", null, null));
        assertEquals(1, submissions.countByFormId(form.id()), "cùng mã chống trùng thì không thêm lượt");
    }

    @Test
    @DisplayName("Lời cảm ơn của form trả về sau khi gửi và cả khi lượt gửi bị chống trùng nuốt")
    void successMessageReturned() {
        Integer actor = actor();
        FormView form = published(actor, defaults(false), null);
        formService.update(form.id(), new SaveRequest(null, null, null, null, null, null, null, null, null,
                "Cảm ơn đã điền", null, null, null, null, null, null, null, null, null, null), actor);

        var result = submitService.submit(form.slug(), submit(Map.of("name", "A", "email", email())));
        assertEquals("Cảm ơn đã điền", result.successMessage());
        assertEquals("Cảm ơn đã điền", submitService.publicResult(form.slug()).successMessage(),
                "lượt bị chống trùng vẫn phải thấy lời cảm ơn của form");
    }

    @Test
    @DisplayName("Câu trả lời sai trả lỗi theo từng câu hỏi; form nháp, đã lưu trữ hoặc cờ tắt coi như không tồn tại")
    void invalidAndInvisible() {
        Integer actor = actor();
        FormView form = published(actor, defaults(false), null);

        var e = assertThrows(BusinessException.class, () -> submitService.submit(form.slug(), submit(Map.of("email", "sai"))));
        assertEquals("CRM_FORM_ANSWERS_INVALID", e.getErrorCode());
        @SuppressWarnings("unchecked") Map<String, String> errors = (Map<String, String>) e.getProperties().get("fieldErrors");
        assertEquals("REQUIRED", errors.get("name"));
        assertEquals("INVALID_EMAIL", errors.get("email"));

        FormView draft = formService.create(req("Nháp " + uid(), defaults(false)), actor);
        assertThrows(ResourceNotFoundException.class, () -> submitService.publicForm(draft.slug()));
        assertThrows(ResourceNotFoundException.class, () -> submitService.publicForm("khong-co-" + uid()));
        formService.archiveOrDelete(form.id(), actor);
        assertThrows(ResourceNotFoundException.class, () -> submitService.submit(form.slug(), submit(Map.of("name", "A", "email", email()))));
    }

    @Test
    @DisplayName("Form thường có trần 3 lượt: 12 người gửi cùng lúc thì đúng 3 lượt được nhận")
    void maxResponsesHoldsUnderConcurrency() throws Exception {
        Integer actor = actor();
        FormView form = published(actor, defaults(false), patch(3, null, null, null, null, null));
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(12);
        try {
            java.util.concurrent.CountDownLatch go = new java.util.concurrent.CountDownLatch(1);
            List<java.util.concurrent.Future<Boolean>> futures = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                String mail = email();
                futures.add(pool.submit(() -> {
                    go.await();
                    try {
                        submitService.submit(form.slug(), submit(Map.of("name", "Khách", "email", mail)));
                        return true;
                    } catch (BusinessException closed) {
                        return false;
                    }
                }));
            }
            go.countDown();
            for (var f : futures) f.get(60, java.util.concurrent.TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(3, submissions.countByFormId(form.id()), "trần lượt không bị vượt khi nhiều người gửi cùng lúc");
    }

    @Test
    @DisplayName("Form đóng và form đủ số lượt trả CRM_FORM_CLOSED; mở lại thì nhận tiếp; mỗi email một lượt thì lượt hai bị bỏ qua êm")
    void closedLimitAndOnePerEmail() {
        Integer actor = actor();
        FormView form = published(actor, defaults(false), patch(1, null, null, null, null, null));
        submitService.submit(form.slug(), submit(Map.of("name", "A", "email", email())));
        var full = assertThrows(BusinessException.class, () -> submitService.submit(form.slug(), submit(Map.of("name", "B", "email", email()))));
        assertEquals("CRM_FORM_CLOSED", full.getErrorCode());
        assertEquals("CLOSED", submitService.publicForm(form.slug()).state());

        FormView manual = published(actor, defaults(false), null);
        formService.close(manual.id(), actor);
        assertEquals("CRM_FORM_CLOSED", assertThrows(BusinessException.class,
                () -> submitService.submit(manual.slug(), submit(Map.of("name", "A", "email", email())))).getErrorCode());
        formService.reopen(manual.id(), actor);
        submitService.submit(manual.slug(), submit(Map.of("name", "A", "email", email())));

        FormView once = published(actor, defaults(false), patch(null, true, null, null, null, null));
        String same = email();
        submitService.submit(once.slug(), submit(Map.of("name", "A", "email", same)));
        submitService.submit(once.slug(), submit(Map.of("name", "A lần hai", "email", same)));
        assertEquals(1, submissions.countByFormId(once.id()), "mỗi email một lượt: lượt hai bị bỏ qua");
    }

    @Test
    @DisplayName("Chỉ có SĐT: tạo khách email giữ chỗ; lần sau cùng SĐT gộp vào đúng khách đó; sau khi xoá GDPR hồ sơ cũ không bị hồi sinh")
    void phoneOnlyContacts() {
        Integer actor = actor();
        FormView form = published(actor, defaults(false), null);
        String phone = phone();

        submitService.submit(form.slug(), submit(Map.of("name", "Anh Nam", "phone", phone, "country", "VN")));
        List<CrmContact> first = contacts.findByPhoneHash(CrmContactService.phoneHash(phone, "VN"));
        assertEquals(1, first.size());
        assertEquals(CrmEmailKind.PLACEHOLDER, first.get(0).getEmailKind());
        assertTrue(first.get(0).getEmail().endsWith("@form.invalid"));
        assertFalse(CrmMessageService.hasDeliverableEmail(first.get(0)), "email giữ chỗ không nhận thư");

        submitService.submit(form.slug(), submit(Map.of("name", "Anh Nam", "phone", phone, "country", "VN", "center", "TT Nam")));
        List<CrmContact> second = contacts.findByPhoneHash(CrmContactService.phoneHash(phone, "VN"));
        assertEquals(1, second.size(), "cùng SĐT gộp vào một khách");
        assertEquals("TT Nam", second.get(0).getCenterName(), "điền chỗ trống");
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM crm_form_submissions WHERE contact_id = ?", Integer.class, second.get(0).getId()));

        // Xoá GDPR cũng xoá phone_hash (theo thiết kế), nên SĐT cũ không còn khớp: người đó điền lại là một lượt mới và hồ sơ cũ
        // đã xoá không bị hồi sinh.
        Integer erasedId = second.get(0).getId();
        gdpr.erase(erasedId, "Yêu cầu xoá dữ liệu của chủ dữ liệu", actor);
        submitService.submit(form.slug(), submit(Map.of("name", "Anh Nam", "phone", phone, "country", "VN")));
        assertNotNull(contacts.findById(erasedId).orElseThrow().getErasedAt(), "hồ sơ đã xoá vẫn là hồ sơ đã xoá");
        assertEquals(1, contacts.findByPhoneHash(CrmContactService.phoneHash(phone, "VN")).size(), "lượt mới tạo hồ sơ mới");
    }

    @Test
    @DisplayName("Ô đồng ý: tick thì gửi thư xác nhận (chưa đồng ý); thư biên nhận gửi một lần mỗi email trong 24 giờ và không chép câu trả lời")
    void consentAndReceipt() {
        Integer actor = actor();
        FormView form = published(actor, defaults(true), patch(null, null, true, "Cảm ơn bạn", "Chào {{name}}, MoovPark đã nhận đăng ký.", null));
        String email = email();

        submitService.submit(form.slug(), submit(Map.of("name", "Chị <b>Lan</b>", "email", email, "ok", true, "center", "BÍ-MẬT-XYZ")));

        CrmContact c = contacts.findByEmail(email).orElseThrow();
        assertEquals(CrmConsent.NOT_GIVEN, c.getMarketingConsent(), "tick chỉ gửi xác nhận, chưa phải đồng ý");
        org.mockito.ArgumentCaptor<String> html = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(emailService, times(1)).sendEmail(eq(email), eq("Cảm ơn bạn"), html.capture());
        assertTrue(html.getValue().contains("MoovPark đã nhận đăng ký"));
        assertFalse(html.getValue().contains("BÍ-MẬT-XYZ"), "thư biên nhận không chép lại câu trả lời tự do");
        assertFalse(html.getValue().contains("<b>Lan"), "tên người điền được escape");
        verify(emailService, times(1)).sendEmail(eq(email), org.mockito.ArgumentMatchers.contains("Xác nhận"), anyString());

        submitService.submit(form.slug(), submit(Map.of("name", "Chị Lan", "email", email)));
        verify(emailService, times(1)).sendEmail(eq(email), eq("Cảm ơn bạn"), anyString());
    }

    @Test
    @DisplayName("GDPR: xoá khách xoá nội dung câu trả lời form nhưng giữ dòng để đếm; email đã xoá điền lại thì bỏ qua êm")
    void gdprErasesAnswers() {
        Integer actor = actor();
        FormView form = published(actor, defaults(false), null);
        String email = email();
        submitService.submit(form.slug(), submit(Map.of("name", "Chị Hoa", "email", email)));
        CrmContact c = contacts.findByEmail(email).orElseThrow();

        gdpr.erase(c.getId(), "Yêu cầu xoá dữ liệu của chủ dữ liệu", actor);

        var sub = submissions.findByContactIdOrderBySubmittedAt(c.getId()).get(0);
        assertEquals("[]", sub.getAnswers());
        assertNotNull(sub.getErasedAt());
        assertEquals(1, submissions.countByFormId(form.id()), "dòng còn để đếm số lượt");
        var again = submitService.submit(form.slug(), submit(Map.of("name", "Chị Hoa", "email", email)));
        assertNotNull(again, "trả thành công giả, không lộ địa chỉ đã bị xoá");
        assertEquals(1, submissions.countByFormId(form.id()));
        verify(emailService, never()).sendEmail(eq(email), anyString(), anyString());
    }

    @Test
    @DisplayName("Quản lý form: slug tự sinh và không trùng; sửa lệch version 409; đổi loại câu hỏi đã có người trả lời bị chặn; link chuyển phải https")
    void formManagement() {
        Integer actor = actor();
        String title = "Khảo sát " + uid();
        FormView a = formService.create(req(title, null), actor);
        FormView b = formService.create(req(title, null), actor);
        assertNotEquals(a.slug(), b.slug());
        assertEquals(5, a.fields().size(), "form mới có sẵn 5 câu hỏi thường gặp");
        assertEquals(1, a.fieldsVersion());

        var stale = assertThrows(com.moovpark.moovparkbackend.exceptions.ConflictException.class, () -> formService.update(a.id(),
                new SaveRequest(null, null, null, "Tiêu đề mới", null, null, null, null, null, null, null, null, null, null, null,
                        null, null, null, null, a.version() + 5), actor));
        assertEquals("CRM_FORM_VERSION", stale.getErrorCode());

        assertEquals("CRM_FORM_REDIRECT_INVALID", assertThrows(BusinessException.class, () -> formService.update(a.id(),
                new SaveRequest(null, null, null, null, null, null, null, null, null, null, "javascript:alert(1)", null, null, null, null,
                        null, null, null, null, null), actor)).getErrorCode());

        formService.publish(a.id(), actor);
        submitService.submit(a.slug(), submit(Map.of("name", "A", "email", email())));
        List<Field> changed = new ArrayList<>(a.fields());
        changed.set(0, new Field("name", Type.LONG_TEXT, "Họ tên", null, true, null, List.of()));
        assertEquals("CRM_FORM_FIELD_TYPE_LOCKED", assertThrows(BusinessException.class, () -> formService.update(a.id(),
                req(null, changed), actor)).getErrorCode());

        List<Field> relabelled = new ArrayList<>(a.fields());
        relabelled.set(0, new Field("name", Type.SHORT_TEXT, "Tên đầy đủ", null, true, Target.CONTACT_NAME, List.of()));
        FormView updated = formService.update(a.id(), req(null, relabelled), actor);
        assertEquals(2, updated.fieldsVersion(), "đổi câu hỏi tăng fields_version");
        assertEquals("CRM_FORM_SLUG_LOCKED", assertThrows(BusinessException.class, () -> formService.update(a.id(),
                new SaveRequest("slug-moi-" + uid(), null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                        null, null, null, null, null), actor)).getErrorCode());

        FormView draft = formService.create(req("Xoá " + uid(), null), actor);
        formService.archiveOrDelete(draft.id(), actor);
        assertThrows(ResourceNotFoundException.class, () -> formService.get(draft.id()));
        formService.archiveOrDelete(a.id(), actor);
        assertEquals(com.moovpark.moovparkbackend.models.enums.CrmFormStatus.ARCHIVED, formService.get(a.id()).status());
    }

    private static void assertNotEquals(Object a, Object b) {
        assertFalse(a.equals(b));
    }
}
