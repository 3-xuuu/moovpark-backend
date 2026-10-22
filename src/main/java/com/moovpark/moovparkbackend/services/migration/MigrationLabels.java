package com.moovpark.moovparkbackend.services.migration;

import java.util.Map;

/**
 * Nhãn chữ cho file Excel «kèm lý do lỗi» do BE dựng. Chỉ có vi + en (xem {@link MigrationMessage}); lang khác → en.
 * Bản Việt khớp từ điển FE (migration.rowStatus / migration.entity) để người dùng thấy cùng một từ ở hai nơi.
 */
final class MigrationLabels {
    private MigrationLabels() {}

    private static final Map<String, String> STATUS_VI = Map.of(
            "CREATE", "Tạo mới", "LINK", "Gắn bản ghi có sẵn", "DUPLICATE", "Trùng", "ERROR", "Lỗi", "SKIPPED", "Bỏ qua");

    private static final Map<String, String> ENTITY_VI = Map.of(
            "TEACHER", "Giáo viên", "CLASS", "Lớp", "PARENT", "Phụ huynh", "STUDENT", "Học viên", "ENROLLMENT", "Ghi danh",
            "BALANCE", "Số dư đầu kỳ", "CREDITS", "Buổi còn lại", "LEAD", "Lead", "LOCATION", "Cơ sở");

    static boolean isVi(String lang) { return "vi".equalsIgnoreCase(lang); }

    static String resultHeader(String lang) { return isVi(lang) ? "Kết quả" : "Result"; }

    static String reasonHeader(String lang) { return isVi(lang) ? "Lý do" : "Reason"; }

    static String status(String lang, String status) { return isVi(lang) ? STATUS_VI.getOrDefault(status, status) : status; }

    static String entity(String lang, String entity) { return isVi(lang) ? ENTITY_VI.getOrDefault(entity, entity) : entity; }
}
