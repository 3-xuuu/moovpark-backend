package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.services.crm.CrmFormFields.Field;
import com.moovpark.moovparkbackend.services.crm.CrmFormFields.Option;
import com.moovpark.moovparkbackend.services.crm.CrmFormFields.Target;
import com.moovpark.moovparkbackend.services.crm.CrmFormFields.Type;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Định nghĩa câu hỏi và kiểm câu trả lời của form CRM (Phase F). */
class CrmFormFieldsTest {

    private static Field f(String key, Type type, boolean required, Target map) {
        return new Field(key, type, "Câu " + key, null, required, map, List.of());
    }

    private static List<Field> base() {
        return new ArrayList<>(List.of(f("name", Type.SHORT_TEXT, true, Target.CONTACT_NAME), f("email", Type.EMAIL, false, Target.EMAIL),
                f("phone", Type.PHONE, false, Target.PHONE)));
    }

    private static String code(Runnable call) {
        return assertThrows(BusinessException.class, call::run).getErrorCode();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> fieldErrors(Runnable call) {
        return (Map<String, String>) assertThrows(BusinessException.class, call::run).getProperties().get("fieldErrors");
    }

    @Test
    @DisplayName("Định nghĩa: cần câu hỏi email hoặc SĐT; form bắt buộc email thì email phải bắt buộc")
    void definitionNeedsIdentity() {
        assertEquals(3, CrmFormFields.validateDefinition(base(), false).size());
        assertEquals("CRM_FORM_IDENTITY_REQUIRED", code(() -> CrmFormFields.validateDefinition(List.of(f("name", Type.SHORT_TEXT, true, Target.CONTACT_NAME)), false)));
        assertEquals("CRM_FORM_IDENTITY_REQUIRED", code(() -> CrmFormFields.validateDefinition(base(), true)), "email chưa bắt buộc");
        List<Field> strict = base();
        strict.set(1, f("email", Type.EMAIL, true, Target.EMAIL));
        assertEquals(3, CrmFormFields.validateDefinition(strict, true).size());
        assertEquals(1, CrmFormFields.validateDefinition(List.of(f("phone", Type.PHONE, true, Target.PHONE)), false).size(), "chỉ SĐT cũng nhận diện được");
    }

    @Test
    @DisplayName("Định nghĩa: mã trùng, map sai loại, hai câu cùng map, quá 50 câu, lựa chọn sai, đồng ý bắt buộc đều bị từ chối")
    void definitionRejectsBadFields() {
        List<Field> dupKey = base();
        dupKey.add(f("name", Type.SHORT_TEXT, false, null));
        assertEquals("CRM_FORM_FIELDS_INVALID", code(() -> CrmFormFields.validateDefinition(dupKey, false)));

        List<Field> wrongMap = base();
        wrongMap.add(f("x", Type.NUMBER, false, Target.PROVINCE));
        assertEquals("CRM_FORM_FIELDS_INVALID", code(() -> CrmFormFields.validateDefinition(wrongMap, false)));

        List<Field> twoMaps = base();
        twoMaps.add(f("name2", Type.SHORT_TEXT, false, Target.CONTACT_NAME));
        assertEquals("CRM_FORM_FIELDS_INVALID", code(() -> CrmFormFields.validateDefinition(twoMaps, false)));

        List<Field> many = new ArrayList<>();
        for (int i = 0; i <= CrmFormFields.MAX_FIELDS; i++) many.add(f("q" + i, Type.SHORT_TEXT, false, null));
        assertEquals("CRM_FORM_FIELDS_INVALID", code(() -> CrmFormFields.validateDefinition(many, false)));

        List<Field> noOptions = base();
        noOptions.add(f("pick", Type.SINGLE_CHOICE, false, null));
        assertEquals("CRM_FORM_FIELDS_INVALID", code(() -> CrmFormFields.validateDefinition(noOptions, false)));

        List<Field> dupOption = base();
        dupOption.add(new Field("pick", Type.SINGLE_CHOICE, "Chọn", null, false, null, List.of(new Option("a", "A"), new Option("a", "B"))));
        assertEquals("CRM_FORM_FIELDS_INVALID", code(() -> CrmFormFields.validateDefinition(dupOption, false)));

        List<Field> consentRequired = base();
        consentRequired.add(f("ok", Type.CONSENT, true, null));
        assertEquals("CRM_FORM_FIELDS_INVALID", code(() -> CrmFormFields.validateDefinition(consentRequired, false)));
    }

    @Test
    @DisplayName("Đã có câu trả lời: không đổi loại câu hỏi, nhưng thêm và xoá câu hỏi được")
    void typesLockedAfterAnswers() {
        List<Field> before = base();
        List<Field> changed = base();
        changed.set(0, f("name", Type.LONG_TEXT, true, null));
        assertEquals("CRM_FORM_FIELD_TYPE_LOCKED", code(() -> CrmFormFields.requireTypesUnchanged(before, changed)));
        List<Field> added = base();
        added.add(f("extra", Type.NUMBER, false, null));
        CrmFormFields.requireTypesUnchanged(before, added);
        CrmFormFields.requireTypesUnchanged(before, before.subList(0, 2));
    }

    @Test
    @DisplayName("Câu trả lời hợp lệ: chuẩn hoá email, map vào khách, lưu nhãn đọc được của lựa chọn, bỏ khoá lạ")
    void validAnswersAreNormalizedAndMapped() {
        List<Field> fields = base();
        fields.add(new Field("plan", Type.SINGLE_CHOICE, "Gói", null, false, null, List.of(new Option("a", "Starter"), new Option("b", "Pro"))));
        fields.add(new Field("tools", Type.MULTI_CHOICE, "Công cụ", null, false, null, List.of(new Option("x", "Zalo"), new Option("y", "Excel"))));
        fields.add(f("country", Type.COUNTRY, false, Target.COUNTRY));
        fields.add(f("ok", Type.CONSENT, false, null));
        fields.add(f("size", Type.NUMBER, false, null));

        var v = CrmFormFields.validateAnswers(fields, Map.of("name", " Chị Mai ", "email", "MAI@Example.COM", "plan", "b",
                "tools", List.of("x", "y"), "country", "vn", "ok", true, "size", "12,5", "ignored", "x"), false);

        assertEquals("mai@example.com", v.mapped().get(Target.EMAIL));
        assertEquals("Chị Mai", v.mapped().get(Target.CONTACT_NAME));
        assertEquals("VN", v.mapped().get(Target.COUNTRY));
        assertTrue(v.consent());
        assertEquals("Pro", v.answers().stream().filter(a -> a.key().equals("plan")).findFirst().orElseThrow().text());
        assertEquals("Zalo, Excel", v.answers().stream().filter(a -> a.key().equals("tools")).findFirst().orElseThrow().text());
        assertEquals("12.5", v.answers().stream().filter(a -> a.key().equals("size")).findFirst().orElseThrow().text());
        assertTrue(v.answers().stream().noneMatch(a -> a.key().equals("ignored")));
    }

    @Test
    @DisplayName("Câu trả lời sai: lỗi gom theo từng câu hỏi; thiếu cả email lẫn SĐT báo IDENTITY_REQUIRED; form bắt buộc email không nhận chỉ SĐT")
    void invalidAnswersReportPerField() {
        List<Field> fields = base();
        fields.add(new Field("plan", Type.SINGLE_CHOICE, "Gói", null, false, null, List.of(new Option("a", "Starter"))));

        var errors = fieldErrors(() -> CrmFormFields.validateAnswers(fields, Map.of("email", "không-phải-email", "plan", "zzz"), false));
        assertEquals("REQUIRED", errors.get("name"));
        assertEquals("INVALID_EMAIL", errors.get("email"));
        assertEquals("INVALID_OPTION", errors.get("plan"));

        var identity = fieldErrors(() -> CrmFormFields.validateAnswers(fields, Map.of("name", "A"), false));
        assertEquals("IDENTITY_REQUIRED", identity.values().iterator().next());

        assertEquals(Map.of("email", "IDENTITY_REQUIRED"), fieldErrors(() -> CrmFormFields.validateAnswers(fields, Map.of("name", "A", "phone", "0901234567"), true)));
        assertEquals("0901234567", CrmFormFields.validateAnswers(fields, Map.of("name", "A", "phone", "0901234567"), false).mapped().get(Target.PHONE));
        assertEquals("INVALID_PHONE", fieldErrors(() -> CrmFormFields.validateAnswers(fields, Map.of("name", "A", "phone", "12"), false)).get("phone"));
    }

    @Test
    @DisplayName("JSON: đọc ghi một vòng giữ nguyên danh sách câu hỏi")
    void jsonRoundTrip() {
        List<Field> fields = CrmFormFields.validateDefinition(base(), false);
        assertEquals(fields, CrmFormFields.parse(CrmFormFields.toJson(fields)));
        assertEquals("CRM_FORM_FIELDS_INVALID", code(() -> CrmFormFields.parse("không phải json")));
    }
}
