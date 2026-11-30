package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.TestTemplate;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.RenderedPreview;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.StarterPackResult;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TemplateStats;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TemplateVariable;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TemplateView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TestSent;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmTemplate;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactSpecs;
import com.moovpark.moovparkbackend.repositories.CrmTemplateRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Quản lý mẫu thư, xem trước và gửi thử. */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmTemplateService {

    /** Link huỷ đăng ký giả cho xem trước mẫu chiến dịch: chân thư hiện đúng như thư thật mà không có token thật. */
    private static final String PREVIEW_UNSUBSCRIBE_URL = "https://moovpark.com/unsubscribe/preview";
    /** Cùng trần với gửi thử thư 1-1: 20 lần/ngày/người, dùng chung action TEST_SEND. */
    public static final int TEST_SENDS_PER_DAY = 20;

    private final CrmTemplateRepository templateRepository;
    private final CrmTemplateRenderer renderer;
    private final CrmContactRepository contactRepository;
    private final CrmUserNames userNames;
    private final CrmAuditService auditService;
    private final CrmAuditEventRepository auditRepository;
    private final MailGateway mailGateway;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    @Value("${app.crm.mail.one-to-one-from}")
    private String testFrom;

    @Value("${app.crm.mail.campaign-from}")
    private String campaignFrom;

    @Value("${app.crm.mail.sender-identity:}")
    private String senderIdentity;

    @Value("${app.crm.mail.provider:log}")
    private String mailProvider;

    /** Bộ lọc danh sách mẫu. {@code archived} null/false = mẫu đang dùng; true = mẫu đã lưu trữ. */
    public record TemplateFilter(CrmTemplateKind kind, CrmTemplateLayout layout, String locale, String groupKey,
                                 String q, Boolean archived) {}

    /**
     * Nạp mẫu thư để DÙNG (gửi 1-1 hoặc làm chiến dịch): 404 nếu không có, 400 nếu đã lưu trữ. Mẫu đã lưu trữ vẫn đọc
     * được ở màn quản lý nhưng không được gửi thêm. Gom về một chỗ để hai đường gửi không lệch quy tắc.
     */
    public CrmTemplate requireUsable(Integer templateId) {
        CrmTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy template " + templateId));
        if (template.getArchivedAt() != null) {
            throw new BusinessException("CRM_TEMPLATE_ARCHIVED", "Template này đã được lưu trữ");
        }
        return template;
    }

    /** Nạp mẫu kể cả đã lưu trữ: dùng khi chiến dịch đã chốt snapshot và chỉ cần dòng template để tham chiếu. */
    @Transactional(readOnly = true)
    public CrmTemplate requireAny(Integer templateId) {
        return templateRepository.findById(templateId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy template " + templateId));
    }

    @Transactional(readOnly = true)
    public List<TemplateView> list() {
        return list(new TemplateFilter(null, null, null, null, null, false));
    }

    /** Danh sách không phân trang, giữ shim mảng cho web cũ; stats tính batch cho toàn bộ dòng trả về. */
    @Transactional(readOnly = true)
    public List<TemplateView> list(TemplateFilter filter) {
        List<CrmTemplate> rows = templateRepository.findAll(specification(filter),
                Sort.by(Sort.Direction.ASC, "name").and(Sort.by("id")));
        Map<Integer, TemplateStats> stats = statsFor(rows.stream().map(CrmTemplate::getId).toList());
        return rows.stream().map(t -> toView(t, stats.get(t.getId()))).toList();
    }

    /** Danh sách có trang; stats chỉ tính cho các dòng của trang hiện tại. */
    @Transactional(readOnly = true)
    public PageResult<TemplateView> page(TemplateFilter filter, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<CrmTemplate> result = templateRepository.findAll(specification(filter),
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "name").and(Sort.by("id"))));
        Map<Integer, TemplateStats> stats = statsFor(result.getContent().stream().map(CrmTemplate::getId).toList());
        List<TemplateView> items = result.getContent().stream().map(t -> toView(t, stats.get(t.getId()))).toList();
        return new PageResult<>(items, result.getNumber(), result.getSize(), result.getTotalElements());
    }

    /** Chi tiết mẫu (kể cả đã lưu trữ) + stats, cho màn sửa không phải ghép hai lần list. */
    @Transactional(readOnly = true)
    public TemplateView get(Integer id) {
        CrmTemplate template = require(id);
        return toView(template, statsFor(List.of(id)).get(id));
    }

    /**
     * Metadata cho chip biến ở trình soạn. Nguồn duy nhất là {@link CrmTemplateRenderer#VARIABLE_DEFINITIONS}; endpoint
     * không chép thêm danh sách biến thứ hai để renderer và UI không lệch nhau.
     */
    public List<TemplateVariable> variables() {
        return CrmTemplateRenderer.VARIABLE_DEFINITIONS.stream()
                .map(v -> new TemplateVariable(v.name(), v.group(), v.description(), v.example(), v.required()))
                .toList();
    }

    /** Số lần dùng mẫu, gom trong một câu SQL (xem {@link CrmTemplateRepository#usageOfIds}). */
    @Transactional(readOnly = true)
    public TemplateStats stats(Integer id) {
        return statsFor(List.of(require(id).getId())).getOrDefault(id, EMPTY_STATS);
    }

    /** Một câu SQL cho cả danh sách id; mẫu chưa dùng nhận stats 0. */
    private Map<Integer, TemplateStats> statsFor(List<Integer> ids) {
        if (ids.isEmpty()) return Map.of();
        Map<Integer, TemplateStats> out = new HashMap<>();
        for (CrmTemplateRepository.Usage usage : templateRepository.usageOfIds(ids)) {
            LocalDateTime last = later(usage.getLastCampaignAt(), usage.getLastMessageAt());
            out.put(usage.getTemplateId(), new TemplateStats(usage.getCampaignUses(), usage.getCampaignMessages(),
                    usage.getOneToOneUses(), last, usage.getActiveCampaigns()));
        }
        return out;
    }

    private static final TemplateStats EMPTY_STATS = new TemplateStats(0, 0, 0, null, 0);

    /**
     * Nhân bản mẫu thành mẫu mới độc lập. Giữ nguyên kind/layout/locale/group_key đúng yêu cầu; tên thêm " (bản sao)".
     * Không sửa bản gốc, không đụng thư đã gửi (chúng vẫn trỏ mẫu cũ).
     */
    @Transactional
    public TemplateView duplicate(Integer id, Integer actorUserId) {
        CrmTemplate source = require(id);
        CrmTemplate copy = templateRepository.save(CrmTemplate.builder()
                .name(duplicateName(source.getName()))
                .kind(source.getKind())
                .subject(source.getSubject())
                .bodyMarkdown(source.getBodyMarkdown())
                .layout(source.getLayout())
                .locale(source.getLocale())
                .groupKey(source.getGroupKey())
                .preheader(source.getPreheader())
                .heroImageUrl(source.getHeroImageUrl())
                .heroAlt(source.getHeroAlt())
                .ctaLabel(source.getCtaLabel())
                .ctaUrl(source.getCtaUrl())
                .blocks(source.getBlocks())
                .createdByUserId(actorUserId)
                .build());
        auditService.record(CrmAuditService.TEMPLATE_DUPLICATED, actorUserId, null, null,
                Map.of("sourceTemplateId", id, "templateId", copy.getId()));
        return toView(copy, EMPTY_STATS);
    }

    /**
     * Nhận {@code kind} dạng chuỗi vì web có thể gửi loại mẫu (ONE_TO_ONE/CAMPAIGN) hoặc khung (LETTER/NEWSLETTER).
     * Hai khái niệm này khác nhau trong model; nhận cả hai để bộ lọc cũ và lời gọi theo "kind" của web đều chạy.
     */
    public static TemplateFilter parseFilter(String kind, String layout, String locale, String groupKey,
                                             String q, Boolean archived) {
        CrmTemplateKind templateKind = null;
        CrmTemplateLayout parsedLayout = parseLayout(layout);
        if (kind != null && !kind.isBlank()) {
            try {
                templateKind = CrmTemplateKind.valueOf(kind.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException notKind) {
                CrmTemplateLayout kindAsLayout;
                try {
                    kindAsLayout = CrmTemplateLayout.valueOf(kind.trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException notLayout) {
                    throw new BusinessException("CRM_TEMPLATE_FILTER_INVALID",
                            "Loại mẫu phải là ONE_TO_ONE/CAMPAIGN hoặc LETTER/NEWSLETTER");
                }
                if (parsedLayout != null && parsedLayout != kindAsLayout) {
                    throw new BusinessException("CRM_TEMPLATE_FILTER_INVALID",
                            "Tham số kind và layout đang chỉ hai khung khác nhau");
                }
                parsedLayout = kindAsLayout;
            }
        }
        return new TemplateFilter(templateKind, parsedLayout, blankToNull(locale), blankToNull(groupKey),
                blankToNull(q), archived);
    }

    /** Layout nhận chữ thường/hoa như kind, tránh web gửi "newsletter" bị Spring trả 400. */
    private static CrmTemplateLayout parseLayout(String layout) {
        if (layout == null || layout.isBlank()) return null;
        try {
            return CrmTemplateLayout.valueOf(layout.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException("CRM_TEMPLATE_FILTER_INVALID",
                    "Khung mẫu phải là LETTER hoặc NEWSLETTER");
        }
    }

    @Transactional
    public TemplateView create(SaveTemplate request, Integer actorUserId) {
        CrmTemplate t = CrmTemplate.builder().createdByUserId(actorUserId).build();
        apply(t, request);
        CrmTemplate saved = templateRepository.save(t);
        return toView(saved, EMPTY_STATS);
    }

    /**
     * Sửa mẫu. {@code expectedRevision} null = client cũ, bỏ kiểm tra; khác revision hiện tại = 409 để không ghi đè
     * bản người khác vừa sửa. Revision tăng sau mỗi lần sửa.
     */
    @Transactional
    public TemplateView update(Integer id, SaveTemplate request) {
        CrmTemplate t = require(id);
        if (request.expectedRevision() != null && !request.expectedRevision().equals(t.getRevision())) {
            throw new ConflictException("CRM_TEMPLATE_CONFLICT",
                    "Mẫu đã được sửa bởi người khác; hãy tải lại trước khi lưu");
        }
        apply(t, request);
        try {
            CrmTemplate saved = templateRepository.saveAndFlush(t);
            return toView(saved, statsFor(List.of(id)).get(id));
        } catch (OptimisticLockingFailureException concurrent) {
            // @Version thấy revision đổi giữa lúc đọc và ghi: hai request cùng expectedRevision chỉ một thắng.
            throw new ConflictException("CRM_TEMPLATE_CONFLICT",
                    "Mẫu đã được sửa bởi người khác; hãy tải lại trước khi lưu");
        }
    }

    /**
     * Chép các trường của yêu cầu vào mẫu. Ảnh và link chỉ nhận https: layout bỏ qua URL khác khi dựng thư, nhưng báo
     * lỗi ngay lúc lưu để MKT biết mẫu của mình sẽ không có ảnh/nút.
     */
    private static void apply(CrmTemplate t, SaveTemplate r) {
        requireHttps(r.heroImageUrl());
        requireHttps(r.ctaUrl());
        t.setName(r.name().trim());
        t.setKind(r.kind());
        t.setSubject(r.subject().trim());
        t.setLayout(r.layout() != null ? r.layout() : CrmTemplateLayout.defaultFor(r.kind()));
        if (t.getLayout() == CrmTemplateLayout.BLOCKS) {
            // Khung BLOCKS chỉ cho thư chiến dịch: thư 1-1 phải trông như người viết, không dựng từ khối.
            if (r.kind() != CrmTemplateKind.CAMPAIGN) {
                throw new BusinessException("CRM_TEMPLATE_BLOCKS_KIND", "Khung khối chỉ dùng cho mẫu chiến dịch");
            }
            List<CrmBlocks.Block> blocks = CrmBlocks.validate(r.blocks());
            if (blocks.isEmpty()) throw new BusinessException("CRM_TEMPLATE_BLOCKS_INVALID", "Thư cần ít nhất một khối");
            t.setBlocks(CrmBlocks.toJson(blocks));
            // bodyMarkdown là bản chữ để tìm kiếm và để hiện ở danh sách; luôn suy từ khối, không tin giá trị client gửi.
            t.setBodyMarkdown(derivedBody(blocks));
        } else {
            t.setBlocks(null);
            t.setBodyMarkdown(r.bodyMarkdown());
        }
        t.setLocale(blankToNull(r.locale()));
        t.setGroupKey(blankToNull(r.groupKey()));
        t.setPreheader(blankToNull(r.preheader()));
        t.setHeroImageUrl(blankToNull(r.heroImageUrl()));
        t.setHeroAlt(blankToNull(r.heroAlt()));
        t.setCtaLabel(blankToNull(r.ctaLabel()));
        t.setCtaUrl(blankToNull(r.ctaUrl()));
    }

    /** Chữ của các khối (tiêu đề, đoạn văn, nút) nối lại, tối đa 20.000 ký tự: bản tóm tắt cho tìm kiếm. */
    static String derivedBody(List<CrmBlocks.Block> blocks) {
        StringBuilder sb = new StringBuilder();
        appendText(blocks, sb);
        String text = sb.toString().trim();
        if (text.isEmpty()) text = "(thư dựng từ khối)";
        return text.length() > 20_000 ? text.substring(0, 20_000) : text;
    }

    private static void appendText(List<CrmBlocks.Block> blocks, StringBuilder sb) {
        for (CrmBlocks.Block b : blocks) {
            for (String key : List.of("text", "markdown", "label")) {
                if (b.prop(key) != null) sb.append(b.prop(key)).append("\n\n");
            }
            if (b.columns() != null) b.columns().forEach(col -> appendText(col, sb));
        }
    }

    private static void requireHttps(String url) {
        if (url != null && !url.isBlank() && !CrmEmailLayout.heroOk(url)) {
            throw new BusinessException("CRM_TEMPLATE_URL_INVALID", "Ảnh và link trong mẫu thư phải bắt đầu bằng https://");
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /**
     * Cài bộ mẫu khởi đầu của MoovPark. Idempotent theo (group_key, locale): mẫu đã có (kể cả đã sửa hoặc đã lưu trữ) không
     * bị ghi đè hay tạo lại, nên marketing sửa lời xong bấm lại nút cũng an toàn.
     */
    @Transactional
    public StarterPackResult installStarterPack(Integer actorUserId) {
        int created = 0;
        int skipped = 0;
        for (CrmStarterTemplates.Spec s : CrmStarterTemplates.ALL) {
            if (templateRepository.existsByGroupKeyAndLocale(s.groupKey(), s.locale())) {
                skipped++;
                continue;
            }
            templateRepository.save(CrmTemplate.builder()
                    .name(s.name()).kind(s.kind()).layout(s.layout()).subject(s.subject()).bodyMarkdown(s.body())
                    .locale(s.locale()).groupKey(s.groupKey()).preheader(s.preheader())
                    .ctaLabel(s.ctaLabel()).ctaUrl(s.ctaUrl()).createdByUserId(actorUserId).build());
            created++;
        }
        return new StarterPackResult(created, skipped);
    }

    /** Lưu trữ, không xoá: thư đã gửi vẫn tham chiếu template này qua {@code crm_messages.template_id}. */
    @Transactional
    public void archive(Integer id) {
        CrmTemplate t = require(id);
        if (t.getArchivedAt() == null) {
            t.setArchivedAt(LocalDateTime.now());
            templateRepository.save(t);
        }
    }

    /**
     * Gửi thử một mẫu ĐÃ LƯU tới email người bấm. Không tạo crm_messages, không vào timeline; audit TEST_SEND và dùng
     * chung trần 20 lần/ngày/người với gửi thử 1-1. contactId null thì render với dữ liệu rỗng và cảnh báo biến thiếu.
     */
    public TestSent sendTest(Integer id, TestTemplate request, Integer actorUserId, String actorEmail, CrmScope scope) {
        String recipient = request == null || request.toEmail() == null || request.toEmail().isBlank()
                ? actorEmail : request.toEmail().trim();
        if (recipient == null || recipient.isBlank()) {
            throw new BusinessException("CRM_TEST_NO_EMAIL", "Tài khoản của bạn chưa có email để nhận thư thử");
        }
        // Một địa chỉ duy nhất: chặn danh sách "a@x,b@y" biến thư thử thành đường gửi hàng loạt (trần 20 lần/ngày vẫn áp).
        if (!SINGLE_ADDRESS.matcher(recipient).matches()) {
            throw new BusinessException("CRM_TEST_EMAIL_INVALID", "Email nhận thư thử không hợp lệ");
        }
        CrmTemplate template = require(id);
        Integer contactId = request == null ? null : request.contactId();
        CrmContact contact = contactId == null ? CrmContact.builder().build()
                : requireVisibleContact(contactId, scope);
        var context = new CrmTemplateRenderer.Context(userNames.nameOf(actorUserId), userNames.nameOf(contact.getOwnerUserId()))
                .withSigner(userNames.signerOf(actorUserId));
        String unsubscribeUrl = template.getKind() == CrmTemplateKind.CAMPAIGN ? PREVIEW_UNSUBSCRIBE_URL : null;
        CrmTemplateRenderer.Rendered mail = renderer.render(template, contact, unsubscribeUrl, senderIdentity, context);
        if (!mail.missing().isEmpty()) {
            log.warn("[CRM-TEMPLATE] gửi thử mẫu {} contact={} biến thiếu: {}", id, contactId, mail.missing());
        }
        Map<String, Object> auditDetail = new HashMap<>();
        auditDetail.put("templateId", id);
        auditDetail.put("to", CrmContactService.maskEmail(recipient));
        if (!mail.missing().isEmpty()) auditDetail.put("missing", mail.missing());

        var reservation = tx.execute(status -> {
            // Cùng ổ khoá với gửi thử chiến dịch/1-1: tổng TEST_SEND của một người không vượt 20/ngày.
            jdbc.queryForList("SELECT pg_advisory_xact_lock(hashtext('crm.test.send'), ?)", actorUserId);
            long today = auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                    actorUserId, CrmAuditService.TEST_SEND, LocalDate.now().atStartOfDay());
            if (today >= TEST_SENDS_PER_DAY) {
                throw new BusinessException("CRM_TEST_LIMIT",
                        "Hôm nay bạn đã gửi thử " + TEST_SENDS_PER_DAY + " thư, hãy thử lại vào ngày mai");
            }
            return auditService.record(CrmAuditService.TEST_SEND, actorUserId, contact.getId(), null, auditDetail);
        });

        try {
            String from = template.getKind() == CrmTemplateKind.CAMPAIGN ? campaignFrom : testFrom;
            mailGateway.send(new MailGateway.OutboundMail("template-test-" + UUID.randomUUID(), from, recipient,
                    null, "[TEST] " + mail.subject(), mail.html(), mail.text(), Map.of(), Map.of()));
        } catch (RuntimeException ex) {
            tx.executeWithoutResult(status -> {
                auditRepository.deleteById(reservation.getId());
                auditService.record(CrmAuditService.TEST_SEND_FAILED, actorUserId, contact.getId(), null,
                        Map.of("templateId", id, "error", ex.getClass().getSimpleName()));
            });
            throw new BusinessException("CRM_TEST_SEND_FAILED", "Gửi thử thất bại, chưa trừ lượt thử");
        }
        return new TestSent(CrmContactService.maskEmail(recipient), !"log".equalsIgnoreCase(mailProvider));
    }

    private static final java.util.regex.Pattern SINGLE_ADDRESS =
            java.util.regex.Pattern.compile("^[^\\s,;<>\"@]+@[^\\s,;<>\"@]+\\.[^\\s,;<>\"@]+$");

    private CrmContact requireVisibleContact(Integer contactId, CrmScope scope) {
        return contactRepository.findOne(CrmContactSpecs.visibleTo(scope)
                        .and((root, query, cb) -> cb.equal(root.get("id"), contactId))
                        .and((root, query, cb) -> cb.isNull(root.get("erasedAt"))))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách CRM " + contactId));
    }

    /** Dựng thử thư với dữ liệu một khách thật (nếu có) hoặc dữ liệu mẫu; không gửi, không ghi gì. */
    @Transactional(readOnly = true)
    public RenderedPreview preview(PreviewTemplate request, Integer actorUserId, CrmScope scope) {
        CrmContact contact = request.contactId() != null
                ? requireVisibleContact(request.contactId(), scope)
                : CrmContact.builder().centerName("Trung tâm Sao Mai").contactName("Chị Lan").build();
        requireHttps(request.heroImageUrl());
        requireHttps(request.ctaUrl());
        // Xem trước dùng đúng khung và chân thư như thư thật; người gửi là người đang xem, người phụ trách theo khách.
        var context = new CrmTemplateRenderer.Context(userNames.nameOf(actorUserId), userNames.nameOf(contact.getOwnerUserId()))
                .withSigner(userNames.signerOf(actorUserId));
        CrmTemplateLayout layout = request.layout() != null ? request.layout() : CrmTemplateLayout.LETTER;
        // Khối kiểm như khi lưu: xem trước không được dựng thứ mà lưu sẽ từ chối.
        String blocksJson = layout == CrmTemplateLayout.BLOCKS ? CrmBlocks.toJson(CrmBlocks.validate(request.blocks())) : null;
        // Thư 1-1 gửi thật không có chân huỷ đăng ký (xem CrmMessageService), nên xem trước 1-1 cũng không được có.
        String unsubscribeUrl = request.kind() == CrmTemplateKind.ONE_TO_ONE ? null : PREVIEW_UNSUBSCRIBE_URL;
        CrmTemplateRenderer.Rendered out = renderer.render(layout, request.subject(), request.bodyMarkdown(),
                request.preheader(), request.heroImageUrl(), request.heroAlt(), request.ctaLabel(), request.ctaUrl(),
                request.locale(), contact, unsubscribeUrl, null, context, blocksJson);
        return new RenderedPreview(out.subject(), out.html(), out.missing());
    }

    private CrmTemplate require(Integer id) {
        return templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy template " + id));
    }

    /** Điều kiện lọc dùng chung cho list mảng và list trang; mọi trường null được bỏ khỏi SQL (không bind NULL). */
    private static Specification<CrmTemplate> specification(TemplateFilter filter) {
        TemplateFilter f = filter == null
                ? new TemplateFilter(null, null, null, null, null, false) : filter;
        return (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            // Mặc định chỉ mẫu đang dùng, giữ đúng hành vi GET /templates cũ; archived=true xem kho lưu trữ.
            if (Boolean.TRUE.equals(f.archived())) {
                all.add(cb.isNotNull(root.get("archivedAt")));
            } else {
                all.add(cb.isNull(root.get("archivedAt")));
            }
            if (f.kind() != null) all.add(cb.equal(root.get("kind"), f.kind()));
            if (f.layout() != null) all.add(cb.equal(root.get("layout"), f.layout()));
            if (f.locale() != null) all.add(cb.equal(cb.lower(root.get("locale")), f.locale().toLowerCase(Locale.ROOT)));
            if (f.groupKey() != null) all.add(cb.equal(root.get("groupKey"), f.groupKey()));
            if (f.q() != null) {
                String pattern = "%" + escapeLike(f.q().toLowerCase(Locale.ROOT)) + "%";
                // Chỉ tên và tiêu đề: tìm trong body sẽ quét TEXT lớn và dễ khớp từ vô nghĩa.
                all.add(cb.or(cb.like(cb.lower(root.get("name")), pattern, '\\'),
                        cb.like(cb.lower(root.get("subject")), pattern, '\\')));
            }
            return cb.and(all.toArray(new Predicate[0]));
        };
    }

    /** Tên bản sao không vượt 120 ký tự của cột name. */
    static String duplicateName(String sourceName) {
        String suffix = " (bản sao)";
        String name = sourceName == null ? "" : sourceName.trim();
        if (name.length() + suffix.length() <= 120) return name + suffix;
        return name.substring(0, 120 - suffix.length()).trim() + suffix;
    }

    /** Mốc dùng gần nhất của mẫu: chiến dịch hoặc thư, cái nào mới hơn. */
    private static LocalDateTime later(LocalDateTime a, LocalDateTime b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.isAfter(b) ? a : b;
    }

    /** Người dùng gõ % hoặc _ thì tìm đúng ký tự đó, không phải ký tự đại diện. */
    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private TemplateView toView(CrmTemplate t, TemplateStats stats) {
        return new TemplateView(t.getId(), t.getName(), t.getKind(), t.getSubject(), t.getBodyMarkdown(), t.getUpdatedAt(),
                t.getLayout(), t.getLocale(), t.getGroupKey(), t.getPreheader(), t.getHeroImageUrl(), t.getHeroAlt(),
                t.getCtaLabel(), t.getCtaUrl(), t.getArchivedAt(), t.getRevision() == null ? 0 : t.getRevision(),
                stats == null ? EMPTY_STATS : stats, t.getBlocks() == null ? null : CrmBlocks.parse(t.getBlocks()));
    }
}
