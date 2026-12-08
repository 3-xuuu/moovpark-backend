package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Câu hỏi của form CRM: kiểm định nghĩa lúc lưu và kiểm câu trả lời lúc người điền gửi (Phase F).
 *
 * <p>WHY câu trả lời là ảnh chụp tự mô tả {@code [{key,label,type,value,text}]}: marketing sửa form sau khi đã có người điền
 * (đổi nhãn, xoá câu hỏi). Nếu câu trả lời chỉ giữ key thì câu cũ mất nghĩa. Mỗi câu hỏi có {@code key} bất biến và mỗi lựa chọn
 * có {@code id} bất biến; loại câu hỏi không đổi được khi đã có câu trả lời.</p>
 */
public final class CrmFormFields {

    public static final int MAX_FIELDS = 50;
    public static final int MAX_OPTIONS = 50;
    static final int SHORT_MAX = 500;
    static final int LONG_MAX = 5000;
    private static final Pattern KEY = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{0,39}$");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s,;<>\"@]+@[^\\s,;<>\"@]+\\.[^\\s,;<>\"@]+$");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public enum Type { SHORT_TEXT, LONG_TEXT, EMAIL, PHONE, NUMBER, DATE, SINGLE_CHOICE, MULTI_CHOICE, COUNTRY, CONSENT, SECTION }

    /** Đích câu trả lời trong hồ sơ khách. */
    public enum Target { EMAIL, CONTACT_NAME, CENTER_NAME, PHONE, COUNTRY, PROVINCE }

    public record Option(String id, String label) {
    }

    public record Field(String key, Type type, String label, String help, boolean required, Target map, List<Option> options) {
    }

    /** Một câu trả lời đã kiểm, dạng lưu. {@code value}: chuỗi, "true"/"false", hoặc danh sách id; {@code text}: chữ đọc được. */
    public record Answer(String key, String label, Type type, Object value, String text) {
    }

    /** Kết quả kiểm: câu trả lời để lưu, các giá trị map vào khách, ô đồng ý. */
    public record Validated(List<Answer> answers, Map<Target, String> mapped, boolean consent) {
    }

    private CrmFormFields() {
    }

    // ───────────────────────── JSON ─────────────────────────

    public static List<Field> parse(String json) {
        try {
            return MAPPER.readValue(json == null || json.isBlank() ? "[]" : json, new TypeReference<List<Field>>() { });
        } catch (JsonProcessingException e) {
            throw new BusinessException("CRM_FORM_FIELDS_INVALID", "Danh sách câu hỏi không đọc được");
        }
    }

    public static String toJson(List<Field> fields) {
        try {
            return MAPPER.writeValueAsString(fields);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String answersJson(List<Answer> answers) {
        try {
            return MAPPER.writeValueAsString(answers);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    // ───────────────────────── định nghĩa ─────────────────────────

    /**
     * Kiểm danh sách câu hỏi. {@code emailRequired}: form sự kiện bắt buộc có email (vé và thư nhắc đi bằng email).
     * Luôn cần cách nhận diện khách: một câu hỏi map vào email hoặc SĐT.
     */
    public static List<Field> validateDefinition(List<Field> fields, boolean emailRequired) {
        if (fields == null) fields = List.of();
        if (fields.size() > MAX_FIELDS) throw bad("Tối đa " + MAX_FIELDS + " câu hỏi");
        Set<String> keys = new HashSet<>();
        Set<Target> maps = new HashSet<>();
        boolean consent = false;
        boolean email = false;
        boolean emailMandatory = false;
        boolean phone = false;
        List<Field> clean = new ArrayList<>();
        for (Field f : fields) {
            if (f == null || f.key() == null || !KEY.matcher(f.key()).matches()) throw bad("Mã câu hỏi không hợp lệ");
            if (!keys.add(f.key())) throw bad("Trùng mã câu hỏi: " + f.key());
            if (f.type() == null) throw bad("Thiếu loại câu hỏi: " + f.key());
            String label = f.label() == null ? "" : f.label().trim();
            if (label.isEmpty() || label.length() > 300) throw bad("Nhãn câu hỏi phải từ 1 đến 300 ký tự: " + f.key());
            String help = f.help() == null || f.help().isBlank() ? null : f.help().trim();
            if (help != null && help.length() > 1000) throw bad("Ghi chú câu hỏi tối đa 1000 ký tự: " + f.key());

            List<Option> options = List.of();
            boolean choice = f.type() == Type.SINGLE_CHOICE || f.type() == Type.MULTI_CHOICE;
            if (choice) {
                options = cleanOptions(f);
            } else if (f.options() != null && !f.options().isEmpty()) {
                throw bad("Chỉ câu hỏi lựa chọn mới có danh sách lựa chọn: " + f.key());
            }
            if (f.type() == Type.CONSENT) {
                if (consent) throw bad("Chỉ một ô đồng ý nhận tin trong một form");
                if (f.required()) throw bad("Ô đồng ý nhận tin không được bắt buộc: đồng ý không thể ép buộc");
                consent = true;
            }
            if (f.type() == Type.SECTION && (f.required() || f.map() != null)) throw bad("Đoạn chữ không có câu trả lời");
            if (f.map() != null) {
                checkMap(f);
                if (!maps.add(f.map())) throw bad("Hai câu hỏi cùng map vào " + f.map());
                if (f.map() == Target.EMAIL) {
                    email = true;
                    emailMandatory = f.required();
                }
                if (f.map() == Target.PHONE) phone = true;
            }
            clean.add(new Field(f.key(), f.type(), label, help, f.required(), f.map(), options));
        }
        if (!email && !phone) throw new BusinessException("CRM_FORM_IDENTITY_REQUIRED", "Form cần một câu hỏi email hoặc số điện thoại để nhận diện khách");
        if (emailRequired && !(email && emailMandatory)) {
            throw new BusinessException("CRM_FORM_IDENTITY_REQUIRED", "Form này bắt buộc email: cần câu hỏi email và đặt là bắt buộc");
        }
        return clean;
    }

    private static List<Option> cleanOptions(Field f) {
        List<Option> in = f.options() == null ? List.of() : f.options();
        if (in.isEmpty() || in.size() > MAX_OPTIONS) throw bad("Câu hỏi lựa chọn cần từ 1 đến " + MAX_OPTIONS + " lựa chọn: " + f.key());
        Set<String> ids = new HashSet<>();
        List<Option> out = new ArrayList<>();
        for (Option o : in) {
            if (o == null || o.id() == null || !KEY.matcher(o.id()).matches()) throw bad("Mã lựa chọn không hợp lệ: " + f.key());
            if (!ids.add(o.id())) throw bad("Trùng mã lựa chọn: " + f.key());
            String label = o.label() == null ? "" : o.label().trim();
            if (label.isEmpty() || label.length() > 200) throw bad("Nhãn lựa chọn phải từ 1 đến 200 ký tự: " + f.key());
            out.add(new Option(o.id(), label));
        }
        return out;
    }

    private static void checkMap(Field f) {
        boolean ok = switch (f.map()) {
            case EMAIL -> f.type() == Type.EMAIL;
            case PHONE -> f.type() == Type.PHONE;
            case COUNTRY -> f.type() == Type.COUNTRY || f.type() == Type.SHORT_TEXT;
            case CONTACT_NAME, CENTER_NAME, PROVINCE -> f.type() == Type.SHORT_TEXT;
        };
        if (!ok) throw bad("Câu hỏi " + f.key() + " không map được vào " + f.map());
    }

    /** Khi đã có câu trả lời: không đổi loại câu hỏi đang có (xoá được, thêm được). */
    public static void requireTypesUnchanged(List<Field> before, List<Field> after) {
        Map<String, Type> old = new LinkedHashMap<>();
        before.forEach(f -> old.put(f.key(), f.type()));
        for (Field f : after) {
            Type was = old.get(f.key());
            if (was != null && was != f.type()) {
                throw new BusinessException("CRM_FORM_FIELD_TYPE_LOCKED", "Không đổi được loại câu hỏi đã có người trả lời: " + f.key());
            }
        }
    }

    // ───────────────────────── câu trả lời ─────────────────────────

    /**
     * Kiểm câu trả lời theo định nghĩa. Khoá lạ bị bỏ. Lỗi theo từng câu hỏi gom lại và ném một lần
     * ({@code fieldErrors}: key → mã lỗi) để web tô đỏ đúng ô.
     */
    public static Validated validateAnswers(List<Field> fields, Map<String, Object> raw, boolean emailRequired) {
        Map<String, Object> in = raw == null ? Map.of() : raw;
        Map<String, String> errors = new LinkedHashMap<>();
        List<Answer> answers = new ArrayList<>();
        Map<Target, String> mapped = new LinkedHashMap<>();
        boolean consent = false;
        for (Field f : fields) {
            if (f.type() == Type.SECTION) continue;
            Object value = in.get(f.key());
            try {
                Answer a = answer(f, value);
                if (a == null) {
                    if (f.required()) errors.put(f.key(), "REQUIRED");
                    continue;
                }
                answers.add(a);
                if (f.type() == Type.CONSENT) consent = Boolean.TRUE.equals(a.value());
                if (f.map() != null) mapped.put(f.map(), f.type() == Type.COUNTRY ? String.valueOf(a.value()) : a.text());
            } catch (IllegalArgumentException invalid) {
                errors.put(f.key(), invalid.getMessage());
            }
        }
        if (errors.isEmpty()) {
            boolean hasEmail = mapped.containsKey(Target.EMAIL);
            boolean hasPhone = mapped.containsKey(Target.PHONE);
            if (!hasEmail && !(hasPhone && !emailRequired)) {
                String key = fields.stream().filter(f -> f.map() == Target.EMAIL).map(Field::key).findFirst()
                        .orElseGet(() -> fields.stream().filter(f -> f.map() == Target.PHONE).map(Field::key).findFirst().orElse("_"));
                errors.put(key, "IDENTITY_REQUIRED");
            }
        }
        if (!errors.isEmpty()) {
            throw new BusinessException("CRM_FORM_ANSWERS_INVALID", "Một số câu trả lời chưa hợp lệ", Map.of("fieldErrors", errors));
        }
        return new Validated(answers, mapped, consent);
    }

    /** null = để trống. Ném {@link IllegalArgumentException} với mã lỗi ngắn khi sai. */
    private static Answer answer(Field f, Object value) {
        switch (f.type()) {
            case CONSENT -> {
                if (value == null) return null;
                boolean ticked = value instanceof Boolean b ? b : "true".equalsIgnoreCase(String.valueOf(value));
                return ticked ? new Answer(f.key(), f.label(), f.type(), Boolean.TRUE, "Yes") : null;
            }
            case MULTI_CHOICE -> {
                List<String> ids = new ArrayList<>();
                if (value instanceof List<?> list) {
                    for (Object o : list) if (o != null && !String.valueOf(o).isBlank()) ids.add(String.valueOf(o).trim());
                } else if (value != null && !String.valueOf(value).isBlank()) {
                    ids.add(String.valueOf(value).trim());
                }
                if (ids.isEmpty()) return null;
                if (new HashSet<>(ids).size() != ids.size()) throw new IllegalArgumentException("INVALID");
                List<String> labels = new ArrayList<>();
                for (String id : ids) labels.add(optionLabel(f, id));
                return new Answer(f.key(), f.label(), f.type(), List.copyOf(ids), String.join(", ", labels));
            }
            default -> {
            }
        }
        String s = value == null ? "" : String.valueOf(value).trim();
        if (s.isEmpty()) return null;
        switch (f.type()) {
            case SHORT_TEXT -> {
                if (s.length() > SHORT_MAX) throw new IllegalArgumentException("TOO_LONG");
                return new Answer(f.key(), f.label(), f.type(), s, s);
            }
            case LONG_TEXT -> {
                if (s.length() > LONG_MAX) throw new IllegalArgumentException("TOO_LONG");
                return new Answer(f.key(), f.label(), f.type(), s, s);
            }
            case EMAIL -> {
                String e = s.toLowerCase(Locale.ROOT);
                if (e.length() > 254 || !EMAIL.matcher(e).matches()) throw new IllegalArgumentException("INVALID_EMAIL");
                return new Answer(f.key(), f.label(), f.type(), e, e);
            }
            case PHONE -> {
                int digits = s.replaceAll("\\D", "").length();
                if (s.length() > 40 || digits < 6 || digits > 15) throw new IllegalArgumentException("INVALID_PHONE");
                return new Answer(f.key(), f.label(), f.type(), s, s);
            }
            case NUMBER -> {
                try {
                    BigDecimal n = new BigDecimal(s.replace(",", "."));
                    if (n.abs().compareTo(new BigDecimal("1000000000000")) > 0) throw new IllegalArgumentException("INVALID_NUMBER");
                    return new Answer(f.key(), f.label(), f.type(), n.stripTrailingZeros().toPlainString(), n.stripTrailingZeros().toPlainString());
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("INVALID_NUMBER");
                }
            }
            case DATE -> {
                try {
                    LocalDate d = LocalDate.parse(s);
                    return new Answer(f.key(), f.label(), f.type(), d.toString(), d.toString());
                } catch (RuntimeException e) {
                    throw new IllegalArgumentException("INVALID_DATE");
                }
            }
            case SINGLE_CHOICE -> {
                return new Answer(f.key(), f.label(), f.type(), s, optionLabel(f, s));
            }
            case COUNTRY -> {
                String cc = CrmCountries.normalize(s);
                if (cc == null) throw new IllegalArgumentException("INVALID_COUNTRY");
                return new Answer(f.key(), f.label(), f.type(), cc, cc);
            }
            default -> throw new IllegalArgumentException("INVALID");
        }
    }

    private static String optionLabel(Field f, String id) {
        return f.options().stream().filter(o -> o.id().equals(id)).map(Option::label).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("INVALID_OPTION"));
    }

    private static BusinessException bad(String message) {
        return new BusinessException("CRM_FORM_FIELDS_INVALID", message);
    }
}
