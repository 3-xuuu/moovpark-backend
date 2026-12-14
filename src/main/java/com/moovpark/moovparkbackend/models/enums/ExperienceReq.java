package com.moovpark.moovparkbackend.models.enums;

/** Kinh nghiệm yêu cầu (lọc kinh-nghiem). */
public enum ExperienceReq implements TalentFilterOption {
    NONE("no-experience", "Không yêu cầu", "No experience required"),
    UNDER_1("under-1-year", "Dưới 1 năm", "Under 1 year"),
    Y1_3("1-3-years", "1–3 năm", "1–3 years"),
    Y3_5("3-5-years", "3–5 năm", "3–5 years"),
    OVER_5("over-5-years", "Trên 5 năm", "Over 5 years");

    private final String slug;
    private final String vi;
    private final String en;

    ExperienceReq(String slug, String vi, String en) {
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

    public static ExperienceReq fromSlug(String slug) {
        for (ExperienceReq v : values()) if (v.slug.equals(slug)) return v;
        return null;
    }
}
