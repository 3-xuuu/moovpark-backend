package com.moovpark.moovparkbackend.models.enums;

/** Hình thức làm việc (lọc hinh-thuc). */
public enum WorkMode implements TalentFilterOption {
    ONSITE("tai-trung-tam", "Tại trung tâm", "On-site"),
    ONLINE("online", "Online", "Online"),
    HYBRID("hybrid", "Hybrid", "Hybrid");

    private final String slug;
    private final String vi;
    private final String en;

    WorkMode(String slug, String vi, String en) {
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

    public static WorkMode fromSlug(String slug) {
        for (WorkMode v : values()) if (v.slug.equals(slug)) return v;
        return null;
    }
}
