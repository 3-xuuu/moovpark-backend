package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.RenderedPreview;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.StarterPackResult;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TemplateView;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmTemplate;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;
import com.moovpark.moovparkbackend.repositories.CrmTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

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

    @Transactional(readOnly = true)
    public List<TemplateView> list() {
        return templateRepository.findByArchivedAtIsNullOrderByNameAsc().stream().map(this::toView).toList();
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

    private TemplateView toView(CrmTemplate t) {
        return new TemplateView(t.getId(), t.getName(), t.getKind(), t.getSubject(), t.getBodyMarkdown(), t.getUpdatedAt(),
                t.getLayout(), t.getLocale(), t.getGroupKey(), t.getPreheader(), t.getHeroImageUrl(), t.getHeroAlt(),
                t.getCtaLabel(), t.getCtaUrl());
    }
}
