package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.controllers.PublicTalentJobController.JobSitemapEntry;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** Feed sitemap của tin đang tuyển: chỉ id + slug + mốc cập nhật, cùng luật hiển thị với danh sách công khai. */
@Service
@RequiredArgsConstructor
public class TalentSitemapService {

    /** Sitemap không cần nhiều hơn; vượt thì web tách sitemap index. */
    static final int MAX_ENTRIES = 5000;

    private final NamedParameterJdbcTemplate jdbc;
    private final TalentPosterAccess posterAccess;

    /** PUBLISHED, chưa hết hạn, đơn vị đăng còn được phép; loại tin demo (slug "demo-...") khỏi chỉ mục. */
    @Transactional(readOnly = true)
    public List<JobSitemapEntry> jobEntries() {
        var roots = posterAccess.publicPosterRootIds();
        if (roots.isEmpty()) return List.of();
        var params = new MapSqlParameterSource().addValue("now", LocalDateTime.now()).addValue("roots", roots)
                .addValue("limit", MAX_ENTRIES);
        return jdbc.query("""
                SELECT jp.id, jp.slug, COALESCE(jp.updated_at, jp.published_at) AS modified
                FROM job_posts jp
                WHERE jp.status = 'PUBLISHED' AND (jp.expires_at IS NULL OR jp.expires_at > :now)
                  AND jp.slug NOT LIKE 'demo-%'
                  AND (jp.partner_id IN (:roots) OR jp.partner_id IN (SELECT pp.id FROM partners pp WHERE pp.parent_id IN (:roots)))
                ORDER BY jp.published_at DESC NULLS LAST, jp.id DESC
                LIMIT :limit
                """, params, (rs, i) -> new JobSitemapEntry(rs.getInt("id"), rs.getString("slug"),
                rs.getTimestamp("modified") == null ? null : rs.getTimestamp("modified").toLocalDateTime()));
    }
}
