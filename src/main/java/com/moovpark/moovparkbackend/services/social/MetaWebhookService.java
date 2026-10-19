package com.moovpark.moovparkbackend.services.social;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.PublicLeadRequest;
import com.moovpark.moovparkbackend.integration.meta.MetaGraphClient;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.SocialConnection;
import com.moovpark.moovparkbackend.models.enums.LeadSource;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.SocialConnectionRepository;
import com.moovpark.moovparkbackend.services.LeadService;
import com.moovpark.moovparkbackend.utils.TokenCipher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Nhận webhook Meta (Facebook + Instagram) và biến event Lead Ads thành lead trong phễu.
 *
 * <p><b>Một endpoint global, định tuyến theo Page:</b> Meta bắn mọi Page của App về
 * cùng một URL. {@code entry[].id} = pageId là khoá tra ngược ra trung tâm sở hữu.
 * Đây chính là cơ chế "mỗi trung tâm mỗi phần" — không phải URL riêng mỗi trường.</p>
 *
 * <p><b>Chữ ký bằng App Secret</b> (global), không phải token per-tenant: khác hẳn
 * webhook HMAC cũ. Verify TRÊN BODY THÔ, xét trước khi parse.</p>
 *
 * <p>Payload Lead Ads chỉ mang {@code leadgen_id}; tên/sđt/email phải fetch lại bằng
 * Page token — nên mỗi lead là một cú gọi Graph API ngược.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MetaWebhookService {

    private final MetaGraphClient meta;
    private final SocialConnectionRepository connectionRepository;
    private final PartnerRepository partnerRepository;
    private final LeadService leadService;
    private final TokenCipher cipher;
    private final ObjectMapper objectMapper;

    /**
     * Tên câu hỏi tuỳ biến được coi là "phụ huynh quan tâm chương trình nào". Tên field do
     * trung tâm tự đặt trên form Meta nên không có danh sách cố định — khớp lỏng, đa ngữ.
     */
    private static final Pattern INTEREST_KEY = Pattern.compile(
            "(?i)(program|course|class|subject|interest|khoa|khóa|chuong|chương|trinh|trình|mon|môn|quan.?tam|quan.?tâm)");

    /**
     * Xử lý challenge GET của Meta khi đăng ký webhook.
     * @return challenge để echo lại nếu verify token khớp; null nếu không.
     */
    public String verifyChallenge(String mode, String token, String challenge) {
        if ("subscribe".equals(mode) && token != null && token.equals(meta.verifyToken())) {
            return challenge;
        }
        return null;
    }

    /**
     * Xử lý event POST. Trả về true nếu chữ ký hợp lệ (controller trả 200); false → 403.
     *
     * <p>Sau khi chữ ký hợp lệ, mọi lỗi xử lý từng entry được NUỐT và log — Meta tắt
     * webhook nếu nhận nhiều non-200, nên không được để một lead hỏng chặn cả luồng.</p>
     */
    public boolean handleEvent(String rawBody, String signature) {
        if (!meta.verifySignature(rawBody, signature)) {
            log.warn("Meta webhook: chữ ký sai — từ chối.");
            return false;
        }
        try {
            JsonNode root = objectMapper.readTree(rawBody);
            for (JsonNode entry : root.path("entry")) {
                String pageId = entry.path("id").asText(null);
                if (pageId == null) continue;
                try {
                    processEntry(pageId, entry);
                } catch (Exception e) {
                    log.error("Meta webhook: lỗi xử lý entry page {}: {}", pageId, e.getMessage(), e);
                }
            }
        } catch (Exception e) {
            log.error("Meta webhook: body không parse được: {}", e.getMessage());
        }
        return true;
    }

    private void processEntry(String pageId, JsonNode entry) {
        SocialConnection conn = connectionRepository.findByPageId(pageId).orElse(null);
        if (conn == null) {
            log.info("Meta webhook: page {} chưa gắn trung tâm nào — bỏ qua.", pageId);
            return;
        }
        String pageToken = cipher.decrypt(conn.getPageAccessToken());

        for (JsonNode change : entry.path("changes")) {
            if (!"leadgen".equals(change.path("field").asText())) {
                continue; // MVP chỉ Lead Ads; messenger/DM để phase sau
            }
            String leadgenId = change.path("value").path("leadgen_id").asText(null);
            if (leadgenId == null) continue;

            JsonNode lead = meta.fetchLead(leadgenId, pageToken);
            createLead(conn, lead);
        }
    }

    /** Map field_data của Meta → PublicLeadRequest và đẩy vào phễu (tái dùng submitFromWebhook). */
    private void createLead(SocialConnection conn, JsonNode lead) {
        String name = null, phone = null, email = null, interests = null;
        // Câu hỏi tuỳ biến của form KHÔNG được bỏ: đó thường là thứ sale cần nhất
        // ("học lớp nào", "con mấy tuổi"). Gom vào note để không mất dữ liệu.
        List<String> extras = new ArrayList<>();
        for (JsonNode f : lead.path("field_data")) {
            String key = f.path("name").asText("");
            String value = f.path("values").path(0).asText(null);
            switch (key) {
                case "full_name", "name" -> name = value;
                case "first_name" -> name = join(value, name);
                case "last_name" -> name = join(name, value);
                case "phone_number", "phone" -> phone = value;
                case "email" -> email = value;
                default -> {
                    if (value == null || value.isBlank()) break;
                    // Câu hỏi kiểu "chương trình nào" → ô "quan tâm"; còn lại xuống note.
                    if (interests == null && INTEREST_KEY.matcher(key).find()) {
                        interests = value;
                    } else {
                        extras.add(key + ": " + value);
                    }
                }
            }
        }
        if (name == null || name.isBlank()) {
            name = "Lead từ Facebook"; // parentName là NOT NULL; form thiếu tên vẫn phải vào phễu
        }

        // conn.partnerId là node nhận lead. submitFromWebhook cần slug root + branchId.
        Partner target = partnerRepository.findById(conn.getPartnerId()).orElse(null);
        if (target == null) {
            log.warn("Meta webhook: partner {} của connection {} không còn.", conn.getPartnerId(), conn.getId());
            return;
        }
        boolean isBranch = target.getParentId() != null;
        Partner root = isBranch
                ? partnerRepository.findById(target.getParentId()).orElse(target)
                : target;

        // Chỉ `platform` của payload nói được lead đến từ đâu. KHÔNG chặn thêm bằng
        // conn.igAccountId: Page có thể nối IG SAU khi kết nối, lúc đó cột đã lưu vẫn null
        // và mọi lead IG bị đếm thành FANPAGE.
        LeadSource source = isIgLead(lead) ? LeadSource.INSTAGRAM : LeadSource.FANPAGE;

        // Webhook gọi submitFromWebhook TRỰC TIẾP nên KHÔNG đi qua @Valid của controller: trần
        // độ dài phải tự áp ở đây, kẻo value dài từ form Meta thành DataIntegrityViolation.
        PublicLeadRequest req = PublicLeadRequest.builder()
                .parentName(cap(name, MAX_NAME))
                .parentPhone(cap(phone, MAX_PHONE))
                .parentEmail(cap(email, MAX_EMAIL))
                .source(source.name())
                // interests = câu trả lời của phụ huynh, KHÔNG phải tên campaign quảng cáo:
                // sale mở lead cần biết họ muốn học gì, tên campaign là chuyện của marketing.
                .interests(cap(interests, MAX_INTERESTS))
                .note(cap(buildNote(lead, extras), MAX_NOTE))
                .branchId(isBranch ? target.getId() : null)
                .build();

        leadService.submitFromWebhook(root.getSlug(), req);
        log.info("Meta webhook: tạo lead từ page {} → partner {}", conn.getPageId(), target.getId());
    }

    /**
     * Note gộp: form_id để tra lại trên Meta, campaign_name cho marketing đối chiếu,
     * và toàn bộ câu hỏi tuỳ biến còn lại của form.
     */
    private static String buildNote(JsonNode lead, List<String> extras) {
        StringBuilder sb = new StringBuilder("Lead Ads · form ")
                .append(lead.path("form_id").asText("?"));
        String campaign = lead.path("campaign_name").asText(null);
        if (campaign != null && !campaign.isBlank()) {
            sb.append(" · campaign ").append(campaign);
        }
        for (String extra : extras) {
            sb.append('\n').append(extra);
        }
        return sb.toString();
    }

    /** Graph trả {@code platform} = "fb" | "ig" (xin tường minh trong MetaGraphClient.fetchLead). */
    private boolean isIgLead(JsonNode lead) {
        String platform = lead.path("platform").asText("");
        return "instagram".equalsIgnoreCase(platform) || "ig".equalsIgnoreCase(platform);
    }

    /** Trần độ dài khớp @Size của PublicLeadRequest / cột `leads`. */
    private static final int MAX_NAME = 255;
    private static final int MAX_PHONE = 50;
    private static final int MAX_EMAIL = 100;
    private static final int MAX_INTERESTS = 255;
    private static final int MAX_NOTE = 2_000;

    private static String cap(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static String join(String a, String b) {
        if (a == null || a.isBlank()) return b;
        if (b == null || b.isBlank()) return a;
        return (a + " " + b).trim();
    }
}
