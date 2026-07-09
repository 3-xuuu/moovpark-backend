package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.MessageTemplateRequests.SaveTemplateRequest;
import com.moovpark.moovparkbackend.dto.response.MessageTemplateResponses.TemplateResponse;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.MessageTemplate;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.MessageTemplateRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Kịch bản trả lời soạn sẵn.
 *
 * <p>Bất đối xứng có chủ đích: ai cũng ĐỌC được (staff soạn tin cần chúng), chỉ chủ
 * trường mới SỬA. Một SALES sửa được bảng giá dùng chung là một SALES báo sai giá
 * cho cả trường.</p>
 */
@Service
@RequiredArgsConstructor
public class MessageTemplateService {

    private final MessageTemplateRepository repository;
    private final PartnerRepository partnerRepository;
    private final CallerContextService callerContextService;

    /** Kịch bản còn bật — cái staff nhìn thấy lúc soạn tin. */
    @Transactional(readOnly = true)
    public List<TemplateResponse> listActive(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        return repository.findActiveByRootScope(ctx.partnerId()).stream().map(this::toResponse).toList();
    }

    /** Cả kịch bản đã tắt — màn quản lý của chủ trường. */
    @Transactional(readOnly = true)
    public List<TemplateResponse> listAll(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        requireOwner(ctx);
        return repository.findAllByRootScope(ctx.partnerId()).stream().map(this::toResponse).toList();
    }

    @Transactional
    public TemplateResponse create(User user, SaveTemplateRequest request) {
        CallerContext ctx = callerContextService.resolve(user);
        requireOwner(ctx);

        MessageTemplate t = MessageTemplate.builder()
                .partnerId(ctx.partnerId())
                .title(request.title().trim())
                .body(request.body())
                .category(blankToNull(request.category()))
                .sortOrder(request.sortOrder() != null ? request.sortOrder() : 0)
                .active(request.active() == null || request.active())
                .build();
        repository.save(t);
        return toResponse(t);
    }

    @Transactional
    public TemplateResponse update(User user, Integer id, SaveTemplateRequest request) {
        CallerContext ctx = callerContextService.resolve(user);
        requireOwner(ctx);
        MessageTemplate t = load(ctx, id);

        t.setTitle(request.title().trim());
        t.setBody(request.body());
        t.setCategory(blankToNull(request.category()));
        // Null = không đụng tới. Client sửa tiêu đề không phải gửi kèm cả thứ tự và
        // trạng thái bật/tắt, kẻo quên một trường là vô tình reset nó.
        if (request.sortOrder() != null) t.setSortOrder(request.sortOrder());
        if (request.active() != null) t.setActive(request.active());

        repository.save(t);
        return toResponse(t);
    }

    @Transactional
    public void delete(User user, Integer id) {
        CallerContext ctx = callerContextService.resolve(user);
        requireOwner(ctx);
        repository.delete(load(ctx, id));
    }

    /**
     * Ghi nhận một lần chèn. Staff gọi được (đây là hành động của họ), nhưng chỉ với
     * kịch bản trong phạm vi tenant mình — nếu không, bộ đếm của trường khác bị bơm.
     */
    @Transactional
    public void markUsed(User user, Integer id) {
        CallerContext ctx = callerContextService.resolve(user);
        load(ctx, id);
        repository.incrementUsage(id);
    }

    // ─────────────────────────── Helpers ───────────────────────────

    private MessageTemplate load(CallerContext ctx, Integer id) {
        return repository.findByIdInRootScope(id, ctx.partnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Template not found: " + id));
    }

    private static void requireOwner(CallerContext ctx) {
        if (!ctx.isOwner()) {
            throw new ForbiddenException("Only the school owner can manage message templates.");
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private TemplateResponse toResponse(MessageTemplate t) {
        String partnerName = partnerRepository.findById(t.getPartnerId())
                .map(Partner::getName)
                .orElse(null);
        return TemplateResponse.builder()
                .id(t.getId())
                .partnerId(t.getPartnerId())
                .partnerName(partnerName)
                .category(t.getCategory())
                .title(t.getTitle())
                .body(t.getBody())
                .sortOrder(t.getSortOrder())
                .active(t.getActive())
                .usageCount(t.getUsageCount())
                .build();
    }
}
