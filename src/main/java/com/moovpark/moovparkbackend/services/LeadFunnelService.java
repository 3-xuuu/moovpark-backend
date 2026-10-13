package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.LeadActivity;
import com.moovpark.moovparkbackend.models.LeadStageEvent;
import com.moovpark.moovparkbackend.models.enums.LeadActivityType;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import com.moovpark.moovparkbackend.repositories.LeadActivityRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.LeadStageEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Phễu lead tự đổi bước theo việc hệ thống đã làm (docs/VONG_DOI_HOC_VIEN_PLAN.md L3, §4.1): đặt test → ĐÃ TƯ VẤN, đặt học thử →
 * HỌC THỬ, nhập học → mốc {@code enrolled_at}, đơn hết hạn / bị huỷ → quay về ĐÃ TƯ VẤN kèm việc gọi lại cho SALES.
 *
 * <p>Chỉ tiến, không lùi: lead đã ở bước sau thì giữ nguyên. Mỗi lần đổi ghi một dòng sự kiện và một ghi chú nội bộ để SALES
 * thấy vì sao lead đổi bước. Không bao giờ đụng lead đã MẤT (LOST).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LeadFunnelService {

    private final LeadRepository leadRepository;
    private final LeadStageEventRepository stageEventRepository;
    private final LeadActivityRepository activityRepository;

    /** Đưa lead tới {@code target} nếu lead đang ở bước trước đó (NEW → CONTACTED → CONSULTED → TRIAL). */
    @Transactional
    public void advance(Lead lead, LeadStage target, Integer actorStaffId, String reason) {
        if (lead == null || !isEarlier(lead.getStage(), target)) return;
        LeadStage from = lead.getStage();
        lead.setStage(target);
        leadRepository.save(lead);
        stageEventRepository.save(LeadStageEvent.builder()
                .leadId(lead.getId()).fromStage(from).toStage(target).actorStaffId(actorStaffId).build());
        note(lead, actorStaffId, reason);
        log.info("Lead {} advanced {} -> {}: {}", lead.getId(), from, target, reason);
    }

    /** Ghi một ghi chú nội bộ vào nhật ký chăm sóc (không tính là liên hệ phụ huynh). */
    @Transactional
    public void note(Lead lead, Integer actorStaffId, String content) {
        if (lead == null || content == null || content.isBlank()) return;
        LocalDateTime now = LocalDateTime.now();
        activityRepository.save(LeadActivity.builder()
                .leadId(lead.getId()).actorStaffId(actorStaffId).type(LeadActivityType.NOTE)
                .content(content).occurredAt(now).build());
    }

    /** Lead có ghi danh ACTIVE: đặt mốc nhập học lần đầu. */
    @Transactional
    public void markEnrolled(Integer leadId) {
        if (leadId == null) return;
        leadRepository.findById(leadId).ifPresent(lead -> {
            if (lead.getEnrolledAt() != null) return;
            lead.setEnrolledAt(LocalDateTime.now());
            leadRepository.save(lead);
            note(lead, null, "Enrolled: the order was paid and the student joined the class.");
        });
    }

    /**
     * Đơn của lead hết hạn / bị huỷ / bị từ chối trước khi nhập học: lead đã chốt quay về ĐÃ TƯ VẤN và đến hạn gọi lại ngay,
     * để SALES thấy ở màn "Cần liên hệ". Lead chưa chốt hoặc đã nhập học thì giữ nguyên.
     */
    @Transactional
    public void returnToConsulted(Integer leadId, String reason) {
        if (leadId == null) return;
        leadRepository.findById(leadId).ifPresent(lead -> {
            if (lead.getStage() != LeadStage.WON || lead.getEnrolledAt() != null) return;
            lead.setStage(LeadStage.CONSULTED);
            lead.setNextFollowUpAt(LocalDateTime.now());
            leadRepository.save(lead);
            stageEventRepository.save(LeadStageEvent.builder()
                    .leadId(lead.getId()).fromStage(LeadStage.WON).toStage(LeadStage.CONSULTED).build());
            note(lead, null, "Back to consulted: " + (reason == null || reason.isBlank() ? "the order did not complete." : reason));
        });
    }

    private static boolean isEarlier(LeadStage current, LeadStage target) {
        if (current == null) return true;
        if (current == LeadStage.WON || current == LeadStage.LOST) return false;
        return current.ordinal() < target.ordinal();
    }
}
