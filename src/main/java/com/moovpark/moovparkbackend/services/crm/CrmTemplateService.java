package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.RenderedPreview;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TemplateView;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmTemplate;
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

    private final CrmTemplateRepository templateRepository;
    private final CrmTemplateRenderer renderer;
    private final CrmContactService contactService;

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
        return toView(templateRepository.save(CrmTemplate.builder()
                .name(request.name().trim()).kind(request.kind()).subject(request.subject().trim())
                .bodyMarkdown(request.bodyMarkdown()).createdByUserId(actorUserId).build()));
    }

    @Transactional
    public TemplateView update(Integer id, SaveTemplate request) {
        CrmTemplate t = require(id);
        t.setName(request.name().trim());
        t.setKind(request.kind());
        t.setSubject(request.subject().trim());
        t.setBodyMarkdown(request.bodyMarkdown());
        return toView(templateRepository.save(t));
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
    public RenderedPreview preview(PreviewTemplate request) {
        CrmContact contact = request.contactId() != null
                ? contactService.require(request.contactId())
                : CrmContact.builder().centerName("Trung tâm Sao Mai").contactName("Chị Lan").build();
        CrmTemplateRenderer.Rendered out = renderer.render(request.subject(), request.bodyMarkdown(), contact, null);
        return new RenderedPreview(out.subject(), out.html());
    }

    private CrmTemplate require(Integer id) {
        return templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy template " + id));
    }

    private TemplateView toView(CrmTemplate t) {
        return new TemplateView(t.getId(), t.getName(), t.getKind(), t.getSubject(), t.getBodyMarkdown(), t.getUpdatedAt());
    }
}
