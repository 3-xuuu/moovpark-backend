package com.moovpark.moovparkbackend.security;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Đợt E MỤC 1 — sinh 1 instance "đủ khớp @Valid" (không rỗng/null những field
 * {@code @NotNull}/{@code @NotBlank}) cho BẤT KỲ DTO request nào bằng reflection,
 * KHÔNG cần biết trước cấu trúc từng class.
 *
 * <p>WHY cần: contract test MỤC 1 chủ động "KHÔNG gửi body hợp lệ" theo nghĩa
 * KHÔNG lo dữ liệu nghiệp vụ đúng (không tra cứu id thật, không setup state thật)
 * — mục tiêu CHỈ là bài kiểm tra tầng phân quyền, không phải tầng nghiệp vụ. Nhưng
 * "{}" (JSON rỗng) sẽ bị {@code @Valid} chặn ở bước resolve argument, ném
 * {@code MethodArgumentNotValidException} → 400 TRƯỚC KHI {@code @PreAuthorize}
 * (method-level) kịp chạy — che mất tín hiệu phân quyền y hệt lỗi đã gặp khi viết
 * {@code Muc0RemainingGapsIT.sendWebMessage} (xem ROLE-FIX-LOG.md). Cách né: điền
 * mọi field bằng giá trị "vô hại nhưng không null/không rỗng" — đủ qua
 * {@code @NotNull}/{@code @NotBlank}/{@code @Positive} kiểu constraint phổ biến,
 * KHÔNG cần đúng nghĩa nghiệp vụ (nghiệp vụ vẫn fail sau đó — 400/404/409/500 —
 * đúng như dự kiến, miễn KHÔNG phải 403 khi vai trò đúng).</p>
 *
 * <p>Hỗ trợ record (constructor chuẩn qua {@link RecordComponent}) và class thường
 * (constructor rỗng + set field qua reflection, bỏ qua field {@code final}/
 * {@code static}). Không đảm bảo mọi constraint phức tạp (regex tuỳ biến,
 * cross-field validator) — những DTO đó có thể vẫn ra 400 dù role đúng; chấp nhận
 * được vì mục tiêu là "không phải 403", không phải "phải 2xx".</p>
 */
final class DummyBodyFactory {

    private DummyBodyFactory() {}

    static Object create(Class<?> type) {
        return create(type, new IdentityHashMap<>());
    }

    private static Object create(Class<?> type, Map<Class<?>, Boolean> inProgress) {
        if (inProgress.containsKey(type)) {
            // Self-referencing / cyclic DTO — tránh đệ quy vô hạn, trả null cho nhánh này.
            return null;
        }
        inProgress.put(type, Boolean.TRUE);
        try {
            if (type.isRecord()) {
                return createRecord(type, inProgress);
            }
            return createBean(type, inProgress);
        } finally {
            inProgress.remove(type);
        }
    }

    private static Object createRecord(Class<?> type, Map<Class<?>, Boolean> inProgress) {
        RecordComponent[] components = type.getRecordComponents();
        Class<?>[] paramTypes = new Class<?>[components.length];
        Object[] args = new Object[components.length];
        for (int i = 0; i < components.length; i++) {
            paramTypes[i] = components[i].getType();
            args[i] = dummyValue(components[i].getType(), components[i].getGenericType(), inProgress);
        }
        try {
            Constructor<?> ctor = type.getDeclaredConstructor(paramTypes);
            ctor.setAccessible(true);
            return ctor.newInstance(args);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static Object createBean(Class<?> type, Map<Class<?>, Boolean> inProgress) {
        Object instance;
        try {
            Constructor<?> ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            instance = ctor.newInstance();
        } catch (ReflectiveOperationException e) {
            // Không có constructor rỗng (Lombok @Builder-only, v.v.) — bỏ qua, test sẽ
            // gửi "{}" cho DTO này (chấp nhận rủi ro 400 che tín hiệu, ghi nhận riêng).
            return null;
        }
        for (Field field : allFields(type)) {
            if (java.lang.reflect.Modifier.isStatic(field.getModifiers())
                    || java.lang.reflect.Modifier.isFinal(field.getModifiers())) {
                continue;
            }
            field.setAccessible(true);
            try {
                field.set(instance, dummyValue(field.getType(), field.getGenericType(), inProgress));
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Field không set được (module hệ thống, v.v.) — bỏ qua field đó.
            }
        }
        return instance;
    }

    private static List<Field> allFields(Class<?> type) {
        List<Field> fields = new ArrayList<>();
        Class<?> c = type;
        while (c != null && c != Object.class) {
            fields.addAll(List.of(c.getDeclaredFields()));
            c = c.getSuperclass();
        }
        return fields;
    }

    private static Object dummyValue(Class<?> type, java.lang.reflect.Type genericType,
            Map<Class<?>, Boolean> inProgress) {
        if (type == String.class) return "test";
        if (type == Integer.class || type == int.class) return 1;
        if (type == Long.class || type == long.class) return 1L;
        if (type == Short.class || type == short.class) return (short) 1;
        if (type == Double.class || type == double.class) return 1.0;
        if (type == Float.class || type == float.class) return 1.0f;
        if (type == Boolean.class || type == boolean.class) return Boolean.TRUE;
        if (type == BigDecimal.class) return BigDecimal.ONE;
        if (type == UUID.class) return UUID.randomUUID();
        if (type == LocalDate.class) return LocalDate.now();
        if (type == LocalDateTime.class) return LocalDateTime.now();
        if (type == Instant.class) return Instant.now();
        if (type.isEnum()) {
            Object[] constants = type.getEnumConstants();
            return constants.length > 0 ? constants[0] : null;
        }
        if (List.class.isAssignableFrom(type)) {
            return emptyOrSingleton(genericType, inProgress, ArrayList::new);
        }
        if (Set.class.isAssignableFrom(type)) {
            return emptyOrSingleton(genericType, inProgress, HashSet::new);
        }
        if (Map.class.isAssignableFrom(type)) {
            return new HashMap<>();
        }
        if (type.isArray()) {
            return java.lang.reflect.Array.newInstance(type.getComponentType(), 0);
        }
        if (type.isInterface() || java.lang.reflect.Modifier.isAbstract(type.getModifiers())) {
            // MultipartFile và các interface khác không dựng được — để null, DTO có field
            // này thường KHÔNG bắt buộc (attachment tuỳ chọn) hoặc endpoint là multipart
            // (không đi qua @RequestBody JSON, không thuộc phạm vi factory này).
            return null;
        }
        if (type.getPackageName().startsWith("com.moovpark")) {
            // DTO/record lồng nhau trong domain — đệ quy dựng tiếp.
            return create(type, inProgress);
        }
        // Kiểu lạ không nhận diện được (java.time khác, custom value type bên thứ 3...) — null.
        return null;
    }

    private static Object emptyOrSingleton(java.lang.reflect.Type genericType,
            Map<Class<?>, Boolean> inProgress, java.util.function.Supplier<java.util.Collection<Object>> factory) {
        java.util.Collection<Object> collection = factory.get();
        if (genericType instanceof java.lang.reflect.ParameterizedType pt) {
            java.lang.reflect.Type arg = pt.getActualTypeArguments()[0];
            if (arg instanceof Class<?> elementType) {
                Object element = dummyValue(elementType, elementType, inProgress);
                if (element != null) collection.add(element);
            }
        }
        return collection;
    }
}
