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

    /** Map field_data của Meta → PublicLeadRequest và đẩy vào phễu (tái dùng submitPublic). */
    private void createLead(SocialConnection conn, JsonNode lead) {
        String name = null, phone = null, email = null;
        for (JsonNode f : lead.path("field_data")) {
            String key = f.path("name").asText("");
            String value = f.path("values").path(0).asText(null);
            switch (key) {
                case "full_name", "name" -> name = value;
                case "first_name" -> name = join(value, name);
                case "last_name" -> name = join(name, value);
                case "phone_number", "phone" -> phone = value;
                case "email" -> email = value;
                default -> { /* field tuỳ biến của form — bỏ, hoặc gom vào note nếu cần */ }
            }
        }
        if (name == null || name.isBlank()) {
            name = "Lead từ Facebook"; // parentName là NOT NULL; form thiếu tên vẫn phải vào phễu
        }

        // conn.partnerId là node nhận lead. submitPublic cần slug root + branchId.
        Partner target = partnerRepository.findById(conn.getPartnerId()).orElse(null);
        if (target == null) {
            log.warn("Meta webhook: partner {} của connection {} không còn.", conn.getPartnerId(), conn.getId());
            return;
        }
        boolean isBranch = target.getParentId() != null;
        Partner root = isBranch
                ? partnerRepository.findById(target.getParentId()).orElse(target)
                : target;

        LeadSource source = conn.getIgAccountId() != null && isIgLead(lead)
                ? LeadSource.INSTAGRAM
                : LeadSource.FANPAGE;

        PublicLeadRequest req = PublicLeadRequest.builder()
                .parentName(name)
                .parentPhone(phone)
                .parentEmail(email)
                .source(source.name())
                .interests(lead.path("campaign_name").asText(null))
                .note("Lead Ads · form " + lead.path("form_id").asText("?"))
                .branchId(isBranch ? target.getId() : null)
                .build();

        leadService.submitPublic(root.getSlug(), req);
        log.info("Meta webhook: tạo lead từ page {} → partner {}", conn.getPageId(), target.getId());
    }

    /** IG lead ads mang platform=instagram trong một số payload; giữ đơn giản cho MVP. */
    private boolean isIgLead(JsonNode lead) {
        String platform = lead.path("platform").asText("");
        return "instagram".equalsIgnoreCase(platform) || "ig".equalsIgnoreCase(platform);
    }

    private static String join(String a, String b) {
        if (a == null || a.isBlank()) return b;
        if (b == null || b.isBlank()) return a;
        return (a + " " + b).trim();
    }
}
