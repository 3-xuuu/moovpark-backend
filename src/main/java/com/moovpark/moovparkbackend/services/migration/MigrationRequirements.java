package com.moovpark.moovparkbackend.services.migration;

import java.util.List;
import java.util.Map;

/**
 * Thông tin MỖI loại dữ liệu cần có (và nên có) — nguồn chuẩn để FE đánh dấu trường bắt buộc ở bước khớp cột.
 *
 * <p>Mỗi luật là "chỉ cần MỘT trong các trường {@code anyOf}" (vd SĐT hoặc email phụ huynh). {@code required} = thiếu thì dòng báo lỗi;
 * {@code !required} (nên có) = BE chỉ đòi khi phải TẠO MỚI (vd tên phụ huynh: nếu SĐT/email khớp phụ huynh có sẵn thì không cần).
 *
 * <p>Bảng này phải khớp {@link MigrationEngine}: {@code MigrationRequirementsTest} bỏ lần lượt từng nhóm trường khỏi một dòng hợp lệ
 * và đòi engine báo lỗi đúng như bảng nói. FE còn một bản sao (migration/_components/mapping-utils.ts) để kiểm theo từng sheet;
 * đổi luật ở đây thì sửa cả hai.
 */
final class MigrationRequirements {
    private MigrationRequirements() {}

    record Rule(String id, List<String> anyOf, boolean required) {}

    private static final Rule PARENT_CONTACT = new Rule("parentContact", List.of("parent.phone", "parent.email"), true);

    static final Map<String, List<Rule>> BY_ENTITY = Map.of(
            "STUDENT", List.of(
                    new Rule("studentName", List.of("student.fullName", "student.firstName", "student.lastName"), true),
                    PARENT_CONTACT,
                    new Rule("parentName", List.of("parent.fullName"), false)),
            "TEACHER", List.of(
                    new Rule("teacherEmail", List.of("teacher.email"), true),
                    new Rule("teacherName", List.of("teacher.fullName"), true)),
            "CLASS", List.of(new Rule("className", List.of("class.name"), true)),
            "LEAD", List.of(new Rule("parentName", List.of("parent.fullName"), true), PARENT_CONTACT));

    /** Các loại dữ liệu mà trường này thuộc một nhóm BẮT BUỘC. */
    static List<String> requiredFor(String fieldKey) { return entitiesWhere(fieldKey, true); }

    /** Các loại dữ liệu mà trường này thuộc một nhóm NÊN CÓ. */
    static List<String> recommendedFor(String fieldKey) { return entitiesWhere(fieldKey, false); }

    private static List<String> entitiesWhere(String fieldKey, boolean required) {
        return BY_ENTITY.entrySet().stream()
                .filter(e -> e.getValue().stream().anyMatch(r -> r.required() == required && r.anyOf().contains(fieldKey)))
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
    }
}
