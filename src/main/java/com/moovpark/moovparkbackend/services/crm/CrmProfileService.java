package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmResponses.AwaitingReply;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignReceived;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.FocusView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TaskView;
import com.moovpark.moovparkbackend.models.CrmCampaign;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.repositories.CrmCampaignRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.CrmTaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Các khối phụ của hồ sơ khách (Phase 3): Focus (việc đáng làm tiếp), chiến dịch đã nhận, gợi ý tag. Chỉ đọc. Người gọi
 * đã qua {@code CrmAccessGuard#requireVisible}.
 */
@Service
@RequiredArgsConstructor
public class CrmProfileService {

    /** Số việc mở đưa vào khối Focus: đủ để sales thấy việc kế tiếp, không biến khối thành danh sách việc. */
    private static final int FOCUS_TASKS = 3;
    private static final int CAMPAIGNS_MAX = 50;
    private static final int TAGS_MAX = 20;

    private final CrmContactService contactService;
    private final CrmTaskRepository taskRepository;
    private final CrmMessageRepository messageRepository;
    private final CrmCampaignRepository campaignRepository;
    private final CrmContactRepository contactRepository;

    /**
     * Khối Focus. Thứ tự ưu tiên của gợi ý: lead chờ nhận (có đồng hồ) &gt; khách đang chờ trả lời &gt; hẹn liên hệ quá hạn &gt;
     * việc đến hạn &gt; không có gì gấp.
     */
    @Transactional(readOnly = true)
    public FocusView focus(Integer contactId) {
        CrmContact c = contactService.require(contactId);
        LocalDateTime now = LocalDateTime.now();
        List<TaskView> tasks = taskRepository.findByContactIdAndDoneAtIsNullOrderByDueAtAsc(contactId, PageRequest.of(0, FOCUS_TASKS))
                .stream().map(t -> new TaskView(t.getId(), t.getContactId(), t.getTitle(), t.getDueAt(), t.getAssigneeUserId(), t.getDoneAt()))
                .toList();

        // "Chờ trả lời" = thư/tin khách gửi (không tính thư tự động) mà sau đó ta chưa gửi gì.
        AwaitingReply awaiting = messageRepository.findLatestInbound(contactId, PageRequest.of(0, 1)).stream().findFirst()
                .map(m -> {
                    LocalDateTime at = m.getSentAt() != null ? m.getSentAt() : m.getCreatedAt();
                    return messageRepository.existsOutboundAfter(contactId, at)
                            ? null : new AwaitingReply(m.getId(), m.getChannel(), at, m.getSubject());
                }).orElse(null);

        boolean overdue = c.getNextFollowUpAt() != null && !c.getNextFollowUpAt().isAfter(now);
        boolean pendingLead = "PENDING".equals(c.getAssignmentStatus());
        boolean taskDue = tasks.stream().anyMatch(t -> t.dueAt() != null && !t.dueAt().isAfter(now));
        String suggestion = pendingLead ? "ACCEPT_LEAD" : awaiting != null ? "REPLY" : overdue ? "FOLLOW_UP_OVERDUE" : taskDue ? "TASK_DUE" : "NONE";
        return new FocusView(suggestion, tasks, c.getNextFollowUpAt(), overdue, awaiting, c.getAssignmentStatus(),
                c.getAcceptExpiresAt(), messageRepository.earliestScheduled(contactId));
    }

    /** Chiến dịch khách đã nhận (tối đa {@value #CAMPAIGNS_MAX}), mới nhất trước. */
    @Transactional(readOnly = true)
    public List<CampaignReceived> campaigns(Integer contactId) {
        contactService.require(contactId);
        List<CrmMessage> messages = messageRepository
                .findByContactIdAndCampaignIdIsNotNullOrderByCreatedAtDesc(contactId, PageRequest.of(0, CAMPAIGNS_MAX));
        Map<Integer, String> names = campaignRepository.findAllById(messages.stream().map(CrmMessage::getCampaignId).distinct().toList())
                .stream().collect(Collectors.toMap(CrmCampaign::getId, CrmCampaign::getName, (a, b) -> a));
        return messages.stream().map(m -> new CampaignReceived(m.getCampaignId(), names.get(m.getCampaignId()),
                m.getSentAt(), m.getStatus().name(), m.getOpenedAt() != null, m.getClickedAt() != null,
                m.getStatus() == CrmMessageStatus.BOUNCED || m.getBouncedAt() != null, m.getUnsubscribedAt() != null, m.getReasonCode())).toList();
    }

    /**
     * Gợi ý tag theo tiền tố ({@value #TAGS_MAX} tên đầu theo thứ tự chữ). Tên tag là từ vựng chung của đội: mọi nhân viên CRM
     * đã lọc được theo bất kỳ tag nào, nên không giới hạn theo phạm vi vùng.
     */
    @Transactional(readOnly = true)
    public List<String> tags(String prefix) {
        // Bỏ ký tự đại diện của LIKE trong chữ người gõ để "%" không khớp mọi tag.
        String q = prefix == null ? "" : prefix.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("[%_\\\\]", "");
        return contactRepository.findTagNamesStartingWith(q + "%", PageRequest.of(0, TAGS_MAX));
    }
}
