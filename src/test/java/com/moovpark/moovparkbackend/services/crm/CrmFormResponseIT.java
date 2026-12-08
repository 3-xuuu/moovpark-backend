package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.crm.CrmFormFields.Field;
import com.moovpark.moovparkbackend.services.crm.CrmFormFields.Option;
import com.moovpark.moovparkbackend.services.crm.CrmFormFields.Target;
import com.moovpark.moovparkbackend.services.crm.CrmFormFields.Type;
import com.moovpark.moovparkbackend.services.crm.CrmFormService.FormView;
import com.moovpark.moovparkbackend.services.crm.CrmFormService.SaveRequest;
import com.moovpark.moovparkbackend.services.crm.CrmFormSubmissionService.Submit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Câu trả lời của form CRM (Phase F1c): admin và marketing thấy hết, sales chỉ thấy khách trong phạm vi, tóm tắt không rò câu
 * trả lời của người khác, CSV che email/SĐT trừ admin và ghi nhật ký.
 *
 * <p>Dùng nước CL và PE vì không lớp test nào khác gán vùng cho hai nước này (DB dùng chung, chia vùng chọn người ít việc nhất).</p>
 */
@SpringBootTest(properties = {"app.crm.scope-enabled=true", "app.crm.forms.enabled=true"})
@ActiveProfiles("test")
class CrmFormResponseIT extends CrmScopeTestSupport {

    @Autowired CrmFormService formService;
    @Autowired CrmFormSubmissionService submitService;
    @Autowired CrmFormResponseService responses;
    @MockBean EmailService emailService;

    private final java.util.List<Integer> formIds = new java.util.ArrayList<>();

    @AfterEach
    void removeForms() {
        for (Integer id : formIds) {
            jdbc.update("DELETE FROM crm_form_submissions WHERE form_id = ?", id);
            jdbc.update("DELETE FROM crm_forms WHERE id = ?", id);
        }
        formIds.clear();
    }

    private static List<Field> fields() {
        return List.of(
                new Field("name", Type.SHORT_TEXT, "Họ tên", null, true, Target.CONTACT_NAME, List.of()),
                new Field("email", Type.EMAIL, "Email", null, true, Target.EMAIL, List.of()),
                new Field("phone", Type.PHONE, "SĐT", null, false, Target.PHONE, List.of()),
                new Field("country", Type.COUNTRY, "Nước", null, true, Target.COUNTRY, List.of()),
                new Field("plan", Type.SINGLE_CHOICE, "Gói quan tâm", null, false, null, List.of(new Option("a", "Starter"), new Option("b", "Pro"))),
                new Field("size", Type.NUMBER, "Số học viên", null, false, null, List.of()),
                new Field("note", Type.LONG_TEXT, "Ghi chú", null, false, null, List.of()));
    }

    private FormView form(User actor) {
        FormView created = formService.create(new SaveRequest(null, null, "vi", "Khảo sát " + uid(), null, fields(), null, null, null, null,
                null, null, null, null, null, null, null, null, null, null), actor.getId());
        formIds.add(created.id());
        return formService.publish(created.id(), actor.getId());
    }

    private void answer(FormView f, String country, String name, String plan, String size, String note) {
        Map<String, Object> a = new HashMap<>(Map.of("name", name, "email", "resp-" + uid() + "@example.com", "country", country,
                "phone", "0912345678", "plan", plan, "size", size));
        if (note != null) a.put("note", note);
        submitService.submit(f.slug(), new Submit(a, "idem-" + uid() + uid(), null, null));
    }

    @Test
    @DisplayName("Admin và marketing thấy mọi câu trả lời; sales chỉ thấy khách trong phạm vi; tóm tắt của sales chỉ tính phần của mình")
    void whoSeesWhat() {
        User admin = user("Admin form", UserRole.SYSTEM_ADMIN);
        User marketing = user("Marketing form", UserRole.SYSTEM_MARKETING);
        User repCl = user("Rep CL", UserRole.SYSTEM_SALES);
        User repPe = user("Rep PE", UserRole.SYSTEM_SALES);
        User repNone = user("Rep không vùng", UserRole.SYSTEM_SALES);
        territory(repCl, "CL", UserRole.SYSTEM_SALES, false);
        territory(repPe, "PE", UserRole.SYSTEM_SALES, false);
        FormView f = form(admin);

        answer(f, "CL", "Khách Chile", "a", "10", "ghi chú riêng của Chile");
        answer(f, "CL", "Khách Chile hai", "b", "30", null);
        answer(f, "PE", "Khách Peru", "b", "50", "ghi chú riêng của Peru");

        assertEquals(3, responses.page(f.id(), 0, 25, admin).total());
        assertEquals(3, responses.page(f.id(), 0, 25, marketing).total(), "marketing thấy mọi câu trả lời, không theo vùng");
        var cl = responses.page(f.id(), 0, 25, repCl);
        assertEquals(2, cl.total());
        assertEquals(1, responses.page(f.id(), 0, 25, repPe).total());
        assertEquals(0, responses.page(f.id(), 0, 25, repNone).total());

        var summaryCl = responses.summary(f.id(), repCl);
        assertEquals(2, summaryCl.total());
        var size = summaryCl.fields().stream().filter(x -> x.key().equals("size")).findFirst().orElseThrow();
        assertEquals(2, size.answered());
        assertEquals(0, new java.math.BigDecimal("10").compareTo(size.min()));
        assertEquals(0, new java.math.BigDecimal("30").compareTo(size.max()));
        assertEquals(0, new java.math.BigDecimal("20").compareTo(size.average()));
        var notes = summaryCl.fields().stream().filter(x -> x.key().equals("note")).findFirst().orElseThrow().latest();
        assertTrue(notes.stream().noneMatch(n -> n.contains("Peru")), "ghi chú của khách ngoài phạm vi không lọt vào tóm tắt của sales");
        assertTrue(notes.stream().anyMatch(n -> n.contains("Chile")));
        var plan = summaryCl.fields().stream().filter(x -> x.key().equals("plan")).findFirst().orElseThrow();
        assertEquals(List.of("Starter", "Pro"), plan.counts().stream().map(CrmFormResponseService.Count::label).sorted((a, b) -> a.equals("Starter") ? -1 : 1).toList());
        assertEquals(3, responses.summary(f.id(), admin).total());
        assertEquals(30, responses.summary(f.id(), admin).perDay().size());
        assertEquals(3, responses.summary(f.id(), admin).perDay().get(29).count(), "cả ba lượt điền hôm nay");

        var briefsCl = responses.answerableForms(repCl);
        assertEquals(2, briefsCl.stream().filter(b -> b.id().equals(f.id())).findFirst().orElseThrow().submissionCount());
        assertFalse(responses.answerableForms(repNone).stream().anyMatch(b -> b.id().equals(f.id())), "sales không có khách nào trong form thì form không hiện");
        assertTrue(responses.answerableForms(marketing).stream().anyMatch(b -> b.id().equals(f.id())));
    }

    @Test
    @DisplayName("CSV: marketing nhận email và SĐT đã che, admin nhận đầy đủ; ô bắt đầu bằng = được chèn dấu nháy; mỗi lần tải có nhật ký")
    void csvMasksAndLogs() {
        User admin = user("Admin csv", UserRole.SYSTEM_ADMIN);
        User marketing = user("Marketing csv", UserRole.SYSTEM_MARKETING);
        FormView f = form(admin);
        String email = "csv-" + uid() + "@example.com";
        submitService.submit(f.slug(), new Submit(Map.of("name", "=HYPERLINK(\"http://x\")", "email", email, "country", "CL", "phone", "0912345678"),
                "idem-" + uid() + uid(), null, null));

        String masked = responses.csv(f.id(), marketing);
        assertTrue(masked.startsWith("﻿\"submitted_at\",\"contact_id\",\"Họ tên\""));
        assertFalse(masked.contains(email), "marketing không nhận email đầy đủ");
        assertFalse(masked.contains("0912345678"));
        assertTrue(masked.contains("\"'=HYPERLINK("), "ô bắt đầu bằng = bị vô hiệu hoá công thức");

        String full = responses.csv(f.id(), admin);
        assertTrue(full.contains(email));
        assertTrue(full.contains("0912345678"));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM crm_audit_events WHERE action = 'CONTACTS_EXPORT_MASKED' AND actor_user_id = ?", Integer.class, marketing.getId()));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM crm_audit_events WHERE action = 'CONTACTS_EXPORT' AND actor_user_id = ?", Integer.class, admin.getId()));
    }

    @Test
    @DisplayName("Form không tồn tại trả 404; số câu hỏi đã xoá khỏi form không làm hỏng tóm tắt; câu trả lời đã xoá GDPR hiện là đã xoá")
    void edgeCases() {
        User admin = user("Admin edge", UserRole.SYSTEM_ADMIN);
        assertThrows(ResourceNotFoundException.class, () -> responses.page(999_999, 0, 25, admin));
        FormView f = form(admin);
        answer(f, "CL", "Khách", "a", "5", "xin chào");
        List<Field> fewer = fields().subList(0, 4);
        formService.update(f.id(), new SaveRequest(null, null, null, null, null, fewer, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null), admin.getId());
        var s = responses.summary(f.id(), admin);
        assertEquals(1, s.total());
        assertTrue(s.fields().stream().noneMatch(x -> x.key().equals("size")), "câu hỏi đã xoá không vào tóm tắt");
        assertEquals(7, responses.page(f.id(), 0, 25, admin).items().get(0).answers().size(), "câu trả lời cũ vẫn đủ trong danh sách");

        Integer contactId = responses.page(f.id(), 0, 25, admin).items().get(0).contactId();
        jdbc.update("UPDATE crm_form_submissions SET answers = '[]', erased_at = now() WHERE contact_id = ?", contactId);
        var erased = responses.page(f.id(), 0, 25, admin).items().get(0);
        assertTrue(erased.erased());
        assertTrue(erased.answers().isEmpty());
    }
}
