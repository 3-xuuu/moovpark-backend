package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.RenderedPreview;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.StarterPackResult;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TemplateStats;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TemplateVariable;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TemplateView;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmTemplate;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;
import com.moovpark.moovparkbackend.repositories.CrmTemplateRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Quản lý mẫu thư và xem trước. */
@Service
@RequiredArgsConstructor
public class CrmTemplateService {

    /** Link huỷ đăng ký giả cho xem trước mẫu chiến dịch: chân thư hiện đúng như thư thật mà không có token thật. */
    private static final String PREVIEW_UNSUBSCRIBE_URL = "https://moovpark.com/unsubscribe/preview";

    private final CrmTemplateRepository templateRepository;
    private final CrmTemplateRenderer renderer;
    private final CrmContactService contactService;
    private final CrmUserNames userNames;
    private final CrmAuditService auditService;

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

    /** Danh sách không phân trang, giữ shim mảng cho web cũ. */
    @Transactional(readOnly = true)
    public List<TemplateView> list(TemplateFilter filter) {
        return templateRepository.findAll(specification(filter),
                Sort.by(Sort.Direction.ASC, "name").and(Sort.by("id"))).stream().map(this::toView).toList();
    }

    /** Danh sách có trang; cùng bộ lọc với {@link #list(TemplateFilter)}. */
    @Transactional(readOnly = true)
    public PageResult<TemplateView> page(TemplateFilter filter, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<CrmTemplate> result = templateRepository.findAll(specification(filter),
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "name").and(Sort.by("id"))));
        List<TemplateView> items = result.getContent().stream().map(this::toView).toList();
        return new PageResult<>(items, result.getNumber(), result.getSize(), result.getTotalElements());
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

    /** Số lần dùng mẫu, gom trong một câu SQL (xem {@link CrmTemplateRepository#usageOf(Integer)}). */
    @Transactional(readOnly = true)
    public TemplateStats stats(Integer id) {
        require(id); // 404 nếu mẫu không tồn tại
        CrmTemplateRepository.Usage usage = templateRepository.usageOf(id);
        LocalDateTime last = later(usage.getLastCampaignAt(), usage.getLastMessageAt());
        return new TemplateStats(usage.getCampaignUses(), usage.getCampaignMessages(), usage.getOneToOneUses(),
                last, usage.getActiveCampaigns());
    }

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
                .createdByUserId(actorUserId)
                .build());
        auditService.record(CrmAuditService.TEMPLATE_DUPLICATED, actorUserId, null, null,
                Map.of("sourceTemplateId", id, "templateId", copy.getId()));
        return toView(copy);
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
        return toView(templateRepository.save(t));
    }

    @Transactional
    public TemplateView update(Integer id, SaveTemplate request) {
        CrmTemplate t = require(id);
        apply(t, request);
        return toView(templateRepository.save(t));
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
        t.setBodyMarkdown(r.bodyMarkdown());
        t.setLayout(r.layout() != null ? r.layout() : CrmTemplateLayout.defaultFor(r.kind()));
        t.setLocale(blankToNull(r.locale()));
        t.setGroupKey(blankToNull(r.groupKey()));
        t.setPreheader(blankToNull(r.preheader()));
        t.setHeroImageUrl(blankToNull(r.heroImageUrl()));
        t.setHeroAlt(blankToNull(r.heroAlt()));
        t.setCtaLabel(blankToNull(r.ctaLabel()));
        t.setCtaUrl(blankToNull(r.ctaUrl()));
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

    /** Dựng thử thư với dữ liệu một khách thật (nếu có) hoặc dữ liệu mẫu; không gửi, không ghi gì. */
    @Transactional(readOnly = true)
    public RenderedPreview preview(PreviewTemplate request, Integer actorUserId) {
        CrmContact contact = request.contactId() != null
                ? contactService.require(request.contactId())
                : CrmContact.builder().centerName("Trung tâm Sao Mai").contactName("Chị Lan").build();
        requireHttps(request.heroImageUrl());
        requireHttps(request.ctaUrl());
        // Xem trước dùng đúng khung và chân thư như thư thật; người gửi là người đang xem, người phụ trách theo khách.
        var context = new CrmTemplateRenderer.Context(userNames.nameOf(actorUserId), userNames.nameOf(contact.getOwnerUserId()));
        CrmTemplateLayout layout = request.layout() != null ? request.layout() : CrmTemplateLayout.LETTER;
        // Thư 1-1 gửi thật không có chân huỷ đăng ký (xem CrmMessageService), nên xem trước 1-1 cũng không được có.
        String unsubscribeUrl = request.kind() == CrmTemplateKind.ONE_TO_ONE ? null : PREVIEW_UNSUBSCRIBE_URL;
        CrmTemplateRenderer.Rendered out = renderer.render(layout, request.subject(), request.bodyMarkdown(),
                request.preheader(), request.heroImageUrl(), request.heroAlt(), request.ctaLabel(), request.ctaUrl(),
                request.locale(), contact, unsubscribeUrl, null, context);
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

    private TemplateView toView(CrmTemplate t) {
        return new TemplateView(t.getId(), t.getName(), t.getKind(), t.getSubject(), t.getBodyMarkdown(), t.getUpdatedAt(),
                t.getLayout(), t.getLocale(), t.getGroupKey(), t.getPreheader(), t.getHeroImageUrl(), t.getHeroAlt(),
                t.getCtaLabel(), t.getCtaUrl(), t.getArchivedAt());
    }
}
