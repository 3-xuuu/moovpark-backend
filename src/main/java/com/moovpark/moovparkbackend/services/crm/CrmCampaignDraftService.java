package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CampaignFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ScheduleCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveCampaignDraft;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.TestCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.UpdateCampaignDraft;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignAudiencePreview;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.RenderedPreview;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.SampleRecipient;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.SavedFilter;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TestSent;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.models.CrmCampaign;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmSavedView;
import com.moovpark.moovparkbackend.models.CrmTemplate;
import com.moovpark.moovparkbackend.models.enums.CrmCampaignExclusionReason;
import com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus;
import com.moovpark.moovparkbackend.models.enums.CrmConsent;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmCampaignRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactSpecs;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.CrmSavedViewRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import jakarta.persistence.EntityManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Chiến dịch v2: nháp, hẹn giờ, thị trường, xem trước người nhận và xếp hàng bằng JDBC batch.
 *
 * <p>Luồng trạng thái giữ đúng CHECK constraint cũ: DRAFT (có thể đã có {@code scheduled_at}) → QUEUED → SENDING →
 * DONE/CANCELLED. Không thêm trạng thái vào enum để app cũ vẫn đọc được schema mới.</p>
 *
 * <p>WHY tách khỏi {@link CrmCampaignService}: phần cũ là API "tạo và gửi ngay" mà web đang dùng; phần này là nháp + hẹn
 * giờ. Giữ hai đường riêng để không đổi hành vi shim cũ, nhưng dùng chung quy tắc loại người nhận và mẫu thư.</p>
 *
 * <p>Người nhận luôn tính bằng phạm vi của NGƯỜI TẠO. Chỉ creator hoặc SYSTEM_ADMIN được sửa/xoá/hẹn giờ/gửi; admin
 * vẫn dùng phạm vi người tạo để không mở rộng audience ngoài vùng người lập chiến dịch.</p>
 */
@Slf4j
@Service
public class CrmCampaignDraftService {

    /** Trần mỗi chiến dịch, giống API cũ. */
    private static final int MAX_RECIPIENTS = CrmCampaignService.MAX_RECIPIENTS;
    private static final int MAX_RECORDED_EXCLUSIONS = CrmCampaignService.MAX_RECORDED_EXCLUSIONS;
    /** Cỡ lô JDBC: một transaction nhưng chỉ giữ 500 dòng trong bộ nhớ mỗi lần. */
    private static final int BATCH = 500;
    private static final int SAMPLE_SIZE = 5;
    private static final int DUE_BATCH = 20;
    private static final int TEST_SENDS_PER_DAY = 20;
    private static final Duration MIN_SCHEDULE = Duration.ofMinutes(1);
    private static final Duration MAX_SCHEDULE = Duration.ofDays(30);
    /** Trần tần suất: một khách không nhận quá một thư chiến dịch trong 7 ngày. */
    static final Duration FREQUENCY_WINDOW = Duration.ofDays(7);
    /** Link huỷ giả khi xem trước/gửi thử: không ký token thật cho khách chưa chắc nhận. */
    private static final String PREVIEW_UNSUBSCRIBE_URL = "https://moovpark.com/unsubscribe/preview";

    private final CrmCampaignRepository campaignRepository;
    private final CrmContactRepository contactRepository;
    private final CrmMessageRepository messageRepository;
    private final CrmSavedViewRepository savedViewRepository;
    private final CrmAuditEventRepository auditRepository;
    private final CrmCampaignService campaignService;
    private final CrmTemplateService templateService;
    private final CrmTemplateRenderer renderer;
    private final CrmUserNames userNames;
    private final CrmAuditService auditService;
    private final UnsubscribeTokenService unsubscribeTokens;
    private final CrmScopeService scopeService;
    private final UserRepository userRepository;
    private final CrmMarkets markets;
    private final CrmSequenceConfig sequenceConfig;
    private final ObjectMapper objectMapper;
    private final JdbcTemplate jdbc;
    private final EntityManager em;
    private final TransactionTemplate tx;
    private final MailGateway mailGateway;

    @Value("${app.crm.mail.campaign-from}")
    private String campaignFrom;

    @Value("${app.crm.mail.sender-identity:}")
    private String senderIdentity;

    @org.springframework.beans.factory.annotation.Autowired
    private CrmBrandKitService brandKits;

    @Value("${app.crm.mail.provider:log}")
    private String mailProvider;

    public CrmCampaignDraftService(CrmCampaignRepository campaignRepository, CrmContactRepository contactRepository,
                                   CrmMessageRepository messageRepository, CrmSavedViewRepository savedViewRepository,
                                   CrmAuditEventRepository auditRepository, CrmCampaignService campaignService,
                                   CrmTemplateService templateService, CrmTemplateRenderer renderer, CrmUserNames userNames,
                                   CrmAuditService auditService, UnsubscribeTokenService unsubscribeTokens,
                                   CrmScopeService scopeService, UserRepository userRepository, CrmMarkets markets,
                                   CrmSequenceConfig sequenceConfig, ObjectMapper objectMapper, JdbcTemplate jdbc,
                                   EntityManager em, PlatformTransactionManager transactionManager, MailGateway mailGateway) {
        this.campaignRepository = campaignRepository;
        this.contactRepository = contactRepository;
        this.messageRepository = messageRepository;
        this.savedViewRepository = savedViewRepository;
        this.auditRepository = auditRepository;
        this.campaignService = campaignService;
        this.templateService = templateService;
        this.renderer = renderer;
        this.userNames = userNames;
        this.auditService = auditService;
        this.unsubscribeTokens = unsubscribeTokens;
        this.scopeService = scopeService;
        this.userRepository = userRepository;
        this.markets = markets;
        this.sequenceConfig = sequenceConfig;
        this.objectMapper = objectMapper;
        this.jdbc = jdbc;
        this.em = em;
        this.tx = new TransactionTemplate(transactionManager);
        this.mailGateway = mailGateway;
    }

    // ───────────────────────── nháp ─────────────────────────

    /**
     * Tạo nháp; không tạo thư, không gửi. Cùng {@code clientRequestId} + cùng actor + cùng payload trả lại nháp đã tạo.
     * Unique index là chốt chặn race; check-then-insert chỉ là đường nhanh.
     */
    public CampaignView createDraft(SaveCampaignDraft request, Integer actorUserId) {
        String clientRequestId = trimToNull(request.clientRequestId());
        if (clientRequestId != null) {
            var existing = campaignRepository.findByClientRequestId(clientRequestId);
            if (existing.isPresent()) return existingDraft(existing.get(), request, actorUserId);
        }
        try {
            Integer id = tx.execute(status -> createDraftInTx(request, actorUserId, clientRequestId));
            return campaignService.get(id);
        } catch (DataIntegrityViolationException unique) {
            if (clientRequestId == null) throw unique;
            CrmCampaign existing = campaignRepository.findByClientRequestId(clientRequestId)
                    .orElseThrow(() -> unique);
            return existingDraft(existing, request, actorUserId);
        }
    }

    private Integer createDraftInTx(SaveCampaignDraft request, Integer actorUserId, String clientRequestId) {
        CrmTemplate template = requireCampaignTemplate(request.templateId());
        ResolvedAudience audience = resolveAudience(request.filter(), request.audienceSavedViewId(), actorUserId);
        CrmCampaign campaign = CrmCampaign.builder()
                .name(request.name().trim())
                .templateId(template.getId())
                .filters(toJson(audience.filter()))
                .status(CrmCampaignStatus.DRAFT)
                .country(normalizeCountry(request.country()))
                .audienceSavedViewId(audience.savedViewId())
                .expectedCount(request.expectedCount())
                .clientRequestId(clientRequestId)
                .createdByUserId(actorUserId)
                .build();
        snapshotContent(campaign, template);
        return campaignRepository.saveAndFlush(campaign).getId();
    }

    /** Cùng khoá nhưng khác actor/payload là xung đột, không được trả chiến dịch của người khác. */
    private CampaignView existingDraft(CrmCampaign existing, SaveCampaignDraft request, Integer actorUserId) {
        if (!existing.getCreatedByUserId().equals(actorUserId)) {
            throw new ConflictException("CRM_CAMPAIGN_REQUEST_ID_CONFLICT",
                    "Mã yêu cầu đã dùng cho chiến dịch của người khác");
        }
        String country = normalizeCountry(request.country());
        ResolvedAudience audience = resolveAudience(request.filter(), request.audienceSavedViewId(), actorUserId);
        boolean same = existing.getName().equals(request.name().trim())
                && existing.getTemplateId().equals(request.templateId())
                && Objects.equals(existing.getCountry(), country)
                && Objects.equals(existing.getAudienceSavedViewId(), audience.savedViewId())
                && Objects.equals(existing.getExpectedCount(), request.expectedCount())
                && existing.getFilters().equals(toJson(audience.filter()));
        if (!same) {
            throw new ConflictException("CRM_CAMPAIGN_REQUEST_ID_CONFLICT",
                    "Mã yêu cầu đã dùng cho một chiến dịch có nội dung khác");
        }
        return campaignService.get(existing.getId());
    }

    /** Sửa nháp. Sửa nội dung sau khi đã hẹn giờ thì bỏ lịch: không gửi bản mới mà người dùng chưa xem lại. */
    @Transactional
    public CampaignView updateDraft(Integer id, UpdateCampaignDraft request, Integer actorUserId) {
        CrmCampaign campaign = requireDraftForActorForUpdate(id, actorUserId);
        CrmTemplate template = requireCampaignTemplate(request.templateId());
        ResolvedAudience audience = resolveAudience(request.filter(), request.audienceSavedViewId(), actorUserId);
        campaign.setName(request.name().trim());
        campaign.setTemplateId(template.getId());
        campaign.setFilters(toJson(audience.filter()));
        campaign.setAudienceSavedViewId(audience.savedViewId());
        campaign.setCountry(normalizeCountry(request.country()));
        campaign.setExpectedCount(request.expectedCount());
        snapshotContent(campaign, template);
        campaign.setScheduledAt(null);
        campaign.setScheduleRequestId(null);
        CrmCampaign saved = campaignRepository.save(campaign);
        auditService.record(CrmAuditService.CAMPAIGN_DRAFT_UPDATED, actorUserId, null, saved.getId(),
                Map.of("templateId", saved.getTemplateId(), "country", saved.getCountry()));
        return campaignService.get(saved.getId());
    }

    @Transactional
    public void deleteDraft(Integer id, Integer actorUserId) {
        CrmCampaign campaign = requireDraftForActorForUpdate(id, actorUserId);
        // Chỉ DRAFT mới tới đây; DRAFT không có crm_messages nên không mất dấu thư đã gửi.
        auditService.record(CrmAuditService.CAMPAIGN_DRAFT_DELETED, actorUserId, null, id,
                Map.of("campaignId", id));
        campaignRepository.delete(campaign);
    }

    // ───────────────────────── xem trước ─────────────────────────

    /** Xem trước người nhận; người xem phải là creator hoặc admin. Chỉ áp dụng cho chiến dịch nháp. */
    @Transactional(readOnly = true)
    public CampaignAudiencePreview audiencePreview(Integer id, Integer actorUserId) {
        CrmCampaign campaign = requireDraftForActor(id, actorUserId);
        return audiencePreview(campaign, creatorScope(campaign));
    }

    /** Dành cho test/service cũ không có actor; vẫn dùng phạm vi người tạo. */
    @Transactional(readOnly = true)
    public CampaignAudiencePreview audiencePreview(Integer id) {
        CrmCampaign campaign = require(id);
        requireDraftStatus(campaign);
        return audiencePreview(campaign, creatorScope(campaign));
    }

    /** Dành cho test kiểm ranh giới phạm vi mà không phải bật cờ toàn cục. */
    @Transactional(readOnly = true)
    CampaignAudiencePreview audiencePreview(Integer id, CrmScope scopeOverride) {
        CrmCampaign campaign = require(id);
        requireDraftStatus(campaign);
        return audiencePreview(campaign, scopeOverride);
    }

    private CampaignAudiencePreview audiencePreview(CrmCampaign campaign, CrmScope scope) {
        CrmTemplate template = requireTemplateForCampaign(campaign);
        ContactFilter filter = parseFilter(campaign.getFilters());
        Specification<CrmContact> base = CrmContactSpecs.fromFilter(filter, campaign.getCreatedByUserId(), scope);
        Specification<CrmContact> inMarket = inMarket(campaign.getCountry());
        Specification<CrmContact> inMarketBase = base.and(inMarket);

        long matching = contactRepository.count(base);
        // Phần bù trong cùng tập base: tránh NOT(country = 'X') trả NULL cho khách chưa có nước và bị mất khỏi cả hai số.
        long inMarketMatching = contactRepository.count(inMarketBase);
        long outOfMarket = campaign.getCountry() == null ? 0 : matching - inMarketMatching;

        Specification<CrmContact> complained = complained();
        Specification<CrmContact> unsubscribed = unsubscribed().and(Specification.not(complained));
        Specification<CrmContact> bounced = bounced().and(Specification.not(complained)).and(Specification.not(unsubscribed()));

        long complainedCount = contactRepository.count(inMarketBase.and(complained));
        long unsubscribedCount = contactRepository.count(inMarketBase.and(unsubscribed));
        long bouncedCount = contactRepository.count(inMarketBase.and(bounced));
        long blocked = complainedCount + unsubscribedCount + bouncedCount;

        Specification<CrmContact> notBlocked = Specification.not(CrmContactSpecs.blockedFromCampaigns());
        Specification<CrmContact> consent = CrmContactSpecs.consentGranted(markets.gdprCountries());
        Specification<CrmContact> noBlocked = inMarketBase.and(notBlocked);

        Set<String> gdpr = markets.gdprCountries();
        long gdprNoBasis = contactRepository.count(noBlocked.and(gdprNoBasis(gdpr)));
        long withdrawn = contactRepository.count(noBlocked.and(consentState(CrmConsent.WITHDRAWN)));
        long neverConsented = contactRepository.count(noBlocked.and(consentState(CrmConsent.NOT_GIVEN)));
        long noConsent = gdprNoBasis + withdrawn + neverConsented;

        Specification<CrmContact> beforeFrequency = noBlocked.and(consent);
        LocalDateTime cutoff = LocalDateTime.now().minus(FREQUENCY_WINDOW);
        Specification<CrmContact> recentMail = recentMarketingMail(cutoff);
        long frequencyCapped = contactRepository.count(beforeFrequency.and(recentMail));
        Specification<CrmContact> remaining = beforeFrequency.and(Specification.not(recentMail));
        long remainingCount = contactRepository.count(remaining);
        // Tối đa 5000 người nhận nên render đủ tới 5001 để đếm biến thiếu chính xác. Trên 5001 chỉ quét phần đầu và
        // chắc chắn overLimit, không dựng HTML cho hàng trăm nghìn khách.
        boolean scannedAll = remainingCount <= MAX_RECIPIENTS + 1;
        int scanLimit = (int) Math.min(remainingCount, MAX_RECIPIENTS + 1);
        List<CrmContact> candidates = scanLimit == 0 ? List.of() : contactRepository.findAll(remaining,
                PageRequest.of(0, scanLimit, Sort.by("id"))).getContent();
        var names = userNames.namesOf(nameIds(candidates, campaign.getCreatedByUserId()));
        Map<String, Integer> missingByVariable = new LinkedHashMap<>();
        CrmTemplateRenderer.VARIABLES.forEach(v -> missingByVariable.put(v, 0));
        List<SampleRecipient> sample = new ArrayList<>();
        int missingCount = 0;
        for (CrmContact contact : candidates) {
            CrmTemplateRenderer.Rendered mail = renderCampaign(campaign, template, contact, PREVIEW_UNSUBSCRIBE_URL,
                    senderIdentity, CrmUserNames.context(names, campaign.getCreatedByUserId(), contact.getOwnerUserId()));
            if (!mail.missing().isEmpty()) {
                missingCount++;
                mail.missing().forEach(v -> missingByVariable.merge(v, 1, Integer::sum));
            } else if (sample.size() < SAMPLE_SIZE) {
                sample.add(new SampleRecipient(contact.getCenterName(), contact.getContactName(),
                        CrmContactService.maskEmail(contact.getEmail())));
            }
        }
        long eligible = Math.max(0, remainingCount - missingCount);
        boolean overLimit = !scannedAll || eligible > MAX_RECIPIENTS;

        Map<String, Integer> byReason = emptyReasonCounts();
        put(byReason, CrmCampaignExclusionReason.OUT_OF_MARKET, outOfMarket);
        put(byReason, CrmCampaignExclusionReason.COMPLAINED, complainedCount);
        put(byReason, CrmCampaignExclusionReason.UNSUBSCRIBED, unsubscribedCount);
        put(byReason, CrmCampaignExclusionReason.HARD_BOUNCED, bouncedCount);
        put(byReason, CrmCampaignExclusionReason.GDPR_NO_BASIS, gdprNoBasis);
        put(byReason, CrmCampaignExclusionReason.CONSENT_WITHDRAWN, withdrawn);
        put(byReason, CrmCampaignExclusionReason.NO_CONSENT, neverConsented);
        put(byReason, CrmCampaignExclusionReason.FREQUENCY_CAP, frequencyCapped);
        put(byReason, CrmCampaignExclusionReason.MISSING_VARIABLES, missingCount);
        boolean stale = campaign.getExpectedCount() != null && campaign.getExpectedCount() != eligible;
        return new CampaignAudiencePreview((int) Math.min(matching, Integer.MAX_VALUE), (int) Math.min(eligible, Integer.MAX_VALUE),
                (int) Math.min(outOfMarket, Integer.MAX_VALUE), (int) Math.min(blocked, Integer.MAX_VALUE),
                (int) Math.min(noConsent, Integer.MAX_VALUE), (int) Math.min(frequencyCapped, Integer.MAX_VALUE),
                missingCount, MAX_RECIPIENTS, campaign.getExpectedCount(), stale, overLimit,
                byReason, missingByVariable, sample);
    }

    /** Xem trước thư của chiến dịch cho một khách (hoặc dữ liệu mẫu nếu không truyền khách). */
    @Transactional(readOnly = true)
    public RenderedPreview emailPreview(Integer id, Integer contactId, CrmScope actorScope) {
        CrmCampaign campaign = requireAccessible(id, actorScope == null ? null : actorScope.userId());
        CrmTemplate template = requireTemplateForCampaign(campaign);
        CrmScope creatorScope = creatorScope(campaign);
        CrmContact contact = contactId == null ? sampleContact()
                : requireVisibleContact(contactId, creatorScope, actorScope);
        var context = new CrmTemplateRenderer.Context(userNames.nameOf(campaign.getCreatedByUserId()),
                userNames.nameOf(contact.getOwnerUserId()));
        CrmTemplateRenderer.Rendered out = renderCampaign(campaign, template, contact, PREVIEW_UNSUBSCRIBE_URL,
                senderIdentity, context);
        return new RenderedPreview(out.subject(), out.html(), out.missing());
    }

    /** Overload cho test/service cũ: người xem mặc định là người tạo. */
    @Transactional(readOnly = true)
    public RenderedPreview emailPreview(Integer id, Integer contactId) {
        CrmCampaign campaign = require(id);
        return emailPreview(id, contactId, creatorScope(campaign));
    }

    // ───────────────────────── gửi thử ─────────────────────────

    /**
     * Gửi bản thử tới CHÍNH email người bấm. Không tạo {@code crm_messages}, không vào báo cáo chiến dịch; giới hạn
     * 20 lần/ngày/người. Dòng TEST_SEND là "vé" giữ quota, xoá nếu gửi lỗi để không tiêu lượt thành công.
     */
    public TestSent sendTest(Integer id, TestCampaign request, Integer actorUserId, String actorEmail, CrmScope actorScope) {
        if (actorEmail == null || actorEmail.isBlank()) {
            throw new BusinessException("CRM_TEST_NO_EMAIL", "Tài khoản của bạn chưa có email để nhận thư thử");
        }
        CrmCampaign campaign = requireAccessible(id, actorUserId);
        CrmTemplate template = requireTemplateForCampaign(campaign);
        CrmScope creatorScope = creatorScope(campaign);
        CrmScope effectiveScope = actorScope == null ? creatorScope : actorScope;
        Integer contactId = request == null ? null : request.contactId();
        CrmContact contact = contactId == null ? sampleContact()
                : requireVisibleContact(contactId, creatorScope, effectiveScope);
        var names = userNames.namesOf(java.util.Arrays.asList(actorUserId, contact.getOwnerUserId()));
        CrmTemplateRenderer.Rendered mail = renderCampaign(campaign, template, contact, PREVIEW_UNSUBSCRIBE_URL,
                senderIdentity, CrmUserNames.context(names, actorUserId, contact.getOwnerUserId()));

        var reservation = tx.execute(status -> {
            // Khoá theo actor: hai request bấm liên tiếp không cùng đọc count rồi cùng vượt trần 20.
            jdbc.queryForList("SELECT pg_advisory_xact_lock(hashtext('crm.test.send'), ?)", actorUserId);
            long today = auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                    actorUserId, CrmAuditService.TEST_SEND, LocalDate.now().atStartOfDay());
            if (today >= TEST_SENDS_PER_DAY) {
                throw new BusinessException("CRM_TEST_LIMIT",
                        "Hôm nay bạn đã gửi thử " + TEST_SENDS_PER_DAY + " thư, hãy thử lại vào ngày mai");
            }
            return auditService.record(CrmAuditService.TEST_SEND, actorUserId, contact.getId(), id,
                    Map.of("campaignId", id, "templateId", template.getId()));
        });

        try {
            mailGateway.send(new MailGateway.OutboundMail("campaign-test-" + UUID.randomUUID(), fromFor(campaign.getCountry()),
                    actorEmail.trim(), null, "[TEST] " + mail.subject(), mail.html(), mail.text(), Map.of(), Map.of()));
        } catch (RuntimeException ex) {
            tx.executeWithoutResult(status -> {
                auditRepository.deleteById(reservation.getId());
                auditService.record(CrmAuditService.TEST_SEND_FAILED, actorUserId, contact.getId(), id,
                        Map.of("campaignId", id, "error", ex.getClass().getSimpleName()));
            });
            throw new BusinessException("CRM_TEST_SEND_FAILED", "Gửi thử thất bại, chưa trừ lượt thử");
        }
        return new TestSent(CrmContactService.maskEmail(actorEmail), !"log".equalsIgnoreCase(mailProvider));
    }

    /** Overload cho test/service cũ: dùng phạm vi người tạo. */
    public TestSent sendTest(Integer id, TestCampaign request, Integer actorUserId, String actorEmail) {
        return sendTest(id, request, actorUserId, actorEmail, null);
    }

    // ───────────────────────── hẹn giờ / gửi ─────────────────────────

    /**
     * Đặt lịch theo GIỜ CỦA THỊ TRƯỜNG: client gửi giờ địa phương của nước chiến dịch, server đổi sang UTC để lưu
     * {@code scheduled_at}. Chưa đổi status; job hẹn giờ mới chuyển DRAFT → QUEUED.
     *
     * <p>DST: Java resolve giờ không tồn tại bằng cách dời tới giờ hợp lệ kế tiếp (gap), và chọn offset sớm hơn khi
     * giờ lặp lại (overlap). Policy này được ghi ở {@link #toUtc(LocalDateTime, ZoneId)}.</p>
     */
    public CampaignView schedule(Integer id, ScheduleCampaign request, Integer actorUserId) {
        try {
            return tx.execute(status -> scheduleInTx(id, request, actorUserId));
        } catch (DataIntegrityViolationException duplicate) {
            // Unique schedule_request_id: hai request song song, một thắng; bên thua nhận 409 nghiệp vụ thay vì 500.
            throw new ConflictException("CRM_CAMPAIGN_SCHEDULE_CONFLICT",
                    "Mã yêu cầu hẹn giờ vừa được dùng cho một chiến dịch khác");
        }
    }

    private CampaignView scheduleInTx(Integer id, ScheduleCampaign request, Integer actorUserId) {
        CrmCampaign campaign = requireDraftForActorForUpdate(id, actorUserId);
        // Chặn ngay từ lúc hẹn: thiếu sender identity mà để job tới hạn mới bỏ lịch là im lặng với người dùng.
        requireSenderIdentity();
        String scheduleRequestId = trimToNull(request.scheduleRequestId());
        if (scheduleRequestId != null) {
            var existing = campaignRepository.findByScheduleRequestId(scheduleRequestId);
            if (existing.isPresent() && !existing.get().getId().equals(id)) {
                throw new ConflictException("CRM_CAMPAIGN_SCHEDULE_CONFLICT",
                        "Mã yêu cầu hẹn giờ đã dùng cho chiến dịch khác");
            }
            if (existing.isPresent()) return campaignService.get(id);
        }
        requireSupportedCountry(campaign.getCountry());

        if (request.expectedCount() == null) {
            throw new BusinessException("CRM_CAMPAIGN_EXPECTED_REQUIRED",
                    "Cần xác nhận số người nhận trước khi hẹn giờ");
        }
        Integer expected = request.expectedCount();
        campaign.setExpectedCount(expected);
        campaignRepository.saveAndFlush(campaign);

        // Xác nhận lại người nhận NGAY LÚC HẸN: nếu đã lệch từ bản xem trước thì đừng đặt lịch rồi gửi sai nhóm.
        CampaignAudiencePreview preview = audiencePreview(campaign, creatorScope(campaign));
        if (preview.overLimit()) {
            throw new BusinessException("CRM_CAMPAIGN_TOO_MANY",
                    "Chiến dịch tối đa " + MAX_RECIPIENTS + " người nhận. Hãy thu hẹp bộ lọc");
        }
        if (preview.eligible() == 0) {
            throw new BusinessException("CRM_CAMPAIGN_NO_RECIPIENTS", "Không có khách nào đủ điều kiện nhận chiến dịch này");
        }
        if (preview.eligible() != expected) {
            throw new BusinessException("CRM_CAMPAIGN_STALE",
                    "Danh sách người nhận đã thay đổi (" + preview.eligible() + " thay vì " + expected
                            + "). Hãy xem trước lại");
        }

        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime sendAtUtc = toUtc(request.scheduledAt(), markets.calendarFor(campaign.getCountry()).zone());
        if (sendAtUtc.isBefore(nowUtc.plus(MIN_SCHEDULE)) || sendAtUtc.isAfter(nowUtc.plus(MAX_SCHEDULE))) {
            throw new BusinessException("CRM_SCHEDULE_INVALID", "Hẹn giờ gửi từ 1 phút đến 30 ngày kể từ bây giờ");
        }
        campaign.setScheduledAt(sendAtUtc);
        campaign.setScheduleRequestId(scheduleRequestId);
        campaignRepository.save(campaign);
        auditService.record(CrmAuditService.CAMPAIGN_SCHEDULED, actorUserId, null, id,
                Map.of("scheduledAtUtc", sendAtUtc.toString()));
        return campaignService.get(id);
    }

    /** Gửi ngay một nháp: phải có expectedCount đã xác nhận, rồi giành chiến dịch và dựng thư. */
    @Transactional
    public CampaignView sendDraft(Integer id, Integer actorUserId) {
        CrmCampaign campaign = requireDraftForActor(id, actorUserId);
        if (campaign.getExpectedCount() == null) {
            throw new ConflictException("CRM_CAMPAIGN_EXPECTED_REQUIRED",
                    "Cần xem trước và xác nhận số người nhận trước khi gửi");
        }
        boolean queued = queueOne(id, LocalDateTime.now(ZoneOffset.UTC), true);
        if (queued) {
            auditService.record(CrmAuditService.CAMPAIGN_SENT, actorUserId, null, id, Map.of("campaignId", id));
        }
        return campaignService.get(id);
    }

    /**
     * Job hẹn giờ: chiến dịch DRAFT tới hạn được xếp hàng. {@code nowUtc} là UTC, khớp cột {@code scheduled_at}.
     * Mỗi chiến dịch một transaction; lỗi nghiệp vụ (người nhận lệch, mẫu bị lưu trữ...) thì BỎ LỊCH và giữ DRAFT cho
     * người dùng sửa. Lỗi hạ tầng thì giữ lịch để tick sau thử lại, không làm chết cả lô.
     */
    public int queueDueScheduled(LocalDateTime nowUtc) {
        int queued = 0;
        for (Integer id : campaignRepository.findDueScheduledIds(nowUtc, DUE_BATCH)) {
            try {
                Boolean done = tx.execute(status -> queueOne(id, nowUtc, false));
                if (Boolean.TRUE.equals(done)) queued++;
            } catch (BusinessException | ConflictException ex) {
                String code = ex instanceof BusinessException b ? b.getErrorCode() : ((ConflictException) ex).getErrorCode();
                tx.executeWithoutResult(status -> {
                    campaignRepository.clearSchedule(id);
                    // Bỏ lịch không được im lặng: ghi audit để người tạo thấy vì sao chiến dịch không gửi.
                    auditService.record(CrmAuditService.CAMPAIGN_SCHEDULE_STALE, null, null, id,
                            Map.of("errorCode", code, "message", String.valueOf(ex.getMessage())));
                });
                log.warn("[CRM-CAMPAIGN] bỏ lịch chiến dịch {}: {} ({})", id, ex.getMessage(), code);
            } catch (RuntimeException ex) {
                log.error("[CRM-CAMPAIGN] xếp hàng chiến dịch {} lỗi tạm, giữ lịch: {}", id, ex.getClass().getSimpleName());
            }
        }
        return queued;
    }

    /**
     * Một chiến dịch DRAFT → QUEUED. Toàn bộ người nhận và thư nằm trong MỘT transaction: hoặc cả chiến dịch vào hàng
     * đợi, hoặc không gì cả. JDBC batch 500 chỉ để giới hạn bộ nhớ/round-trip, không phải nhiều transaction.
     *
     * <p>KHÔNG chụp lại mẫu ở đây: nội dung đã chốt lúc lưu/hẹn giờ. Chỉ fallback mẫu live khi chiến dịch cũ chưa có
     * snapshot (dữ liệu trước Phase 5).</p>
     *
     * @param nowUtc  UTC dùng cho mốc hẹn giờ
     * @param manual  true = người bấm gửi ngay (được gửi trước giờ hẹn); false = job hẹn giờ, phải tới hạn
     */
    private boolean queueOne(Integer id, LocalDateTime nowUtc, boolean manual) {
        CrmCampaign campaign = require(id);
        if (campaign.getStatus() != CrmCampaignStatus.DRAFT) {
            if (manual) {
                throw new ConflictException("CRM_CAMPAIGN_NOT_DRAFT", "Chỉ chiến dịch nháp mới gửi được");
            }
            return false;
        }
        CrmTemplate template = requireTemplateForCampaign(campaign);
        requireSupportedCountry(campaign.getCountry());
        LocalDateTime now = LocalDateTime.now();

        int claimed = manual ? campaignRepository.markQueuedIfDraft(id, now, nowUtc)
                : campaignRepository.markQueuedIfDue(id, now, nowUtc);
        if (claimed == 0) return false;

        // Tuần tự hoá với campaign khác trước khi đọc tần suất: hai transaction không cùng đọc "chưa ai nhận".
        CrmCampaignLocks.lockQueue(jdbc);
        String identity = requireSenderIdentity();
        String from = fromFor(campaign.getCountry());
        ContactFilter filter = parseFilter(campaign.getFilters());
        Specification<CrmContact> base = CrmContactSpecs.fromFilter(filter,
                campaign.getCreatedByUserId(), creatorScope(campaign));
        LocalDateTime cutoff = now.minus(FREQUENCY_WINDOW);
        long matching = contactRepository.count(base);

        int lastId = 0;
        int recipients = 0;
        int recordedExclusions = 0;
        while (true) {
            int after = lastId;
            Specification<CrmContact> pageSpec = base.and((root, query, cb) -> cb.greaterThan(root.get("id"), after));
            List<CrmContact> chunk = contactRepository.findAll(pageSpec,
                    PageRequest.of(0, BATCH, Sort.by("id"))).getContent();
            if (chunk.isEmpty()) break;
            lastId = chunk.get(chunk.size() - 1).getId();

            List<Integer> ids = chunk.stream().map(CrmContact::getId).toList();
            Set<Integer> recent = new LinkedHashSet<>(messageRepository.findCampaignRecipientsSince(cutoff, ids));
            if (sequenceConfig.respectCampaignCap()) {
                recent.addAll(messageRepository.findSequenceRecipientsSince(cutoff, ids));
            }
            var names = userNames.namesOf(nameIds(chunk, campaign.getCreatedByUserId()));
            List<ExclusionRow> exclusionRows = new ArrayList<>();
            List<MessageRow> messageRows = new ArrayList<>(chunk.size());

            for (CrmContact contact : chunk) {
                CrmCampaignExclusionReason reason = exclusionReason(campaign, contact, recent.contains(contact.getId()));
                CrmTemplateRenderer.Rendered mail = null;
                if (reason == null) {
                    mail = renderCampaign(campaign, template, contact,
                            unsubscribeTokens.url(contact.getId(), campaign.getId()), identity,
                            CrmUserNames.context(names, campaign.getCreatedByUserId(), contact.getOwnerUserId()));
                    if (!mail.missing().isEmpty()) reason = CrmCampaignExclusionReason.MISSING_VARIABLES;
                }
                if (reason != null) {
                    if (recordedExclusions < MAX_RECORDED_EXCLUSIONS) {
                        exclusionRows.add(new ExclusionRow(contact.getId(), reason,
                                CrmContactService.domainOf(contact.getEmail())));
                        recordedExclusions++;
                    }
                    continue;
                }
                if (recipients >= MAX_RECIPIENTS) {
                    throw new BusinessException("CRM_CAMPAIGN_TOO_MANY",
                            "Chiến dịch tối đa " + MAX_RECIPIENTS + " người nhận. Hãy thu hẹp bộ lọc");
                }
                messageRows.add(new MessageRow(contact.getId(), mail.subject(), mail.html(), mail.text(),
                        CrmContactService.domainOf(contact.getEmail()), CrmTokens.newReplyToken()));
                recipients++;
            }

            if (!exclusionRows.isEmpty()) {
                jdbc.batchUpdate("""
                        INSERT INTO crm_campaign_exclusions (campaign_id, contact_id, reason_code, recipient_domain)
                        VALUES (?, ?, ?, ?)
                        """, exclusionRows, BATCH, (ps, row) -> {
                    ps.setInt(1, campaign.getId());
                    ps.setInt(2, row.contactId());
                    ps.setString(3, row.reason().name());
                    ps.setString(4, row.domain());
                });
            }
            if (!messageRows.isEmpty()) {
                jdbc.batchUpdate("""
                        INSERT INTO crm_messages
                            (contact_id, campaign_id, template_id, direction, status, from_address, subject, html,
                             text_body, recipient_domain, reply_token, sent_by_user_id, created_at)
                        VALUES (?, ?, ?, 'OUT', 'QUEUED', ?, ?, ?, ?, ?, ?, ?, ?)
                        """, messageRows, BATCH, (ps, row) -> {
                    ps.setInt(1, row.contactId());
                    ps.setInt(2, campaign.getId());
                    ps.setInt(3, template.getId());
                    ps.setString(4, from);
                    ps.setString(5, row.subject());
                    ps.setString(6, row.html());
                    ps.setString(7, row.text());
                    ps.setString(8, row.domain());
                    ps.setString(9, row.replyToken());
                    ps.setInt(10, campaign.getCreatedByUserId());
                    ps.setObject(11, now);
                });
            }
            // Bỏ khỏi persistence context sau mỗi lô: quét 20.000 khách bị loại không ôm theo 20.000 entity.
            em.flush();
            em.clear();
        }

        // Cả gửi tay lẫn job hẹn giờ đều không được tạo chiến dịch QUEUED rỗng.
        if (recipients == 0) {
            throw new BusinessException("CRM_CAMPAIGN_NO_RECIPIENTS", "Không có khách nào đủ điều kiện nhận chiến dịch này");
        }
        if (campaign.getExpectedCount() != null && campaign.getExpectedCount() != recipients) {
            throw new BusinessException("CRM_CAMPAIGN_STALE",
                    "Danh sách người nhận đã thay đổi (" + recipients + " thay vì " + campaign.getExpectedCount()
                            + "). Hãy xem trước lại");
        }
        jdbc.update("UPDATE crm_campaigns SET matching_count = ?, excluded_count = ? WHERE id = ?",
                (int) Math.min(matching, Integer.MAX_VALUE), Math.max(0, (int) Math.min(matching - recipients, Integer.MAX_VALUE)),
                campaign.getId());
        return true;
    }

    // ───────────────────────── nội bộ ─────────────────────────

    private CrmCampaign require(Integer id) {
        return campaignRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chiến dịch " + id));
    }

    private CrmCampaign requireAccessible(Integer id, Integer actorUserId) {
        CrmCampaign campaign = require(id);
        if (actorUserId != null && (campaign.getCreatedByUserId().equals(actorUserId) || isAdmin(actorUserId))) {
            return campaign;
        }
        // 404 như không có chiến dịch: không để marketing vùng khác dò id draft của người khác.
        throw new ResourceNotFoundException("Không tìm thấy chiến dịch " + id);
    }

    private CrmCampaign requireDraftForActor(Integer id, Integer actorUserId) {
        CrmCampaign campaign = requireAccessible(id, actorUserId);
        requireDraftStatus(campaign);
        return campaign;
    }

    /** Như {@link #requireDraftForActor} nhưng khoá dòng: dùng cho mọi thao tác ghi để không đè trạng thái job vừa đổi. */
    private CrmCampaign requireDraftForActorForUpdate(Integer id, Integer actorUserId) {
        CrmCampaign campaign = campaignRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chiến dịch " + id));
        if (actorUserId != null && !(campaign.getCreatedByUserId().equals(actorUserId) || isAdmin(actorUserId))) {
            throw new ResourceNotFoundException("Không tìm thấy chiến dịch " + id);
        }
        requireDraftStatus(campaign);
        return campaign;
    }

    private static void requireDraftStatus(CrmCampaign campaign) {
        if (campaign.getStatus() != CrmCampaignStatus.DRAFT) {
            throw new ConflictException("CRM_CAMPAIGN_NOT_DRAFT", "Chỉ chiến dịch nháp mới xem trước, sửa, xoá hay hẹn giờ được");
        }
    }

    private boolean isAdmin(Integer userId) {
        return userRepository.findById(userId)
                .map(u -> u.getRoles() != null && u.getRoles().contains(UserRole.SYSTEM_ADMIN))
                .orElse(false);
    }

    private CrmTemplate requireCampaignTemplate(Integer templateId) {
        CrmTemplate template = templateService.requireUsable(templateId);
        if (template.getKind() != CrmTemplateKind.CAMPAIGN) {
            throw new BusinessException("CRM_TEMPLATE_NOT_CAMPAIGN", "Chỉ template loại Chiến dịch mới gửi hàng loạt được");
        }
        return template;
    }

    /**
     * Chiến dịch đã chốt đủ snapshot thì chỉ cần dòng template tồn tại, không cần còn "dùng được": lưu trữ mẫu sau khi
     * hẹn giờ không được làm job bỏ lịch. Draft mới/chưa đủ snapshot vẫn phải dùng mẫu chưa lưu trữ.
     */
    private CrmTemplate requireTemplateForCampaign(CrmCampaign campaign) {
        if (hasFullSnapshot(campaign)) return templateService.requireAny(campaign.getTemplateId());
        return requireCampaignTemplate(campaign.getTemplateId());
    }

    private static boolean hasFullSnapshot(CrmCampaign campaign) {
        return campaign.getSubjectSnapshot() != null
                && campaign.getBodyMarkdownSnapshot() != null
                && campaign.getLayoutSnapshot() != null;
    }

    /** Địa chỉ pháp nhân in ở chân thư: brand kit (mặc định toàn cầu) nếu có nhập, không thì cấu hình yml. */
    private String requireSenderIdentity() {
        String fromBrand = brandKits.legalAddress(null);
        String identity = fromBrand != null && !fromBrand.isBlank() ? fromBrand : senderIdentity;
        if (identity == null || identity.isBlank()) {
            throw new ConflictException("CRM_CAMPAIGN_NOT_CONFIGURED",
                    "Chưa có tên và địa chỉ công ty để in ở chân thư chiến dịch: nhập ở Cài đặt > Thương hiệu thư hoặc đặt APP_CRM_SENDER_IDENTITY");
        }
        return identity;
    }

    /** Chốt toàn bộ nội dung + khung tại một mốc. Sửa mẫu sau đó không làm đổi thư đã duyệt. */
    private static void snapshotContent(CrmCampaign campaign, CrmTemplate template) {
        campaign.setSubjectSnapshot(template.getSubject());
        campaign.setBodyMarkdownSnapshot(template.getBodyMarkdown());
        campaign.setLayoutSnapshot(template.getLayout());
        campaign.setPreheaderSnapshot(template.getPreheader());
        campaign.setHeroImageUrlSnapshot(template.getHeroImageUrl());
        campaign.setHeroAltSnapshot(template.getHeroAlt());
        campaign.setCtaLabelSnapshot(template.getCtaLabel());
        campaign.setCtaUrlSnapshot(template.getCtaUrl());
        campaign.setLocaleSnapshot(template.getLocale());
        campaign.setBlocksSnapshot(template.getBlocks());
    }

    /**
     * Người gửi theo thị trường: thị trường có địa chỉ riêng thì dùng; chưa cấu hình thì dùng địa chỉ chiến dịch chung.
     * Tên người gửi chỉ ghép khi địa chỉ chưa có dạng "Tên <email>".
     */
    private String fromFor(String country) {
        CrmMarkets.Market market = markets.forCountry(country);
        String email = market.senderEmail();
        if (email == null || email.isBlank()) return campaignFrom;
        String name = market.senderName();
        if (name == null || name.isBlank() || email.contains("<")) return email.trim();
        return name.trim() + " <" + email.trim() + ">";
    }

    private CrmTemplateRenderer.Rendered renderCampaign(CrmCampaign campaign, CrmTemplate template, CrmContact contact,
                                                        String unsubscribeUrl, String identity,
                                                        CrmTemplateRenderer.Context context) {
        // Snapshot đã chốt ở lưu/hẹn giờ. Chỉ fallback mẫu live cho chiến dịch cũ chưa có snapshot.
        boolean snapshot = campaign.getSubjectSnapshot() != null;
        String subject = snapshot ? campaign.getSubjectSnapshot() : template.getSubject();
        String body = snapshot && campaign.getBodyMarkdownSnapshot() != null
                ? campaign.getBodyMarkdownSnapshot() : template.getBodyMarkdown();
        CrmTemplateLayout layout = snapshot && campaign.getLayoutSnapshot() != null
                ? campaign.getLayoutSnapshot() : template.getLayout();
        if (layout == null) layout = CrmTemplateLayout.defaultFor(template.getKind());
        String preheader = snapshot ? campaign.getPreheaderSnapshot() : template.getPreheader();
        String heroUrl = snapshot ? campaign.getHeroImageUrlSnapshot() : template.getHeroImageUrl();
        String heroAlt = snapshot ? campaign.getHeroAltSnapshot() : template.getHeroAlt();
        String ctaLabel = snapshot ? campaign.getCtaLabelSnapshot() : template.getCtaLabel();
        String ctaUrl = snapshot ? campaign.getCtaUrlSnapshot() : template.getCtaUrl();
        String locale = snapshot ? campaign.getLocaleSnapshot() : template.getLocale();
        // Khối đi cùng nguồn với khung: chiến dịch cũ chưa có snapshot khung thì khung lấy từ mẫu sống, khối cũng phải vậy,
        // nếu không mẫu được đổi sang BLOCKS sau này sẽ ra thư chỉ có chân thư.
        String blocks = snapshot && campaign.getLayoutSnapshot() != null ? campaign.getBlocksSnapshot() : template.getBlocks();
        return renderer.render(layout, subject, body, preheader, heroUrl, heroAlt, ctaLabel, ctaUrl, locale, contact,
                unsubscribeUrl, identity, context, blocks);
    }

    /** Lý do loại theo thứ tự ưu tiên; null = còn phải dựng thử để biết có thiếu biến hay không. */
    CrmCampaignExclusionReason exclusionReason(CrmContact contact, String campaignCountry,
                                               boolean recentCampaignMail, boolean gdpr) {
        if (campaignCountry != null
                && !campaignCountry.equalsIgnoreCase(markets.forCountry(contact.getCountry()).country())) {
            return CrmCampaignExclusionReason.OUT_OF_MARKET;
        }
        if (contact.getComplainedAt() != null) return CrmCampaignExclusionReason.COMPLAINED;
        if (contact.getUnsubscribedAt() != null) return CrmCampaignExclusionReason.UNSUBSCRIBED;
        if (contact.getBouncedAt() != null) return CrmCampaignExclusionReason.HARD_BOUNCED;
        if (contact.getMarketingConsent() == CrmConsent.GRANTED) {
            if (gdpr && (contact.getConsentBasis() == null || contact.getConsentAt() == null)) {
                return CrmCampaignExclusionReason.GDPR_NO_BASIS;
            }
        } else if (contact.getMarketingConsent() == CrmConsent.WITHDRAWN) {
            return CrmCampaignExclusionReason.CONSENT_WITHDRAWN;
        } else {
            return CrmCampaignExclusionReason.NO_CONSENT;
        }
        if (recentCampaignMail) return CrmCampaignExclusionReason.FREQUENCY_CAP;
        return null;
    }

    private CrmCampaignExclusionReason exclusionReason(CrmCampaign campaign, CrmContact contact, boolean recent) {
        return exclusionReason(contact, campaign.getCountry(), recent, markets.isGdpr(contact.getCountry()));
    }

    /** Trần 7 ngày dùng chung với thư tự động của chuỗi (xem {@code app.crm.sequence.respect-campaign-cap}). */
    private Specification<CrmContact> recentMarketingMail(LocalDateTime cutoff) {
        Specification<CrmContact> recent = CrmContactSpecs.recentCampaignMail(cutoff);
        if (!sequenceConfig.respectCampaignCap()) return recent;
        return recent.or(CrmContactSpecs.recentSequenceMail(cutoff));
    }

    private Specification<CrmContact> inMarket(String country) {
        if (country == null) return (root, query, cb) -> cb.conjunction();
        if (country.equals(markets.defaultCountry())) {
            return (root, query, cb) -> cb.or(cb.equal(root.get("country"), country), cb.isNull(root.get("country")));
        }
        return (root, query, cb) -> cb.equal(root.get("country"), country);
    }

    private static Specification<CrmContact> complained() {
        return (root, query, cb) -> cb.isNotNull(root.get("complainedAt"));
    }

    private static Specification<CrmContact> unsubscribed() {
        return (root, query, cb) -> cb.isNotNull(root.get("unsubscribedAt"));
    }

    private static Specification<CrmContact> bounced() {
        return (root, query, cb) -> cb.isNotNull(root.get("bouncedAt"));
    }

    private static Specification<CrmContact> consentState(CrmConsent state) {
        return (root, query, cb) -> cb.equal(root.get("marketingConsent"), state);
    }

    private static Specification<CrmContact> gdprNoBasis(Set<String> gdprCountries) {
        return (root, query, cb) -> {
            if (gdprCountries.isEmpty()) return cb.disjunction();
            return cb.and(cb.equal(root.get("marketingConsent"), CrmConsent.GRANTED),
                    root.get("country").in(gdprCountries),
                    cb.or(cb.isNull(root.get("consentBasis")), cb.isNull(root.get("consentAt"))));
        };
    }

    private static Map<String, Integer> emptyReasonCounts() {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (CrmCampaignExclusionReason reason : CrmCampaignExclusionReason.values()) out.put(reason.name(), 0);
        return out;
    }

    private static void put(Map<String, Integer> counts, CrmCampaignExclusionReason reason, long value) {
        counts.put(reason.name(), (int) Math.min(value, Integer.MAX_VALUE));
    }

    private CrmScope creatorScope(CrmCampaign campaign) {
        return userRepository.findById(campaign.getCreatedByUserId())
                .map(scopeService::of)
                .orElseGet(() -> new CrmScope(CrmScope.Level.REP, Set.of(), campaign.getCreatedByUserId(),
                        List.of(), Set.of(), false));
    }

    private CrmContact requireVisibleContact(Integer contactId, CrmScope creatorScope, CrmScope actorScope) {
        Specification<CrmContact> visible = CrmContactSpecs.visibleTo(creatorScope);
        if (actorScope != null) visible = visible.and(CrmContactSpecs.visibleTo(actorScope));
        return contactRepository.findOne(visible
                        .and((root, query, cb) -> cb.equal(root.get("id"), contactId)))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách CRM " + contactId));
    }

    /** Khoá từng khách theo thứ tự id tăng dần trước khi kiểm trần tần suất: hai campaign chạy song song không cùng lọt. */

    private static CrmContact sampleContact() {
        return CrmContact.builder().centerName("Trung tâm Sao Mai").contactName("Chị Lan").province("Hà Nội").build();
    }

    private static List<Integer> nameIds(Collection<CrmContact> contacts, Integer senderId) {
        List<Integer> ids = new ArrayList<>();
        ids.add(senderId);
        contacts.forEach(c -> ids.add(c.getOwnerUserId()));
        return ids;
    }

    private ResolvedAudience resolveAudience(CampaignFilter filter, Integer savedViewId, Integer actorUserId) {
        if (filter != null && savedViewId != null) {
            throw new BusinessException("CRM_CAMPAIGN_AUDIENCE_AMBIGUOUS",
                    "Chỉ chọn một nguồn người nhận: bộ lọc hoặc bộ lọc đã lưu");
        }
        if (savedViewId == null) {
            return new ResolvedAudience(filter == null ? emptyFilter() : filter.toContactFilter(), null);
        }
        CrmSavedView view = savedViewRepository.findById(savedViewId)
                .filter(v -> v.getUserId().equals(actorUserId) || v.isShared())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bộ lọc " + savedViewId));
        try {
            SavedFilter saved = objectMapper.readValue(view.getFilters(), SavedFilter.class);
            // Giữ nguyên ContactFilter gốc: mine/unassigned/silent của bộ lọc đã lưu không được rơi mất.
            return new ResolvedAudience(saved.toContactFilter(), savedViewId);
        } catch (JsonProcessingException e) {
            throw new BusinessException("CRM_CAMPAIGN_AUDIENCE_INVALID", "Bộ lọc đã lưu bị hỏng, hãy chọn bộ lọc khác");
        }
    }

    private static ContactFilter emptyFilter() {
        return new CampaignFilter(null, null, null, null, null, null, null).toContactFilter();
    }

    private String normalizeCountry(String country) {
        String normalized = CrmMarkets.normalize(country);
        if (normalized == null) {
            throw new BusinessException("CRM_CAMPAIGN_COUNTRY_INVALID", "Thị trường phải là mã quốc gia ISO-2, ví dụ VN");
        }
        // Chỉ nhận nước có market/zone cấu hình: fallback VN cho DE sẽ hẹn 09:00 giờ Đức thành 02:00.
        if (!normalized.equals(markets.defaultCountry()) && !markets.forCountry(normalized).configured()) {
            throw new BusinessException("CRM_CAMPAIGN_COUNTRY_UNSUPPORTED",
                    "Chưa cấu hình thị trường " + normalized + " (app.crm.markets." + normalized + ")");
        }
        return normalized;
    }

    private void requireSupportedCountry(String country) {
        normalizeCountry(country); // ném 400 nếu null/không cấu hình
    }

    /**
     * Đổi giờ địa phương của thị trường sang UTC. DST: giờ không tồn tại (gap) được Java dời tới giờ hợp lệ kế tiếp;
     * giờ lặp lại (overlap) chọn offset sớm hơn. Policy cố định để kết quả không phụ thuộc TZ máy chủ.
     */
    static LocalDateTime toUtc(LocalDateTime marketTime, ZoneId marketZone) {
        return marketTime.atZone(marketZone).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    private ContactFilter parseFilter(String json) {
        try {
            return objectMapper.readValue(json, ContactFilter.class);
        } catch (JsonProcessingException e) {
            throw new BusinessException("CRM_CAMPAIGN_FILTER_INVALID", "Bộ lọc của chiến dịch bị hỏng, hãy sửa lại");
        }
    }

    private String toJson(ContactFilter filter) {
        try {
            return objectMapper.writeValueAsString(filter);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không ghi được bộ lọc chiến dịch", e);
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record ResolvedAudience(ContactFilter filter, Integer savedViewId) {}

    private record MessageRow(int contactId, String subject, String html, String text, String domain, String replyToken) {}

    private record ExclusionRow(int contactId, CrmCampaignExclusionReason reason, String domain) {}
}
