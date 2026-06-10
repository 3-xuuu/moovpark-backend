package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.OnboardingStatusResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Attachment;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TrainingMaterialRead;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import com.moovpark.moovparkbackend.repositories.AttachmentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TrainingMaterialReadRepository;
import com.moovpark.moovparkbackend.services.OnboardingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class OnboardingServiceImpl implements OnboardingService {

    private final PartnerRepository partnerRepository;
    private final AttachmentRepository attachmentRepository;
    private final TrainingMaterialReadRepository readRepository;

    @Override
    @Transactional(readOnly = true)
    public OnboardingStatusResponse getStatus(Integer userId) {
        Partner partner = resolvePartner(userId);

        // Tập file BẮT BUỘC = mandatory + ngôn ngữ phù hợp partner.
        Set<Integer> requiredIds = mandatoryMaterialIds(partner);

        // Tập file partner đã đọc, giao với tập bắt buộc (file không bắt buộc không tính).
        Set<Integer> readIds = readRepository.findByPartnerId(partner.getId()).stream()
                .map(TrainingMaterialRead::getAttachmentId)
                .filter(requiredIds::contains)
                .collect(Collectors.toSet());

        // WHY completed khi requiredIds rỗng: chưa có file bắt buộc nào -> không chặn ai.
        boolean completed = readIds.size() >= requiredIds.size();

        return new OnboardingStatusResponse(
                completed,
                requiredIds.size(),
                readIds.size(),
                List.copyOf(readIds)
        );
    }

    @Override
    @Transactional
    public void markRead(Integer userId, Integer attachmentId) {
        Partner partner = resolvePartner(userId);
        assertTrainingMaterial(attachmentId);

        // Idempotent: tick lại file đã đọc không tạo bản ghi trùng (unique constraint chặn,
        // nhưng check trước để khỏi ném lỗi DB không cần thiết).
        if (readRepository.existsByPartnerIdAndAttachmentId(partner.getId(), attachmentId)) {
            return;
        }

        readRepository.save(TrainingMaterialRead.builder()
                .partnerId(partner.getId())
                .attachmentId(attachmentId)
                .build());
    }

    @Override
    @Transactional
    public void unmarkRead(Integer userId, Integer attachmentId) {
        Partner partner = resolvePartner(userId);
        readRepository.deleteByPartnerIdAndAttachmentId(partner.getId(), attachmentId);
    }

    // ──────────────────────────── helpers ────────────────────────────

    private Partner resolvePartner(Integer userId) {
        return partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy partner cho user ID: " + userId));
    }

    /**
     * ID các file đào tạo BẮT BUỘC partner phải đọc.
     * Lọc ngôn ngữ: chỉ tính file cùng sourceLang của partner HOẶC 'all'
     * (file đa ngữ dùng chung). Mirror filter ngôn ngữ phía FE TrainClient.
     */
    private Set<Integer> mandatoryMaterialIds(Partner partner) {
        String lang = partner.getSourceLang() != null ? partner.getSourceLang() : "vi";
        return attachmentRepository
                .findByAttachableTypeAndMandatoryTrue(AttachableType.TRAINING_MATERIAL)
                .stream()
                .filter(a -> {
                    String fileLang = a.getLanguage() != null ? a.getLanguage() : "all";
                    return "all".equals(fileLang) || lang.equals(fileLang);
                })
                .map(Attachment::getId)
                .collect(Collectors.toSet());
    }

    /** Đảm bảo attachment tồn tại VÀ đúng là tài liệu đào tạo (chống tick nhầm attachment khác). */
    private void assertTrainingMaterial(Integer attachmentId) {
        Attachment a = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy tài liệu đào tạo ID: " + attachmentId));
        if (a.getAttachableType() != AttachableType.TRAINING_MATERIAL) {
            throw new BusinessException("Attachment không phải tài liệu đào tạo.");
        }
    }
}
