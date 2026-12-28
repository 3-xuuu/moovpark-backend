package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.TalentField;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.TalentFieldRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Collator;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Catalog công khai của bộ lọc việc làm: ngành (DB, admin sửa), cấp bậc / loại hình / kinh nghiệm / học vấn / hình thức (enum),
 * nhóm lương, tỉnh (crm_subdivisions) và phường/xã theo tỉnh (geo_wards). Tên theo {@code lang} (vi, còn lại = en).
 */
@Service
@RequiredArgsConstructor
public class TalentCatalogService {

    public record Option(String code, String slug, String name) {}

    /** {@code aliases}: tên khác và thành phố lớn của khu vực, để web gõ tìm. */
    public record AreaOption(String code, String slug, String name, String country, List<String> aliases) {}

    public record TypeOption(String code, String slug, String name, List<String> aliases) {}

    public record FieldOption(String code, String slug, String groupCode, String name) {}

    /** {@code country}/{@code currency} là null với nhóm "Thỏa thuận" (dùng cho mọi nước). */
    public record SalaryBucketOption(String code, String slug, String unit, String name, String country, String currency) {}

    public record Catalog(
            List<FieldOption> fields,
            List<Option> levels,
            List<TypeOption> types,
            List<SalaryBucketOption> salaryBuckets,
            List<Option> experience,
            List<Option> education,
            List<Option> modes,
            List<Option> provinces,
            /** Khu vực cấp hai của MỌI nước có danh mục; {@code provinces} chỉ có Việt Nam, giữ cho web bản cũ. */
            List<AreaOption> areas,
            /** Chỉ có khi gọi với {@code ?province=}; null thì Jackson bỏ qua khóa này. */
            @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
            List<Option> wards) {}

    private final TalentFieldRepository fieldRepository;
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public Catalog catalog(String lang, String provinceSlug) {
        return new Catalog(
                fields(lang),
                options(JobLevel.values(), lang),
                Arrays.stream(EmploymentType.values()).map(t -> new TypeOption(t.name(), t.slug(), t.label(lang), aliasesOf(t))).toList(),
                SalaryBucket.all().stream()
                        .map(b -> new SalaryBucketOption(b.code(), b.code(), b.unit().name(), b.label(lang), b.country(), b.currency())).toList(),
                options(ExperienceReq.values(), lang),
                options(EducationReq.values(), lang),
                options(WorkMode.values(), lang),
                provinces(lang),
                areas(),
                provinceSlug == null || provinceSlug.isBlank() ? null : wards(provinceSlug.trim().toLowerCase(Locale.ROOT)));
    }

    /** Slug cũ (tiếng Việt) còn nhận khi gọi API trực tiếp; URL web cũ đã được web chuyển sang slug tiếng Anh. */
    private static List<String> aliasesOf(EmploymentType t) {
        return switch (t) {
            case FULL_TIME -> List.of("toan-thoi-gian");
            case PART_TIME -> List.of("ban-thoi-gian");
            case SHIFT -> List.of("theo-ca");
            case HOME_TUTOR -> List.of("gia-su");
            case INTERNSHIP -> List.of("thuc-tap");
            default -> List.of();
        };
    }

    public List<FieldOption> fields(String lang) {
        return fieldRepository.findByActiveTrueOrderBySortOrderAscCodeAsc().stream()
                .map(f -> new FieldOption(f.getCode(), f.getSlug(), f.getGroupCode(), f.resolveName(lang))).toList();
    }

    public List<TalentField> activeFields() {
        return fieldRepository.findByActiveTrueOrderBySortOrderAscCodeAsc();
    }

    private static List<Option> options(TalentFilterOption[] values, String lang) {
        return Arrays.stream(values).map(v -> new Option(v.name(), v.slug(), v.label(lang))).toList();
    }

    public List<Option> provinces(String lang) {
        Collator vi = Collator.getInstance(Locale.forLanguageTag("vi"));
        return jdbc.query("SELECT code, slug, name FROM crm_subdivisions WHERE country = 'VN' AND active AND slug IS NOT NULL",
                        (rs, i) -> new Option(rs.getString("code"), rs.getString("slug"), rs.getString("name")))
                .stream().sorted(Comparator.comparing(Option::name, vi)).toList();
    }

    public List<AreaOption> areas() {
        Collator vi = Collator.getInstance(Locale.forLanguageTag("vi"));
        return jdbc.query("SELECT code, slug, name, country, aliases FROM crm_subdivisions WHERE active AND slug IS NOT NULL",
                        (rs, i) -> new AreaOption(rs.getString("code"), rs.getString("slug"), rs.getString("name"), rs.getString("country"),
                                List.of((String[]) rs.getArray("aliases").getArray())))
                .stream().sorted(Comparator.comparing(AreaOption::country).thenComparing(AreaOption::name, vi)).toList();
    }

    public List<Option> wards(String provinceSlug) {
        Collator vi = Collator.getInstance(Locale.forLanguageTag("vi"));
        return jdbc.query("""
                        SELECT w.code, w.slug, w.name FROM geo_wards w
                        JOIN crm_subdivisions p ON p.country = 'VN' AND p.code = w.province_code
                        WHERE p.slug = ? AND w.active
                        """,
                        (rs, i) -> new Option(rs.getString("code"), rs.getString("slug"), rs.getString("name")), provinceSlug)
                .stream().sorted(Comparator.comparing(Option::name, vi)).toList();
    }
}
