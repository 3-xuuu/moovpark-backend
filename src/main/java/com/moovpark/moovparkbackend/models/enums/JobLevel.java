package com.moovpark.moovparkbackend.models.enums;

/** Cấp bậc / chức vụ của vị trí tuyển (lọc cap-bac). */
public enum JobLevel implements TalentFilterOption {
    TEACHING_ASSISTANT("teaching-assistant", "Trợ giảng", "Teaching assistant"),
    TEACHER("teacher", "Giáo viên", "Teacher"),
    SENIOR_TEACHER("senior-teacher", "Giáo viên chính / Senior", "Senior teacher"),
    HEAD_OF_DEPARTMENT("head-of-department", "Tổ trưởng chuyên môn", "Head of department"),
    CENTER_MANAGER("center-manager", "Quản lý / Giám đốc trung tâm", "Center manager"),
    STAFF("staff", "Nhân viên (tư vấn, CSKH)", "Staff");

    private final String slug;
    private final String vi;
    private final String en;

    JobLevel(String slug, String vi, String en) {
        this.slug = slug;
        this.vi = vi;
        this.en = en;
    }

    @Override
    public String slug() {
        return slug;
    }

    @Override
    public String label(String lang) {
        return "vi".equalsIgnoreCase(lang) ? vi : en;
    }

    public static JobLevel fromSlug(String slug) {
        for (JobLevel v : values()) if (v.slug.equals(slug)) return v;
        return null;
    }
}
