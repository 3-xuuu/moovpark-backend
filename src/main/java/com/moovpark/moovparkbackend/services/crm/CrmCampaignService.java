package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CampaignFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewCampaign;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignPreview;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignStats;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.SampleRecipient;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmCampaign;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.CrmTemplate;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.repositories.CrmCampaignRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactSpecs;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.CrmTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Chiến dịch gửi thư hàng loạt: xem trước người nhận, tạo (chụp người nhận thành hàng đợi), theo dõi, huỷ.
 *
 * <p>Ba lớp chặn gửi nhầm người, theo thứ tự: (1) lúc xem trước/tạo chỉ chọn khách đủ điều kiện — không huỷ đăng ký,
 * không bounce, không báo spam, và không mang tag "chưa đồng ý nhận bản tin"; (2) {@code expectedCount} chặn tạo từ
 * bản xem trước đã cũ; (3) lúc gửi {@code CrmOutboxService} kiểm tra lại từng khách.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmCampaignService {

    /** Trần mỗi chiến dịch: chặn tay trượt (chọn nhầm bộ lọc rỗng trên danh sách lớn) và giữ hàng đợi gửi dưới kiểm soát. */
    public static final int MAX_RECIPIENTS = 5000;
    private static final int SAMPLE_SIZE = 5;
    private static final int LIST_LIMIT = 50;

    private final CrmCampaignRepository campaignRepository;
    private final CrmContactRepository contactRepository;
    private final CrmMessageRepository messageRepository;
    private final CrmTemplateRepository templateRepository;
    private final CrmTemplateRenderer renderer;
    private final UnsubscribeTokenService unsubscribeTokens;
    private final ObjectMapper objectMapper;
    private final SecureRandom random = new SecureRandom();

    @Value("${app.crm.mail.campaign-from}")
    private String campaignFrom;

    /** Tên công ty + địa chỉ in ở chân mọi thư chiến dịch. Resend yêu cầu; để trống thì không tạo được chiến dịch. */
    @Value("${app.crm.mail.sender-identity:}")
    private String senderIdentity;

    // ───────────────────────── xem trước ─────────────────────────

    @Transactional(readOnly = true)
    public CampaignPreview preview(PreviewCampaign request) {
        requireCampaignTemplate(request.templateId());
        Specification<CrmContact> base = baseSpec(request.filter());

        long matching = contactRepository.count(base);
        long blocked = contactRepository.count(base.and(CrmContactSpecs.blockedFromCampaigns()));
        Specification<CrmContact> eligibleSpec = eligibleSpec(base);
        long eligible = contactRepository.count(eligibleSpec);

        List<SampleRecipient> sample = contactRepository.findAll(eligibleSpec, PageRequest.of(0, SAMPLE_SIZE)).stream()
                .map(c -> new SampleRecipient(c.getCenterName(), c.getContactName(), CrmContactService.maskEmail(c.getEmail())))
                .toList();
        return new CampaignPreview((int) matching, (int) eligible, (int) blocked,
                (int) (matching - blocked - eligible), MAX_RECIPIENTS, sample);
    }

    // ───────────────────────── tạo ─────────────────────────

    @Transactional
    public CampaignView create(CreateCampaign request, Integer actorUserId) {
        if (senderIdentity == null || senderIdentity.isBlank()) {
            throw new BusinessException("CRM_CAMPAIGN_NOT_CONFIGURED",
                    "Chưa cấu hình tên và địa chỉ công ty (APP_CRM_SENDER_IDENTITY) để in ở chân thư chiến dịch");
        }
        CrmTemplate template = requireCampaignTemplate(request.templateId());
        List<CrmContact> recipients = contactRepository.findAll(eligibleSpec(baseSpec(request.filter())),
                PageRequest.of(0, MAX_RECIPIENTS + 1)).getContent();

        if (recipients.isEmpty()) {
            throw new BusinessException("CRM_CAMPAIGN_NO_RECIPIENTS", "Không có khách nào đủ điều kiện nhận chiến dịch này");
        }
        if (recipients.size() > MAX_RECIPIENTS) {
            throw new BusinessException("CRM_CAMPAIGN_TOO_MANY",
                    "Chiến dịch tối đa " + MAX_RECIPIENTS + " người nhận. Hãy thu hẹp bộ lọc");
        }
        if (recipients.size() != request.expectedCount()) {
            throw new BusinessException("CRM_CAMPAIGN_STALE",
                    "Danh sách người nhận đã thay đổi (" + recipients.size() + " thay vì " + request.expectedCount()
                            + "). Hãy xem trước lại");
        }

        LocalDateTime now = LocalDateTime.now();
        CrmCampaign campaign = campaignRepository.save(CrmCampaign.builder()
                .name(request.name().trim()).templateId(template.getId()).filters(toJson(request.filter()))
                .createdByUserId(actorUserId).queuedAt(now).build());

        List<CrmMessage> messages = new ArrayList<>(recipients.size());
        for (CrmContact c : recipients) {
            // Mỗi khách một token huỷ đăng ký riêng, ghi sẵn vào chân thư lúc xếp hàng.
            CrmTemplateRenderer.Rendered mail = renderer.render(template, c, unsubscribeTokens.url(c.getId(), campaign.getId()), senderIdentity);
            messages.add(CrmMessage.builder()
                    .contactId(c.getId()).campaignId(campaign.getId()).templateId(template.getId())
                    .direction(CrmMessageDirection.OUT).status(CrmMessageStatus.QUEUED)
                    .fromAddress(campaignFrom).subject(mail.subject()).html(mail.html()).textBody(mail.text())
                    .replyToken(newReplyToken()).sentByUserId(actorUserId).build());
        }
        messageRepository.saveAll(messages);
        return toView(campaign, statsFor(List.of(campaign.getId())).get(campaign.getId()));
    }

    // ───────────────────────── đọc / huỷ ─────────────────────────

    @Transactional(readOnly = true)
    public List<CampaignView> list() {
        List<CrmCampaign> campaigns = campaignRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(0, LIST_LIMIT));
        Map<Integer, CrmMessageRepository.CampaignStatsRow> stats = statsFor(campaigns.stream().map(CrmCampaign::getId).toList());
        return campaigns.stream().map(c -> toView(c, stats.get(c.getId()))).toList();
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
        require(id); // 404 nếu không có
        LocalDateTime now = LocalDateTime.now();
        if (campaignRepository.cancelIfActive(id, now, actorUserId) > 0) {
            messageRepository.failQueuedOfCampaign(id, "Chiến dịch đã bị huỷ", now.minus(CrmOutboxService.LEASE));
        }
        // Các UPDATE trên xoá persistence context, nên đọc lại để có trạng thái mới nhất.
        return toView(require(id), statsFor(List.of(id)).get(id));
    }

    // ───────────────────────── nội bộ ─────────────────────────

    private CrmCampaign require(Integer id) {
        return campaignRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chiến dịch " + id));
    }

    private CrmTemplate requireCampaignTemplate(Integer templateId) {
        CrmTemplate t = templateRepository.findById(templateId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy template " + templateId));
        if (t.getArchivedAt() != null) {
            throw new BusinessException("CRM_TEMPLATE_ARCHIVED", "Template này đã được lưu trữ");
        }
        if (t.getKind() != CrmTemplateKind.CAMPAIGN) {
            // Template 1-1 không có chân thư huỷ đăng ký; chỉ template loại Chiến dịch mới dùng cho gửi hàng loạt.
            throw new BusinessException("CRM_TEMPLATE_NOT_CAMPAIGN", "Chỉ template loại Chiến dịch mới gửi hàng loạt được");
        }
        return t;
    }

    private Specification<CrmContact> baseSpec(CampaignFilter f) {
        LocalDateTime silentBefore = f.silentDays() == null ? null : LocalDateTime.now().minusDays(f.silentDays());
        String tag = f.tag() == null ? null : CrmContactService.normalizeTag(f.tag());
        return CrmContactSpecs.matching(f.stage(), f.source(), null, false, f.province(), f.minScore(), silentBefore, tag, f.q());
    }

    private Specification<CrmContact> eligibleSpec(Specification<CrmContact> base) {
        return base
                .and(Specification.not(CrmContactSpecs.blockedFromCampaigns()))
                .and(Specification.not(CrmContactSpecs.withoutNewsletterConsent(CrmInquiryService.NO_NEWSLETTER_TAG)));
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
        return new CampaignView(id, c.getName(), c.getTemplateId(), c.getStatus(), c.getCreatedAt(), c.getQueuedAt(), stats);
    }

    private String toJson(CampaignFilter filter) {
        try {
            return objectMapper.writeValueAsString(filter);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không ghi được bộ lọc chiến dịch", e);
        }
    }

    private String newReplyToken() {
        byte[] bytes = new byte[16];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
