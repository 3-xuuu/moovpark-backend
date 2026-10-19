package com.moovpark.moovparkbackend.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.WinbackRequests.Audience;
import com.moovpark.moovparkbackend.dto.request.WinbackRequests.CampaignRequest;
import com.moovpark.moovparkbackend.dto.request.WinbackRequests.Message;
import com.moovpark.moovparkbackend.dto.response.WinbackResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.WinbackCampaign;
import com.moovpark.moovparkbackend.models.WinbackRecipient;
import com.moovpark.moovparkbackend.models.enums.ConsentPurpose;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.WinbackCampaignRepository;
import com.moovpark.moovparkbackend.repositories.WinbackRecipientRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Chiến dịch mời cựu học viên quay lại (docs/VONG_DOI_HOC_VIEN_PLAN.md L5, §4.6). Cựu học viên = học viên không còn lớp nào
 * đang học / bảo lưu, không có đơn đang chờ và không có đề nghị tái tục còn hạn, có lớp kết thúc hoặc rút trong khoảng thời gian
 * trung tâm chọn. Chỉ gửi cho phụ huynh đã đồng ý nhận tin, có tài khoản app, và chưa nhận chiến dịch nào trong
 * {@link #COOLDOWN_DAYS} ngày; mỗi phụ huynh một tin dù có nhiều con.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WinbackService {

    static final int COOLDOWN_DAYS = 30;
    static final int SAMPLE_SIZE = 20;
    /** Đơn được xác nhận trong ngần này ngày sau khi nhận tin thì tính là quay lại nhờ chiến dịch. */
    static final int ATTRIBUTION_DAYS = 90;
    private static final ObjectMapper JSON = new ObjectMapper();

    private final WinbackCampaignRepository campaignRepository;
    private final WinbackRecipientRepository recipientRepository;
    private final ParentRepository parentRepository;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;
    private final EntityManager entityManager;
    private final ParentConsentService consentService;

    // ───────────────────────── đồng ý nhận tin ─────────────────────────

    /** Ghi nhận đồng ý / rút đồng ý nhận tin ưu đãi. {@code source}: APP (phụ huynh tự bật) hoặc STAFF. Idempotent. */
    @Transactional
    public ConsentDto setConsent(Integer parentId, boolean consent, String source) {
        Parent parent = parentRepository.findById(parentId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent not found: " + parentId));
        // Sổ đồng ý (A13-01) là nơi ghi chính; nó đồng bộ cờ marketing_consent trên parents cho chiến dịch đọc.
        consentService.record(parentId, ConsentPurpose.MARKETING, consent, source, null, null);
        return consentOf(parentRepository.findById(parentId).orElse(parent));
    }

    /** Nhân viên ghi nhận đồng ý cho phụ huynh của trung tâm mình; phụ huynh của trung tâm khác → 404. */
    @Transactional
    public ConsentDto setConsentByStaff(Integer parentId, boolean consent, Integer rootId) {
        Parent parent = parentRepository.findById(parentId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent not found: " + parentId));
        Number inTenant = (Number) entityManager.createNativeQuery("""
                SELECT COUNT(*) FROM partners p WHERE p.id = :partnerId AND (p.id = :root OR p.parent_id = :root)
                """).setParameter("partnerId", parent.getPartnerId()).setParameter("root", rootId).getSingleResult();
        if (inTenant.longValue() == 0) throw new ResourceNotFoundException("Parent not found: " + parentId);
        return setConsent(parentId, consent, "STAFF");
    }

    @Transactional(readOnly = true)
    public ConsentDto consentOf(Integer parentId) {
        return consentOf(parentRepository.findById(parentId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent not found: " + parentId)));
    }

    private static ConsentDto consentOf(Parent parent) {
        return new ConsentDto(parent.isMarketingConsent(), parent.getMarketingConsentAt(), parent.getMarketingConsentSource());
    }

    // ───────────────────────── chiến dịch ─────────────────────────

    @Transactional(readOnly = true)
    public List<CampaignDto> list(Integer rootId) {
        return campaignRepository.findByRootTenantIdOrderByCreatedAtDesc(rootId).stream().map(this::toDto).toList();
    }

    @Transactional
    public CampaignDto create(CampaignRequest request, Integer rootId, Integer actorUserId) {
        validate(request);
        return toDto(campaignRepository.save(WinbackCampaign.builder().rootTenantId(rootId).name(request.name().strip())
                .audience(JSON.valueToTree(request.audience())).messages(JSON.valueToTree(request.messages()))
                .createdByUserId(actorUserId).build()));
    }

    @Transactional
    public CampaignDto update(Integer id, CampaignRequest request, Integer rootId) {
        WinbackCampaign campaign = owned(id, rootId);
        if (campaign.isSent()) throw new BusinessException("CAMPAIGN_SENT", "A sent campaign cannot be edited.");
        validate(request);
        campaign.setName(request.name().strip());
        campaign.setAudience(JSON.valueToTree(request.audience()));
        campaign.setMessages(JSON.valueToTree(request.messages()));
        return toDto(campaignRepository.save(campaign));
    }

    @Transactional
    public void delete(Integer id, Integer rootId) {
        WinbackCampaign campaign = owned(id, rootId);
        if (campaign.isSent()) throw new BusinessException("CAMPAIGN_SENT", "A sent campaign cannot be deleted.");
        campaignRepository.delete(campaign);
    }

    /** Xem trước người nhận theo điều kiện, chưa gửi gì. */
    @Transactional(readOnly = true)
    public Preview preview(Audience audience, Integer rootId) {
        validateAudience(audience);
        List<Row> rows = candidates(rootId, audience);
        List<Row> reachable = reachable(rows);
        List<Candidate> sample = reachable.stream().limit(SAMPLE_SIZE)
                .map(r -> new Candidate(r.parentId(), r.parentName(), r.studentId(), r.studentName(), r.lastEndedOn())).toList();
        return new Preview(reachable.size(),
                (int) distinctParents(rows, r -> !r.consent()),
                (int) distinctParents(rows, r -> r.consent() && !r.hasApp()),
                (int) distinctParents(rows, r -> r.consent() && r.hasApp() && r.recentlyContacted()),
                sample);
    }

    /** Gửi chiến dịch cho mọi phụ huynh gửi được. Gửi một lần; chiến dịch đã gửi không gửi lại được. */
    @Transactional
    public SendResult send(Integer id, Integer rootId, Integer actorUserId) {
        WinbackCampaign campaign = owned(id, rootId);
        if (campaign.isSent()) throw new BusinessException("CAMPAIGN_SENT", "This campaign was already sent.");
        Audience audience = audienceOf(campaign.getAudience());
        String lang = tenantLanguageService.uiLangFor(rootId);
        JsonNode message = pickMessage(campaign.getMessages(), lang);
        if (message == null) throw new BusinessException("CAMPAIGN_NO_MESSAGE", "The campaign has no message to send.");

        int sent = 0;
        for (Row row : reachable(candidates(rootId, audience))) {
            Parent parent = parentRepository.findById(row.parentId()).orElse(null);
            if (parent == null || parent.getUserId() == null) continue;
            try {
                notificationService.notifyParentUser(rootId, parent.getUserId(),
                        fill(message.path("title").asText(""), row), fill(message.path("body").asText(""), row), null);
            } catch (Exception ex) {
                log.warn("Win-back message failed (campaign {}, parent {}): {}", id, row.parentId(), ex.getMessage());
                continue;
            }
            recipientRepository.save(WinbackRecipient.builder().campaignId(id).parentId(row.parentId())
                    .studentId(row.studentId()).build());
            sent++;
        }
        campaign.setStatus(WinbackCampaign.SENT);
        campaign.setSentAt(LocalDateTime.now());
        campaign.setSentByUserId(actorUserId);
        campaign.setRecipientCount(sent);
        campaignRepository.save(campaign);
        return new SendResult(toDto(campaign), sent);
    }

    /**
     * Đơn của học viên vừa được xác nhận (vào lớp): ghi nhận học viên quay lại nhờ chiến dịch nếu đã nhận tin trong
     * {@link #ATTRIBUTION_DAYS} ngày. Chạy trong transaction thu tiền nên không bao giờ được làm hỏng nó.
     */
    @Transactional
    public void markReturned(Integer studentId, Integer registrationId) {
        try {
            for (WinbackRecipient recipient : recipientRepository.findOpenForStudent(studentId,
                    LocalDateTime.now().minusDays(ATTRIBUTION_DAYS))) {
                recipient.setReturnedAt(LocalDateTime.now());
                recipient.setReturnedRegistrationId(registrationId);
                recipientRepository.save(recipient);
            }
        } catch (RuntimeException ex) {
            log.warn("Win-back attribution failed (student {}): {}", studentId, ex.getMessage());
        }
    }

    // ───────────────────────── nội bộ ─────────────────────────

    private record Row(Integer studentId, String studentName, Integer parentId, String parentName, boolean consent,
                       boolean hasApp, boolean recentlyContacted, LocalDate lastEndedOn) {}

    /** Mọi cựu học viên trong điều kiện, kèm cờ có gửi được hay không. Mỗi học viên một dòng. */
    @SuppressWarnings("unchecked")
    private List<Row> candidates(Integer rootId, Audience audience) {
        LocalDateTime now = LocalDateTime.now();
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT s.id, s.full_name, p.id, p.full_name, p.marketing_consent, (p.user_id IS NOT NULL),
                       EXISTS (SELECT 1 FROM winback_recipients r WHERE r.parent_id = p.id AND r.sent_at > :recent),
                       MAX(ended.at)
                FROM students s
                JOIN parents p ON p.id = s.parent_id
                JOIN (SELECT sc.student_id, sc.class_id, COALESCE(sc.completed_at, CAST(sc.end_date AS timestamp)) AS at
                      FROM student_classes sc WHERE sc.status = 'WITHDRAWN' OR sc.completion_result IS NOT NULL) ended
                  ON ended.student_id = s.id
                JOIN classes c ON c.id = ended.class_id
                WHERE s.root_tenant_id = :root AND ended.at IS NOT NULL
                  AND (:courseId = 0 OR c.course_id = :courseId)
                  AND NOT EXISTS (SELECT 1 FROM student_classes l WHERE l.student_id = s.id
                                  AND l.status IN ('ACTIVE', 'FROZEN') AND l.completion_result IS NULL)
                  AND NOT EXISTS (SELECT 1 FROM registration_requests rr WHERE rr.student_id = s.id
                                  AND rr.status IN ('PENDING', 'PAID', 'WAITLISTED'))
                  AND NOT EXISTS (SELECT 1 FROM renewal_offers o WHERE o.student_id = s.id
                                  AND o.status = 'OFFERED' AND o.priority_hold_until > :now)
                GROUP BY s.id, s.full_name, p.id, p.full_name, p.marketing_consent, p.user_id
                HAVING MAX(ended.at) >= :fromTs AND MAX(ended.at) <= :toTs
                ORDER BY MAX(ended.at) DESC, s.id
                """)
                .setParameter("root", rootId)
                .setParameter("courseId", audience.courseId() == null ? 0 : audience.courseId())
                .setParameter("now", Timestamp.valueOf(now))
                .setParameter("recent", Timestamp.valueOf(now.minusDays(COOLDOWN_DAYS)))
                .setParameter("fromTs", Timestamp.valueOf(now.minusMonths(audience.endedToMonthsAgo())))
                .setParameter("toTs", Timestamp.valueOf(now.minusMonths(audience.endedFromMonthsAgo())))
                .getResultList();
        List<Row> out = new ArrayList<>();
        for (Object[] r : rows) {
            out.add(new Row(((Number) r[0]).intValue(), (String) r[1], ((Number) r[2]).intValue(), (String) r[3],
                    Boolean.TRUE.equals(r[4]), Boolean.TRUE.equals(r[5]), Boolean.TRUE.equals(r[6]),
                    toLocalDate(r[7])));
        }
        return out;
    }

    /** Hibernate trả cột timestamp của truy vấn native là {@code Timestamp} hoặc {@code LocalDateTime} tuỳ phiên bản / dialect. */
    private static LocalDate toLocalDate(Object value) {
        if (value instanceof Timestamp timestamp) return timestamp.toLocalDateTime().toLocalDate();
        if (value instanceof LocalDateTime dateTime) return dateTime.toLocalDate();
        if (value instanceof java.time.Instant instant) return LocalDateTime.ofInstant(instant, java.time.ZoneId.systemDefault()).toLocalDate();
        if (value instanceof java.util.Date date) return new Timestamp(date.getTime()).toLocalDateTime().toLocalDate();
        throw new IllegalStateException("Unexpected timestamp type: " + (value == null ? "null" : value.getClass()));
    }

    /** Phụ huynh gửi được: đồng ý nhận tin, có app, chưa nhận chiến dịch gần đây; mỗi phụ huynh một dòng (con mới kết thúc nhất). */
    private static List<Row> reachable(List<Row> rows) {
        Map<Integer, Row> byParent = new LinkedHashMap<>();
        for (Row r : rows) {
            if (r.consent() && r.hasApp() && !r.recentlyContacted()) byParent.putIfAbsent(r.parentId(), r);
        }
        return new ArrayList<>(byParent.values());
    }

    private static long distinctParents(List<Row> rows, java.util.function.Predicate<Row> filter) {
        return rows.stream().filter(filter).map(Row::parentId).distinct().count();
    }

    private static JsonNode pickMessage(JsonNode messages, String lang) {
        for (String key : new String[]{lang, "en"}) {
            JsonNode node = messages.path(key);
            if (node.isObject() && !node.path("title").asText("").isBlank() && !node.path("body").asText("").isBlank()) return node;
        }
        for (JsonNode node : messages) {
            if (node.isObject() && !node.path("title").asText("").isBlank() && !node.path("body").asText("").isBlank()) return node;
        }
        return null;
    }

    private static String fill(String template, Row row) {
        return template.replace("{studentName}", row.studentName() == null ? "" : row.studentName())
                .replace("{parentName}", row.parentName() == null ? "" : row.parentName());
    }

    private static Audience audienceOf(JsonNode node) {
        return new Audience(node.path("endedFromMonthsAgo").asInt(0), node.path("endedToMonthsAgo").asInt(12),
                node.hasNonNull("courseId") ? node.get("courseId").asInt() : null);
    }

    private static void validate(CampaignRequest request) {
        validateAudience(request.audience());
        boolean any = false;
        for (Map.Entry<String, Message> entry : request.messages().entrySet()) {
            if (entry.getKey() == null || entry.getKey().isBlank() || entry.getKey().length() > 8) {
                throw new BusinessException("CAMPAIGN_INVALID", "Message language codes must be short, e.g. vi or en.");
            }
            any |= entry.getValue() != null;
        }
        if (!any) throw new BusinessException("CAMPAIGN_INVALID", "At least one message is required.");
    }

    private static void validateAudience(Audience audience) {
        if (audience.endedToMonthsAgo() < audience.endedFromMonthsAgo()) {
            throw new BusinessException("CAMPAIGN_INVALID", "endedToMonthsAgo must not be smaller than endedFromMonthsAgo.");
        }
    }

    private CampaignDto toDto(WinbackCampaign c) {
        return new CampaignDto(c.getId(), c.getName(), c.getStatus(), c.getAudience(), c.getMessages(), c.getRecipientCount(),
                c.getId() == null ? 0 : recipientRepository.countByCampaignIdAndReturnedAtIsNotNull(c.getId()),
                c.getCreatedAt(), c.getSentAt());
    }

    private WinbackCampaign owned(Integer id, Integer rootId) {
        WinbackCampaign campaign = campaignRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Campaign not found: " + id));
        if (!rootId.equals(campaign.getRootTenantId())) throw new ResourceNotFoundException("Campaign not found: " + id);
        return campaign;
    }
}
