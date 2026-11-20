package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.request.JobPostRequests.TutoringJobFilter;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.NewJobMatches;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.TalentSavedSearch;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.repositories.TalentSavedSearchRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Thư báo tin mới hằng ngày cho các tìm kiếm đã lưu. Mỗi ứng viên một thư gộp mọi tìm kiếm có tin mới, một transaction cho mỗi
 * ứng viên (một người lỗi không chặn người khác). Gửi thư TRƯỚC rồi mới ghi {@code last_notified_at}: lỗi giữa chừng thì lần sau
 * gửi lại chứ không mất thư. Chạy chồng hay chạy lại đều không gửi trùng vì mốc là thời điểm truy vấn của từng tìm kiếm.
 *
 * <p>Token huỷ chỉ lưu SHA-256 nên không gửi lại được token cũ: mỗi tìm kiếm có tin trong thư được cấp token mới, link huỷ của
 * thư trước ngưng hiệu lực. Tìm kiếm không có tin mới không bị đổi token.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentSavedSearchDigestService {

    static final int MAX_TITLES_PER_SEARCH = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TalentSavedSearchRepository searches;
    private final TalentProfileRepository profiles;
    private final JobPostService jobPosts;
    private final EmailService emailService;
    private final TransactionTemplate tx;

    @Value("${app.talent.url:https://talent.moovpark.com}")
    private String talentUrl;

    @Value("${app.backend.public-base-url:http://localhost:8080}")
    private String apiUrl;

    /** Trần số tìm kiếm xử lý mỗi lần chạy. */
    @Value("${app.talent.alerts-max-searches:500}")
    private int maxSearchesPerRun;

    /** @return số thư đã gửi */
    public int run() {
        List<TalentSavedSearch> due = searches.findDueForDigest(PageRequest.of(0, maxSearchesPerRun));
        Map<Integer, List<Integer>> idsByProfile = new LinkedHashMap<>();
        for (TalentSavedSearch s : due) idsByProfile.computeIfAbsent(s.getTalentProfileId(), k -> new ArrayList<>()).add(s.getId());
        int sent = 0;
        for (var entry : idsByProfile.entrySet()) {
            try {
                if (Boolean.TRUE.equals(tx.execute(status -> digestFor(entry.getKey(), entry.getValue())))) sent++;
            } catch (Exception ex) {
                log.warn("Talent alert digest failed for profile {}: {}", entry.getKey(), ex.getMessage(), ex);
            }
        }
        return sent;
    }

    private boolean digestFor(Integer profileId, List<Integer> searchIds) {
        TalentProfile profile = profiles.findById(profileId).orElse(null);
        if (profile == null || profile.getEmail() == null || profile.getEmail().isBlank()) return false;
        // Đọc lại trong transaction: người dùng có thể vừa tắt thông báo hoặc xoá tìm kiếm.
        List<TalentSavedSearch> current = searches.findAllById(searchIds).stream().filter(TalentSavedSearch::isNotify).toList();
        List<Block> blocks = new ArrayList<>();
        for (TalentSavedSearch s : current) {
            LocalDateTime queriedAt = LocalDateTime.now();
            LocalDateTime since = s.getLastNotifiedAt() != null ? s.getLastNotifiedAt() : s.getCreatedAt();
            NewJobMatches found = jobPosts.findNewPublicJobs(s.getCountry(), s.getProvince(), s.getGroupCode(),
                    s.getEmploymentType(), s.getKeyword(),
                    new TutoringJobFilter(s.getSubject(), s.getGradeLevel(), s.getLatitude(), s.getLongitude(), s.getRadiusKm(),
                            s.isOnline() ? Boolean.TRUE : null),
                    since, MAX_TITLES_PER_SEARCH);
            if (found.total() > 0) {
                String rawToken = newToken();
                s.setUnsubscribeTokenHash(TalentSavedSearchService.hash(rawToken));
                blocks.add(new Block(s, found, rawToken));
            }
            s.setLastNotifiedAt(queriedAt);
        }
        if (!blocks.isEmpty()) {
            long total = blocks.stream().mapToLong(b -> b.found().total()).sum();
            emailService.sendEmail(profile.getEmail(), subject(total), body(blocks));
        }
        searches.saveAll(current);
        return !blocks.isEmpty();
    }

    private record Block(TalentSavedSearch search, NewJobMatches found, String rawToken) {}

    private static String subject(long total) {
        return "Có " + total + " việc làm mới cho bạn / " + total + " new job" + (total == 1 ? "" : "s") + " for you";
    }

    private String body(List<Block> blocks) {
        StringBuilder sb = new StringBuilder()
                .append(EmailLayout.p("Có việc làm mới khớp với các tìm kiếm bạn đã lưu trên Moov Network."))
                .append(EmailLayout.p("There are new jobs matching the searches you saved on Moov Network."));
        for (Block b : blocks) {
            long n = b.found().total();
            sb.append(EmailLayout.h2(EmailLayout.esc(label(b.search()))))
                    .append(EmailLayout.p("<strong>" + n + "</strong> tin mới / <strong>" + n + "</strong> new job" + (n == 1 ? "" : "s")));
            List<String> items = b.found().titles().stream().map(EmailLayout::esc).collect(Collectors.toCollection(ArrayList::new));
            if (n > items.size()) items.add("và " + (n - items.size()) + " tin khác / and " + (n - items.size()) + " more");
            sb.append(EmailLayout.ul(items.toArray(String[]::new)))
                    .append(EmailLayout.button(searchUrl(b.search()), "Xem việc làm / View jobs"))
                    .append(EmailLayout.small("<a href=\"" + unsubscribeUrl(b.rawToken()) + "\">"
                            + "Dừng thư báo cho tìm kiếm này / Stop alerts for this search</a>"));
        }
        sb.append(EmailLayout.small("Bạn nhận thư này vì đã bật thông báo cho một tìm kiếm đã lưu. "
                + "You are receiving this because you turned on alerts for a saved search."));
        return EmailLayout.wrap("Việc làm mới / New jobs", sb.toString());
    }

    private static String label(TalentSavedSearch s) {
        if (s.getName() != null && !s.getName().isBlank()) return s.getName();
        List<String> parts = new ArrayList<>();
        if (s.getKeyword() != null) parts.add(s.getKeyword());
        if (s.getSubject() != null) parts.add(TalentClassLabels.subject(s.getSubject()));
        if (s.getGradeLevel() != null) parts.add(TalentClassLabels.grades(s.getGradeLevel()));
        if (s.getProvince() != null) parts.add(s.getProvince());
        if (s.getCountry() != null) parts.add(s.getCountry());
        if (s.isOnline()) parts.add("Online");
        return parts.isEmpty() ? "Tìm kiếm / Search" : String.join(" · ", parts);
    }

    /** Cùng tham số URL mà trang /jobs của web đọc: role, country, province, group, type, subject, grade, lat, lng, radius, online. */
    String searchUrl(TalentSavedSearch s) {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("role", s.getKeyword());
        q.put("country", s.getCountry());
        q.put("province", s.getProvince());
        q.put("group", s.getGroupCode());
        q.put("type", s.getEmploymentType() == null ? null : s.getEmploymentType().name());
        q.put("subject", s.getSubject());
        q.put("grade", s.getGradeLevel());
        q.put("lat", s.getLatitude() == null ? null : s.getLatitude().toString());
        q.put("lng", s.getLongitude() == null ? null : s.getLongitude().toString());
        q.put("radius", s.getRadiusKm() == null ? null : s.getRadiusKm().toString());
        q.put("online", s.isOnline() ? "1" : null);
        String query = q.entrySet().stream().filter(e -> e.getValue() != null)
                .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&amp;"));
        return trimSlash(talentUrl) + "/jobs" + (query.isEmpty() ? "" : "?" + query);
    }

    String unsubscribeUrl(String rawToken) {
        return trimSlash(apiUrl) + "/api/public/talent/alerts/unsubscribe?token=" + rawToken;
    }

    private static String trimSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
