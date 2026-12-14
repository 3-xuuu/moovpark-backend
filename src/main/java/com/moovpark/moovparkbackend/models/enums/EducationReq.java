package com.moovpark.moovparkbackend.models.enums;

/** Học vấn yêu cầu (lọc hoc-van). */
public enum EducationReq implements TalentFilterOption {
    NONE("no-requirement", "Không yêu cầu", "No requirement"),
    VOCATIONAL("vocational", "Trung cấp", "Vocational"),
    COLLEGE("college", "Cao đẳng", "College"),
    BACHELOR("bachelor", "Đại học", "Bachelor"),
    MASTER_PLUS("master-plus", "Thạc sĩ trở lên", "Master or higher");

    private final String slug;
    private final String vi;
    private final String en;

    EducationReq(String slug, String vi, String en) {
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

    public static EducationReq fromSlug(String slug) {
        for (EducationReq v : values()) if (v.slug.equals(slug)) return v;
        return null;
    }
}
