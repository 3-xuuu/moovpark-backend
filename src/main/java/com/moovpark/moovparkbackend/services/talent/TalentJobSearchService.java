package com.moovpark.moovparkbackend.services.talent;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.PublicJobSummary;
import com.moovpark.moovparkbackend.models.TalentField;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.crm.CrmText;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Tìm việc công khai kiểu JobsGo: lọc nhiều giá trị (cùng nhóm = OR, khác nhóm = AND), đếm facet "disjunctive" (đếm một nhóm
 * bỏ chính điều kiện của nhóm đó, để người dùng thấy mở rộng chọn sẽ ra bao nhiêu tin), sắp xếp, phân trang.
 *
 * <p>Viết bằng SQL thuần (NamedParameterJdbcTemplate) thay vì Specification vì facet cần GROUP BY / unnest trên cùng bộ điều kiện
 * với danh sách; một bộ dựng WHERE dùng chung cho cả hai nên không lệch nhau. Entity chỉ được nạp lại theo id để dùng chung
 * bộ ánh xạ {@link PublicJobSummary} với API cũ.
 */
@Service
public class TalentJobSearchService {

    public static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_TOKENS = 6;
    private static final String HIGHEST_SALARY = "highest-salary";
    /** Tin đang được đẩy. Tin hết hạn đã bị loại ở {@link #where}. */
    private static final String BOOSTED = "jp.featured_until > :now";
    /** Không khớp gì: giá trị lạ trong URL cho ra 0 tin thay vì bị bỏ qua (landing sai slug không được hiện "tất cả việc"). */
    private static final String NO_MATCH = "__none__";

    public record Query(String q, String country, List<String> province, List<String> ward, List<String> field,
                        List<String> type, List<String> level, List<String> exp, List<String> edu, List<String> cert,
                        List<String> mode, List<String> salary, String sort, int page, int size, boolean facets,
                        /** Lọc theo trung tâm đăng tin (partner id); null = mọi trung tâm. */
                        Integer center) {}

    public record Result(List<PublicJobSummary> items, long total, int page, int size,
                         Map<String, Map<String, Long>> facets) {}

    /** Một nhóm lọc: tên param, cách dựng điều kiện SQL. */
    private enum Group {
        PROVINCE("province"), WARD("ward"), FIELD("field"), TYPE("type"), LEVEL("level"), EXP("exp"), EDU("edu"),
        CERT("cert"), MODE("mode"), SALARY("salary");

        final String key;

        Group(String key) {
            this.key = key;
        }
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final JobPostService jobPostService;
    private final TalentPosterAccess posterAccess;
    private final TalentCatalogService catalog;
    private final Cache<String, Map<String, Map<String, Long>>> facetCache;
    private final boolean cacheEnabled;

    public TalentJobSearchService(NamedParameterJdbcTemplate jdbc, JobPostService jobPostService, TalentPosterAccess posterAccess,
                                  TalentCatalogService catalog,
                                  @Value("${app.talent.facet-cache-seconds:60}") int facetCacheSeconds) {
        this.jdbc = jdbc;
        this.jobPostService = jobPostService;
        this.posterAccess = posterAccess;
        this.catalog = catalog;
        this.cacheEnabled = facetCacheSeconds > 0;
        this.facetCache = Caffeine.newBuilder().maximumSize(500).expireAfterWrite(Duration.ofSeconds(Math.max(1, facetCacheSeconds))).build();
    }

    @Transactional(readOnly = true)
    public Result search(Query raw) {
        Normalized n = normalize(raw);
        int size = Math.max(1, Math.min(MAX_PAGE_SIZE, raw.size() <= 0 ? 20 : raw.size()));
        int page = Math.max(0, raw.page());
        LocalDateTime now = LocalDateTime.now();
        Set<Integer> roots = posterAccess.publicPosterRootIds();

        Where all = where(n, null, roots, now);
        Long total = jdbc.queryForObject("SELECT count(*) FROM job_posts jp WHERE " + all.sql, all.params, Long.class);
        long totalCount = total == null ? 0 : total;

        List<PublicJobSummary> items = List.of();
        if (totalCount > 0 && (long) page * size < totalCount) {
            // Lương cao nhất là thứ tự người dùng chọn theo số liệu: không chen tin đẩy.
            boolean mixed = !HIGHEST_SALARY.equals(n.sort()) && JobPostMixedListing.boostedPerPage(size) > 0;
            items = jobPostService.getPublicSummariesByIds(mixed ? mixedIds(all, n, totalCount, page, size)
                    : ids(all.sql, all.params, orderBy(n), size, (long) page * size));
        }

        Map<String, Map<String, Long>> facets = raw.facets() ? facets(n, roots, now) : null;
        return new Result(items, totalCount, page, size, facets);
    }

    /**
     * Một trang trộn tin đẩy như quảng cáo (tối đa 30%, xoay theo khung 10 phút) với tin tự nhiên, xem {@link JobPostMixedListing}.
     * Không trộn thì chỉ cần 20 tin đẩy là tin vừa trả phí làm mới rơi xuống trang 2.
     */
    private List<Integer> mixedIds(Where all, Normalized n, long total, int page, int size) {
        List<int[]> boosted = jdbc.query("SELECT jp.id, jp.partner_id FROM job_posts jp WHERE " + all.sql + " AND " + BOOSTED,
                all.params, (rs, i) -> new int[]{rs.getInt(1), rs.getInt(2)});
        JobPostMixedListing.Slice s = JobPostMixedListing.slice(boosted.size(), Math.max(0, total - boosted.size()), page, size);
        List<Integer> boostedIds = TalentRotation.pick(boosted, r -> r[0], r -> r[1], TalentRotation.seed(Clock.systemDefaultZone()),
                        boosted.size(), boosted.size())
                .subList(s.boostedFrom(), s.boostedTo()).stream().map(r -> r[0]).toList();
        List<Integer> organicIds = ids(all.sql + " AND NOT COALESCE(" + BOOSTED + ", FALSE)", all.params, orderBy(n),
                (int) (s.organicTo() - s.organicFrom()), s.organicFrom());
        return JobPostMixedListing.interleave(boostedIds, organicIds, size);
    }

    private List<Integer> ids(String where, MapSqlParameterSource params, String orderBy, int limit, long offset) {
        if (limit <= 0) return List.of();
        MapSqlParameterSource p = new MapSqlParameterSource(params.getValues()).addValue("limit", limit).addValue("offset", offset);
        return jdbc.queryForList("SELECT jp.id FROM job_posts jp WHERE " + where + " ORDER BY " + orderBy
                + " LIMIT :limit OFFSET :offset", p, Integer.class);
    }

    /** Test: bỏ cache facet giữa các lần ghi dữ liệu. */
    public void clearCache() {
        facetCache.invalidateAll();
    }

    // ───────────────────────────── chuẩn hoá tham số ─────────────────────────────

    private record Normalized(List<String> tokens, String country, Map<Group, List<String>> values, List<SalaryBucket> salary,
                              boolean salaryUnknown, String sort, Integer center) {
        List<String> of(Group g) {
            return values.getOrDefault(g, List.of());
        }
    }

    /** URL mang slug phường/xã, tin lưu mã. Slug chỉ duy nhất trong một tỉnh nên lọc theo tỉnh đã chọn. */
    private List<String> wardCodes(List<String> picked, List<String> provinces) {
        if (picked.isEmpty()) return picked;
        MapSqlParameterSource p = new MapSqlParameterSource("picked", picked.stream().map(s -> s.toLowerCase(Locale.ROOT)).toList());
        String sql = "SELECT code FROM geo_wards WHERE (slug IN (:picked) OR lower(code) IN (:picked))";
        if (!provinces.isEmpty()) {
            p.addValue("provinces", provinces);
            sql += " AND province_code IN (:provinces)";
        }
        List<String> codes = jdbc.queryForList(sql, p, String.class);
        return codes.isEmpty() ? List.of(NO_MATCH) : codes;
    }

    private Normalized normalize(Query q) {
        List<String> tokens = new ArrayList<>();
        String folded = CrmText.fold(q.q());
        if (!folded.isEmpty()) tokens.addAll(Arrays.stream(folded.split(" ")).limit(MAX_TOKENS).toList());

        Map<String, String> fieldBySlugOrCode = new HashMap<>();
        for (TalentField f : catalog.activeFields()) {
            fieldBySlugOrCode.put(f.getCode().toUpperCase(Locale.ROOT), f.getCode());
            fieldBySlugOrCode.put(f.getSlug().toLowerCase(Locale.ROOT), f.getCode());
        }
        Map<Group, List<String>> values = new EnumMap<>(Group.class);
        put(values, Group.PROVINCE, clean(q.province()).stream().map(s -> s.toUpperCase(Locale.ROOT)).toList());
        put(values, Group.WARD, wardCodes(clean(q.ward()), values.getOrDefault(Group.PROVINCE, List.of())));
        put(values, Group.FIELD, clean(q.field()).stream()
                .map(s -> fieldBySlugOrCode.getOrDefault(s.toLowerCase(Locale.ROOT), fieldBySlugOrCode.getOrDefault(s.toUpperCase(Locale.ROOT), NO_MATCH)))
                .toList());
        put(values, Group.TYPE, enumValues(q.type(), EmploymentType.values()));
        put(values, Group.LEVEL, enumValues(q.level(), JobLevel.values()));
        put(values, Group.EXP, enumValues(q.exp(), ExperienceReq.values()));
        put(values, Group.EDU, enumValues(q.edu(), EducationReq.values()));
        put(values, Group.MODE, enumValues(q.mode(), WorkMode.values()));
        // Mã chứng chỉ sai định dạng = NO_MATCH như các nhóm khác (bỏ qua sẽ trả "tất cả việc" cho URL sai).
        put(values, Group.CERT, clean(q.cert()).stream().map(s -> s.toUpperCase(Locale.ROOT))
                .map(s -> s.matches("[A-Z0-9_-]{1,40}") ? s : NO_MATCH).toList());
        List<String> rawSalary = clean(q.salary());
        List<SalaryBucket> salary = rawSalary.stream().map(s -> SalaryBucket.fromCode(s.toLowerCase(Locale.ROOT)))
                .filter(Objects::nonNull).distinct().toList();
        // Có gửi nhóm lương nhưng không mã nào hợp lệ: không khớp tin nào, không được bỏ qua bộ lọc.
        boolean salaryUnknown = !rawSalary.isEmpty() && salary.isEmpty();
        String country = q.country() == null || q.country().isBlank() ? null : q.country().trim().toUpperCase(Locale.ROOT);
        return new Normalized(tokens, country, values, salary, salaryUnknown, normalizeSort(q.sort()), q.center());
    }

    private static void put(Map<Group, List<String>> map, Group g, List<String> list) {
        if (!list.isEmpty()) map.put(g, list.stream().distinct().toList());
    }

    private static List<String> clean(List<String> raw) {
        if (raw == null) return List.of();
        return raw.stream().filter(Objects::nonNull).flatMap(s -> Arrays.stream(s.split(",")))
                .map(String::trim).filter(s -> !s.isEmpty()).limit(30).toList();
    }

    /** Mặc định "newest"; nhận cả giá trị cũ (moi-nhat, luong-cao, phu-hop) để bộ lọc đã lưu không vỡ. */
    private static String normalizeSort(String sort) {
        if (sort == null) return "newest";
        return switch (sort) {
            case "moi-nhat" -> "newest";
            case "luong-cao" -> HIGHEST_SALARY;
            case "phu-hop" -> "best-match";
            default -> sort;
        };
    }

    private static String legacySlug(EmploymentType t) {
        return switch (t) {
            case FULL_TIME -> "toan-thoi-gian";
            case PART_TIME -> "ban-thoi-gian";
            case SHIFT -> "theo-ca";
            case HOME_TUTOR -> "gia-su";
            case INTERNSHIP -> "thuc-tap";
            default -> "";
        };
    }

    /** Nhận mã enum (TEACHER) hoặc slug (teacher); giá trị lạ thành NO_MATCH. */
    private static List<String> enumValues(List<String> raw, TalentFilterOption[] options) {
        return clean(raw).stream().map(s -> {
            for (TalentFilterOption o : options) {
                if (o.name().equalsIgnoreCase(s) || o.slug().equalsIgnoreCase(s)) return o.name();
            }
            if (options instanceof EmploymentType[]) {
                // Slug cũ (tiếng Việt) vẫn được nhận để link/bộ lọc đã lưu không vỡ.
                for (EmploymentType t : EmploymentType.values()) {
                    if (java.util.List.of(legacySlug(t)).contains(s.toLowerCase(java.util.Locale.ROOT))) return t.name();
                }
            }
            return NO_MATCH;
        }).toList();
    }

    // ───────────────────────────── dựng WHERE ─────────────────────────────

    private record Where(String sql, MapSqlParameterSource params) {}

    /** @param exclude nhóm bỏ qua khi đếm facet của chính nó; null = áp mọi nhóm. */
    private Where where(Normalized n, Group exclude, Set<Integer> roots, LocalDateTime now) {
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("now", now);
        List<String> c = new ArrayList<>();
        c.add("jp.status = 'PUBLISHED'");
        c.add("(jp.expires_at IS NULL OR jp.expires_at > :now)");
        if (roots.isEmpty()) {
            c.add("FALSE");
        } else {
            p.addValue("roots", roots);
            c.add("(jp.partner_id IN (:roots) OR jp.partner_id IN (SELECT pp.id FROM partners pp WHERE pp.parent_id IN (:roots)))");
        }
        if (n.country() != null) {
            p.addValue("country", n.country());
            c.add("jp.country = :country");
        }
        for (int i = 0; i < n.tokens().size(); i++) {
            p.addValue("tok" + i, "%" + n.tokens().get(i) + "%");
            c.add("(jp.search_text LIKE :tok" + i + " OR (jp.search_text IS NULL AND lower(jp.title) LIKE :tok" + i + "))");
        }
        if (n.center() != null) {
            p.addValue("center", n.center());
            c.add("jp.partner_id = :center");
        }
        scalar(c, p, n, exclude, Group.PROVINCE, "jp.province_code");
        scalar(c, p, n, exclude, Group.WARD, "jp.ward_code");
        scalar(c, p, n, exclude, Group.TYPE, "jp.employment_type");
        scalar(c, p, n, exclude, Group.LEVEL, "jp.job_level");
        scalar(c, p, n, exclude, Group.EXP, "jp.experience_req");
        scalar(c, p, n, exclude, Group.EDU, "jp.education_req");
        scalar(c, p, n, exclude, Group.MODE, "jp.work_mode");
        array(c, p, n, exclude, Group.FIELD, "jp.field_codes");
        array(c, p, n, exclude, Group.CERT, "jp.certificate_codes");
        if (exclude != Group.SALARY && n.salaryUnknown()) {
            c.add("FALSE");
        } else if (exclude != Group.SALARY && !n.salary().isEmpty()) {
            c.add(n.salary().stream().map(SalaryBucket::sql).collect(Collectors.joining(" OR ", "(", ")")));
        }
        return new Where(String.join(" AND ", c), p);
    }

    private static void scalar(List<String> c, MapSqlParameterSource p, Normalized n, Group exclude, Group g, String column) {
        if (g == exclude || n.of(g).isEmpty()) return;
        p.addValue(g.key, n.of(g));
        c.add(column + " IN (:" + g.key + ")");
    }

    private static void array(List<String> c, MapSqlParameterSource p, Normalized n, Group exclude, Group g, String column) {
        if (g == exclude || n.of(g).isEmpty()) return;
        p.addValue(g.key, String.join(",", n.of(g)));
        c.add(column + " && string_to_array(:" + g.key + ", ',')");
    }

    private static String orderBy(Normalized n) {
        String boosted = "CASE WHEN " + BOOSTED + " THEN 1 ELSE 0 END DESC";
        // Mốc "mới" là lần đăng hoặc lần trả phí làm mới gần nhất. Tin Gấp chỉ có nhãn, không được xếp trên (25/12/2026).
        String newest = "COALESCE(jp.bumped_at, jp.published_at) DESC NULLS LAST, jp.id DESC";
        return switch (n.sort()) {
            case HIGHEST_SALARY -> "CASE WHEN jp.salary_negotiable OR (jp.salary_min IS NULL AND jp.salary_max IS NULL) THEN 1 ELSE 0 END ASC, "
                    + "CASE WHEN COALESCE(jp.salary_unit, 'MONTH') = 'MONTH' THEN 0 ELSE 1 END ASC, "
                    + "COALESCE(jp.salary_max, jp.salary_min) DESC NULLS LAST, jp.published_at DESC NULLS LAST, jp.id DESC";
            case "best-match" -> boosted + ", " + (n.tokens().isEmpty() ? "" : "CASE WHEN COALESCE(jp.search_text, lower(jp.title)) LIKE :tok0 THEN 1 ELSE 0 END DESC, ")
                    + newest;
            default -> boosted + ", " + newest;
        };
    }

    // ───────────────────────────── facet ─────────────────────────────

    private Map<String, Map<String, Long>> facets(Normalized n, Set<Integer> roots, LocalDateTime now) {
        String key = cacheEnabled ? cacheKey(n, roots) : null;
        if (key != null) {
            Map<String, Map<String, Long>> hit = facetCache.getIfPresent(key);
            if (hit != null) return hit;
        }
        Map<String, Map<String, Long>> out = new LinkedHashMap<>();
        out.put(Group.PROVINCE.key, groupCounts(n, Group.PROVINCE, "jp.province_code", false, roots, now));
        // Phường/xã chỉ có nghĩa khi đã chọn tỉnh; không thì danh sách hàng nghìn dòng vô ích.
        out.put(Group.WARD.key, n.of(Group.PROVINCE).isEmpty() ? Map.of() : groupCounts(n, Group.WARD, "jp.ward_code", false, roots, now));
        out.put(Group.FIELD.key, groupCounts(n, Group.FIELD, "jp.field_codes", true, roots, now));
        out.put(Group.TYPE.key, groupCounts(n, Group.TYPE, "jp.employment_type", false, roots, now));
        out.put(Group.LEVEL.key, groupCounts(n, Group.LEVEL, "jp.job_level", false, roots, now));
        out.put(Group.EXP.key, groupCounts(n, Group.EXP, "jp.experience_req", false, roots, now));
        out.put(Group.EDU.key, groupCounts(n, Group.EDU, "jp.education_req", false, roots, now));
        out.put(Group.CERT.key, groupCounts(n, Group.CERT, "jp.certificate_codes", true, roots, now));
        out.put(Group.MODE.key, groupCounts(n, Group.MODE, "jp.work_mode", false, roots, now));
        out.put(Group.SALARY.key, salaryCounts(n, roots, now));
        if (key != null) facetCache.put(key, out);
        return out;
    }

    private Map<String, Long> groupCounts(Normalized n, Group g, String column, boolean isArray, Set<Integer> roots, LocalDateTime now) {
        Where w = where(n, g, roots, now);
        String sql = isArray
                ? "SELECT v AS code, count(*) AS cnt FROM job_posts jp, unnest(" + column + ") AS v WHERE " + w.sql + " GROUP BY v"
                : "SELECT " + column + " AS code, count(*) AS cnt FROM job_posts jp WHERE " + w.sql + " AND " + column + " IS NOT NULL GROUP BY " + column;
        Map<String, Long> counts = new TreeMap<>();
        jdbc.query(sql + " ORDER BY cnt DESC, code", w.params, rs -> {
            counts.put(rs.getString("code"), rs.getLong("cnt"));
        });
        return counts.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
    }

    private Map<String, Long> salaryCounts(Normalized n, Set<Integer> roots, LocalDateTime now) {
        Where w = where(n, Group.SALARY, roots, now);
        String select = SalaryBucket.all().stream()
                .map(b -> "count(*) FILTER (WHERE " + b.sql() + ") AS \"" + b.code() + "\"")
                .collect(Collectors.joining(", "));
        Map<String, Long> out = new LinkedHashMap<>();
        jdbc.query("SELECT " + select + " FROM job_posts jp WHERE " + w.sql, w.params, rs -> {
            for (SalaryBucket b : SalaryBucket.all()) out.put(b.code(), rs.getLong(b.code()));
        });
        return out;
    }

    private String cacheKey(Normalized n, Set<Integer> roots) {
        StringBuilder sb = new StringBuilder(n.country() == null ? "" : n.country()).append('|').append(String.join(" ", n.tokens())).append('|').append(n.center());
        for (Group g : Group.values()) {
            if (g == Group.SALARY) {
                sb.append('|').append(n.salaryUnknown() ? "?" : "").append(n.salary().stream().map(SalaryBucket::code).sorted().collect(Collectors.joining(",")));
            } else {
                sb.append('|').append(n.of(g).stream().sorted().collect(Collectors.joining(",")));
            }
        }
        return sb.append('|').append(roots.hashCode()).toString();
    }
}
