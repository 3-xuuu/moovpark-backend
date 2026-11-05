package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CampaignFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewCampaign;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignPreview;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignStats;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.SampleRecipient;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmCampaign;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.CrmTemplate;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmConsent;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmCampaignRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactSpecs;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Chiến dịch gửi thư hàng loạt: xem trước người nhận, tạo (chụp người nhận thành hàng đợi), theo dõi, huỷ.
 *
 * <p>Ba lớp chặn gửi nhầm người, theo thứ tự: (1) lúc xem trước/tạo chỉ chọn khách đủ điều kiện — không huỷ đăng ký,
 * không bounce, không báo spam, và đã có căn cứ đồng ý nhận thư marketing; (2) {@code expectedCount} chặn tạo từ
 * bản xem trước đã cũ; (3) lúc gửi {@code CrmOutboxService} kiểm tra lại từng khách.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmCampaignService {

    /** Trần mỗi chiến dịch: chặn tay trượt (chọn nhầm bộ lọc rỗng trên danh sách lớn) và giữ hàng đợi gửi dưới kiểm soát. */
    public static final int MAX_RECIPIENTS = 5000;
    private static final int SAMPLE_SIZE = 5;
    private static final int LIST_LIMIT = 50;
    /**
     * Trần số khách không được gửi mà ta ghi lại từng người. Danh sách khách lớn + bộ lọc rỗng có thể khớp hàng trăm nghìn
     * người không đủ điều kiện; con số tổng vẫn đúng (cột {@code excluded_count}), chỉ danh sách chi tiết bị cắt.
     */
    static final int MAX_RECORDED_EXCLUSIONS = 20_000;
    private static final int EXCLUSION_BATCH = 500;

    private final CrmCampaignRepository campaignRepository;
    private final CrmContactRepository contactRepository;
    private final CrmMessageRepository messageRepository;
    private final CrmTemplateService templateService;
    private final CrmTemplateRenderer renderer;
    private final CrmUserNames userNames;
    private final UnsubscribeTokenService unsubscribeTokens;
    private final CrmAuditService auditService;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final JdbcTemplate jdbc;
    private final EntityManager em;
    private final CrmMarkets markets;
    private final CrmSequenceConfig sequenceConfig;

    @Value("${app.crm.mail.campaign-from}")
    private String campaignFrom;

    /** Tên công ty + địa chỉ in ở chân mọi thư chiến dịch. Resend yêu cầu; để trống thì không tạo được chiến dịch. */
    @Value("${app.crm.mail.sender-identity:}")
    private String senderIdentity;

    private final CrmBrandKitService brandKits;

    // ───────────────────────── xem trước ─────────────────────────

    /** Không có phạm vi: dành cho test. Controller phải truyền phạm vi của người dùng. */
    @Transactional(readOnly = true)
    CampaignPreview preview(PreviewCampaign request) {
        return preview(request, null, CrmScope.global(null));
    }

    @Transactional(readOnly = true)
    public CampaignPreview preview(PreviewCampaign request, Integer actorUserId, CrmScope scope) {
        requireCampaignTemplate(request.templateId());
        Specification<CrmContact> base = CrmContactSpecs.fromFilter(request.filter().toContactFilter(), actorUserId, scope);

        long matching = contactRepository.count(base);
        long blocked = contactRepository.count(base.and(CrmContactSpecs.blockedFromCampaigns()));
        Specification<CrmContact> eligibleBeforeFrequency = base.and(eligibleOnly());
        LocalDateTime cutoff = LocalDateTime.now().minus(CrmCampaignDraftService.FREQUENCY_WINDOW);
        Specification<CrmContact> recentMail = recentMarketingMail(cutoff);
        long frequencyCapped = contactRepository.count(eligibleBeforeFrequency.and(recentMail));
        Specification<CrmContact> eligibleSpec = eligibleBeforeFrequency.and(Specification.not(recentMail));
        long eligible = contactRepository.count(eligibleSpec);

        List<SampleRecipient> sample = contactRepository.findAll(eligibleSpec, PageRequest.of(0, SAMPLE_SIZE)).stream()
                .map(c -> new SampleRecipient(c.getCenterName(), c.getContactName(), CrmContactService.maskEmail(c.getEmail())))
                .toList();
        return new CampaignPreview((int) matching, (int) eligible, (int) blocked,
                (int) (matching - blocked - eligible - frequencyCapped), MAX_RECIPIENTS, sample, (int) frequencyCapped);
    }

    // ───────────────────────── tạo ─────────────────────────

    /** Không có phạm vi: dành cho test. Controller phải truyền phạm vi của người dùng. */
    @Transactional
    CampaignView create(CreateCampaign request, Integer actorUserId) {
        return create(request, actorUserId, CrmScope.global(actorUserId));
    }

    @Transactional
    public CampaignView create(CreateCampaign request, Integer actorUserId, CrmScope scope) {
        String fromBrand = brandKits.legalAddress(null);
        if ((senderIdentity == null || senderIdentity.isBlank()) && (fromBrand == null || fromBrand.isBlank())) {
            throw new BusinessException("CRM_CAMPAIGN_NOT_CONFIGURED",
                    "Chưa có tên và địa chỉ công ty để in ở chân thư chiến dịch: nhập ở Cài đặt > Thương hiệu thư hoặc đặt APP_CRM_SENDER_IDENTITY");
        }
        CrmTemplate template = requireCampaignTemplate(request.templateId());
        LocalDateTime now = LocalDateTime.now();
        Specification<CrmContact> base = CrmContactSpecs.fromFilter(request.filter().toContactFilter(), actorUserId, scope);
        List<CrmContact> candidates = contactRepository.findAll(eligibleSpec(base),
                PageRequest.of(0, MAX_RECIPIENTS + 1)).getContent();

        if (candidates.isEmpty()) {
            throw new BusinessException("CRM_CAMPAIGN_NO_RECIPIENTS", "Không có khách nào đủ điều kiện nhận chiến dịch này");
        }
        if (candidates.size() > MAX_RECIPIENTS) {
            throw new BusinessException("CRM_CAMPAIGN_TOO_MANY",
                    "Chiến dịch tối đa " + MAX_RECIPIENTS + " người nhận. Hãy thu hẹp bộ lọc");
        }
        List<Integer> candidateIds = candidates.stream().map(CrmContact::getId).toList();
        // Khoá trước khi đọc lại tần suất: hai campaign cũ chạy song song không cùng đọc "chưa ai nhận".
        CrmCampaignLocks.lockQueue(jdbc);
        LocalDateTime cutoff = now.minus(CrmCampaignDraftService.FREQUENCY_WINDOW);
        Set<Integer> recent = new java.util.HashSet<>(messageRepository.findCampaignRecipientsSince(cutoff, candidateIds));
        if (sequenceConfig.respectCampaignCap()) {
            recent.addAll(messageRepository.findSequenceRecipientsSince(cutoff, candidateIds));
        }
        List<CrmContact> recipients = candidates.stream().filter(c -> !recent.contains(c.getId())).toList();

        if (recipients.isEmpty()) {
            throw new BusinessException("CRM_CAMPAIGN_NO_RECIPIENTS", "Không có khách nào đủ điều kiện nhận chiến dịch này");
        }
        if (recipients.size() != request.expectedCount()) {
            throw new BusinessException("CRM_CAMPAIGN_STALE",
                    "Danh sách người nhận đã thay đổi (" + recipients.size() + " thay vì " + request.expectedCount()
                            + "). Hãy xem trước lại");
        }

        // Số khớp bộ lọc và số bị loại ghi một lần lúc tạo: báo cáo chiến dịch cần "đã chọn bao nhiêu, loại bao nhiêu, vì sao".
        int matching = (int) contactRepository.count(base);
        CrmCampaign campaign = campaignRepository.save(CrmCampaign.builder()
                .name(request.name().trim()).templateId(template.getId()).filters(toJson(request.filter()))
                .matchingCount(matching).excludedCount(Math.max(0, matching - recipients.size()))
                .createdByUserId(actorUserId).queuedAt(now).build());

        // Một câu truy vấn tên cho cả chiến dịch; người gửi là người tạo chiến dịch, người phụ trách theo từng khách.
        var ids = new ArrayList<Integer>();
        ids.add(actorUserId);
        recipients.forEach(c -> ids.add(c.getOwnerUserId()));
        var names = userNames.namesOf(ids);
        List<CrmMessage> messages = new ArrayList<>(recipients.size());
        // Biến thiếu → số khách bị ảnh hưởng. Xem trước chiến dịch dùng khách mẫu nên không thấy được khách thiếu dữ liệu;
        // chỉ lúc dựng thư thật cho từng người mới biết, và phải chặn trước khi lưu thư (transaction này sẽ rollback).
        Map<String, Integer> missingByVariable = new java.util.LinkedHashMap<>();
        for (CrmContact c : recipients) {
            // Mỗi khách một token huỷ đăng ký riêng, ghi sẵn vào chân thư lúc xếp hàng.
            CrmTemplateRenderer.Rendered mail = renderer.render(template, c, unsubscribeTokens.url(c.getId(), campaign.getId()), senderIdentity,
                    CrmUserNames.context(names, actorUserId, c.getOwnerUserId()));
            mail.missing().forEach(v -> missingByVariable.merge(v, 1, Integer::sum));
            messages.add(CrmMessage.builder()
                    .contactId(c.getId()).campaignId(campaign.getId()).templateId(template.getId())
                    .direction(CrmMessageDirection.OUT).status(CrmMessageStatus.QUEUED)
                    .fromAddress(campaignFrom).subject(mail.subject()).html(mail.html()).textBody(mail.text())
                    .recipientDomain(CrmContactService.domainOf(c.getEmail()))
                    .replyToken(CrmTokens.newReplyToken()).sentByUserId(actorUserId).build());
        }
        if (!missingByVariable.isEmpty()) {
            String detail = missingByVariable.entrySet().stream()
                    .map(e -> "{{" + e.getKey() + "}}: " + e.getValue() + " khách").collect(Collectors.joining(", "));
            throw new BusinessException("CRM_CAMPAIGN_MISSING_VARIABLES",
                    "Template có biến mà một số khách chưa có dữ liệu (" + detail
                            + "). Thêm chữ dự phòng dạng {{biến|chữ dự phòng}} hoặc thu hẹp bộ lọc");
        }
        // Ghi exclusion TRƯỚC khi lưu thư của chiến dịch này: nếu sau, chính thư QUEUED vừa tạo sẽ bị tính là frequency cap.
        recordExclusions(campaign.getId(), base);
        messageRepository.saveAll(messages);
        return toView(campaign, statsFor(List.of(campaign.getId())).get(campaign.getId()));
    }

    /**
     * Ghi lại từng khách khớp bộ lọc nhưng KHÔNG được gửi, kèm lý do, cùng transaction với việc tạo chiến dịch. Trước đây
     * chỉ đếm ở bước xem trước rồi mất, nên không ai trả lời được "tại sao anh A không nhận thư".
     */
    private void recordExclusions(Integer campaignId, Specification<CrmContact> base) {
        Specification<CrmContact> excludedSpec = base.and(Specification.not(eligibleOnly()));
        // Duyệt theo id tăng dần từng lô nhỏ thay vì nạp 20.000 thực thể một lượt: bộ nhớ chỉ giữ một lô, và sau mỗi lô
        // xoá persistence context để các thực thể đã ghi xong không tích lại. Giải mã email là bắt buộc (để lấy domain
        // cho báo cáo) nên không thể gộp thành một câu INSERT...SELECT thuần SQL.
        em.flush();
        int lastId = 0;
        int recorded = 0;
        while (recorded < MAX_RECORDED_EXCLUSIONS) {
            int after = lastId;
            Specification<CrmContact> next = excludedSpec.and((root, query, cb) -> cb.greaterThan(root.get("id"), after));
            int size = Math.min(EXCLUSION_BATCH, MAX_RECORDED_EXCLUSIONS - recorded);
            List<CrmContact> chunk = contactRepository.findAll(next, PageRequest.of(0, size, Sort.by("id"))).getContent();
            if (chunk.isEmpty()) break;
            jdbc.batchUpdate("INSERT INTO crm_campaign_exclusions (campaign_id, contact_id, reason_code, recipient_domain) VALUES (?, ?, ?, ?)",
                    chunk, chunk.size(), (ps, c) -> {
                        ps.setInt(1, campaignId);
                        ps.setInt(2, c.getId());
                        ps.setString(3, exclusionReason(c));
                        ps.setString(4, CrmContactService.domainOf(c.getEmail()));
                    });
            lastId = chunk.get(chunk.size() - 1).getId();
            recorded += chunk.size();
            em.clear();
        }

        // Khách đủ điều kiện consent/blocked nhưng bị trần tần suất: trước đây excluded_count trừ họ mà không có dòng lý do,
        // nên báo cáo không trả lời được "vì sao không nhận". Ghi cùng transaction, cùng giới hạn 20.000 dòng.
        Specification<CrmContact> frequencySpec = base.and(eligibleOnly()).and(recentMarketingMail(
                LocalDateTime.now().minus(CrmCampaignDraftService.FREQUENCY_WINDOW)));
        lastId = 0;
        while (recorded < MAX_RECORDED_EXCLUSIONS) {
            int after = lastId;
            Specification<CrmContact> next = frequencySpec.and((root, query, cb) -> cb.greaterThan(root.get("id"), after));
            int size = Math.min(EXCLUSION_BATCH, MAX_RECORDED_EXCLUSIONS - recorded);
            List<CrmContact> chunk = contactRepository.findAll(next, PageRequest.of(0, size, Sort.by("id"))).getContent();
            if (chunk.isEmpty()) break;
            jdbc.batchUpdate("INSERT INTO crm_campaign_exclusions (campaign_id, contact_id, reason_code, recipient_domain) VALUES (?, ?, ?, ?)",
                    chunk, chunk.size(), (ps, c) -> {
                        ps.setInt(1, campaignId);
                        ps.setInt(2, c.getId());
                        ps.setString(3, "FREQUENCY_CAP");
                        ps.setString(4, CrmContactService.domainOf(c.getEmail()));
                    });
            lastId = chunk.get(chunk.size() - 1).getId();
            recorded += chunk.size();
            em.clear();
        }
    }

    /** Khách đủ điều kiện nhận chiến dịch: không bị chặn và đã có căn cứ đồng ý. Phần bù của nó là khách bị loại. */
    private Specification<CrmContact> eligibleOnly() {
        return Specification.not(CrmContactSpecs.blockedFromCampaigns()).and(CrmContactSpecs.consentGranted(markets.gdprCountries()));
    }

    /** Lý do một khách bị loại. Thứ tự: báo spam > đã huỷ đăng ký > bounce vĩnh viễn > đồng ý thiếu căn cứ (GDPR) > rút đồng ý > chưa từng đồng ý. */
    static String exclusionReason(CrmContact c) {
        if (c.getComplainedAt() != null) return "COMPLAINED";
        if (c.getUnsubscribedAt() != null) return "UNSUBSCRIBED";
        if (c.getBouncedAt() != null) return "HARD_BOUNCED";
        // GRANTED mà vẫn bị loại chỉ có thể do nước GDPR thiếu căn cứ/thời điểm đồng ý: nói rõ để nhân viên biết cần bổ sung
        // căn cứ, thay vì hiểu nhầm là khách chưa từng đồng ý.
        if (c.getMarketingConsent() == CrmConsent.GRANTED) return "CONSENT_UNDOCUMENTED";
        return c.getMarketingConsent() == CrmConsent.WITHDRAWN ? "CONSENT_WITHDRAWN" : "NO_CONSENT";
    }

    // ───────────────────────── đọc / huỷ ─────────────────────────

    @Transactional(readOnly = true)
    public List<CampaignView> list() {
        List<CrmCampaign> campaigns = campaignRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(0, LIST_LIMIT));
        Map<Integer, CrmMessageRepository.CampaignStatsRow> stats = statsFor(campaigns.stream().map(CrmCampaign::getId).toList());
        return campaigns.stream().map(c -> toView(c, stats.get(c.getId()))).toList();
    }

    /**
     * GET /campaigns có {@code page}: trả trang + tổng. WHY giữ {@link #list()} riêng: web cũ gọi không kèm page và
     * nhận mảng; đổi hình dạng sẽ làm màn hình cũ trắng dù backend mới chạy đúng.
     */
    @Transactional(readOnly = true)
    public PageResult<CampaignView> page(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<CrmCampaign> result = campaignRepository.findAll(
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id"))));
        List<Integer> ids = result.getContent().stream().map(CrmCampaign::getId).toList();
        Map<Integer, CrmMessageRepository.CampaignStatsRow> stats = statsFor(ids);
        List<CampaignView> items = result.getContent().stream().map(c -> toView(c, stats.get(c.getId()))).toList();
        return new PageResult<>(items, result.getNumber(), result.getSize(), result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public CampaignView get(Integer id) {
        return toView(require(id), statsFor(List.of(id)).get(id));
    }

    /**
     * Huỷ thư chưa gửi; thư đã gửi giữ nguyên (không thu hồi được). Huỷ lại một chiến dịch đã huỷ hoặc đã xong là không làm gì.
     *
     * <p>WHY UPDATE có điều kiện thay vì đọc rồi ghi: outbox có thể chuyển chiến dịch sang DONE ngay lúc người dùng bấm
     * huỷ; đọc-rồi-ghi sẽ ghi đè DONE bằng CANCELLED. Thư vừa được outbox giành thì {@code failQueuedOfCampaign} để yên,
     * outbox tự đóng nó khi thấy chiến dịch đã huỷ.</p>
     */
    @Transactional
    public CampaignView cancel(Integer id, Integer actorUserId) {
        CrmCampaign campaign = require(id);
        if (!campaign.getCreatedByUserId().equals(actorUserId) && !isAdmin(actorUserId)) {
            throw new ResourceNotFoundException("Không tìm thấy chiến dịch " + id);
        }
        LocalDateTime now = LocalDateTime.now();
        if (campaignRepository.cancelIfActive(id, now, actorUserId) > 0) {
            messageRepository.failQueuedOfCampaign(id, "Chiến dịch đã bị huỷ", now.minus(CrmOutboxService.LEASE));
            auditService.record(CrmAuditService.CAMPAIGN_CANCELLED, actorUserId, null, id, Map.of("campaignId", id));
        }
        // Các UPDATE trên xoá persistence context, nên đọc lại để có trạng thái mới nhất.
        return toView(require(id), statsFor(List.of(id)).get(id));
    }

    private boolean isAdmin(Integer userId) {
        return userRepository.findById(userId)
                .map(u -> u.getRoles() != null && u.getRoles().contains(UserRole.SYSTEM_ADMIN))
                .orElse(false);
    }

    // ───────────────────────── nội bộ ─────────────────────────

    private CrmCampaign require(Integer id) {
        return campaignRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chiến dịch " + id));
    }

    private CrmTemplate requireCampaignTemplate(Integer templateId) {
        CrmTemplate t = templateService.requireUsable(templateId);
        if (t.getKind() != CrmTemplateKind.CAMPAIGN) {
            // Template 1-1 không có chân thư huỷ đăng ký; chỉ template loại Chiến dịch mới dùng cho gửi hàng loạt.
            throw new BusinessException("CRM_TEMPLATE_NOT_CAMPAIGN", "Chỉ template loại Chiến dịch mới gửi hàng loạt được");
        }
        return t;
    }

    private Specification<CrmContact> eligibleSpec(Specification<CrmContact> base) {
        return base.and(eligibleOnly()).and(Specification.not(
                recentMarketingMail(LocalDateTime.now().minus(CrmCampaignDraftService.FREQUENCY_WINDOW))));
    }

    /**
     * Trần 7 ngày của chiến dịch. Thư tự động của chuỗi cũng là thư marketing nên tính chung khi
     * {@code app.crm.sequence.respect-campaign-cap=true} (mặc định): khách không nhận hai loại thư trong một tuần.
     */
    private Specification<CrmContact> recentMarketingMail(LocalDateTime cutoff) {
        Specification<CrmContact> recent = CrmContactSpecs.recentCampaignMail(cutoff);
        if (!sequenceConfig.respectCampaignCap()) return recent;
        return recent.or(CrmContactSpecs.recentSequenceMail(cutoff));
    }

    /** Số liệu của các chiến dịch trong một câu SQL. Chỉ đọc: chuyển sang DONE do {@code CrmOutboxService} làm. */
    private Map<Integer, CrmMessageRepository.CampaignStatsRow> statsFor(List<Integer> campaignIds) {
        if (campaignIds.isEmpty()) return Map.of();
        return messageRepository.summarizeCampaigns(campaignIds).stream()
                .collect(Collectors.toMap(CrmMessageRepository.CampaignStatsRow::getCampaignId, Function.identity()));
    }

    private CampaignView toView(CrmCampaign c, CrmMessageRepository.CampaignStatsRow row) {
        Integer id = c.getId();
        long queued = row == null ? 0 : row.getQueued();
        long delivered = row == null ? 0 : row.getDelivered();
        long bounced = row == null ? 0 : row.getBounced();
        long complained = row == null ? 0 : row.getComplained();
        long sentOnly = row == null ? 0 : row.getSentOnly();
        CampaignStats stats = new CampaignStats(row == null ? 0 : row.getTotal(), queued,
                sentOnly + delivered + bounced + complained, delivered, bounced, complained,
                row == null ? 0 : row.getFailed(), row == null ? 0 : row.getOpened(),
                row == null ? 0 : row.getClicked(), row == null ? 0 : row.getUnsubscribed());
        return new CampaignView(id, c.getName(), c.getTemplateId(), c.getStatus(), c.getCreatedAt(), c.getQueuedAt(), stats,
                c.getScheduledAt() == null ? null : c.getScheduledAt().atOffset(ZoneOffset.UTC),
                c.getCountry(), c.getExpectedCount(), c.getAudienceSavedViewId());
    }

    private String toJson(CampaignFilter filter) {
        try {
            return objectMapper.writeValueAsString(filter);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không ghi được bộ lọc chiến dịch", e);
        }
    }
}
