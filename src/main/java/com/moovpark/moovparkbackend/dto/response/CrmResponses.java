package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmNoteType;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/** Response DTO của CRM email nội bộ. Entity không bao giờ ra khỏi controller. */
public final class CrmResponses {

    private CrmResponses() {}

    public record PageResult<T>(List<T> items, int page, int size, long total) {}

    /**
     * Email và SĐT trả về dạng che (xem {@code CrmContactService#mask}): danh sách khách có thể bị chụp màn hình,
     * còn gửi thư thì CRM tự lấy email thật từ DB, không cần FE biết.
     */
    public record ContactSummary(
            Integer id, String centerName, String contactName, String emailMasked, String province,
            CrmSource source, CrmStage stage, Integer ownerUserId, int score,
            LocalDateTime nextFollowUpAt, LocalDateTime lastActivityAt, boolean canReceiveCampaign,
            Set<String> tags) {}

    public record ContactDetail(
            Integer id, String centerName, String contactName, String emailMasked, String phoneMasked,
            String province, String country, CrmSource source, Integer partnerId, String consentNote,
            Integer ownerUserId, CrmStage stage, String lostReason, BigDecimal expectedValue, int score,
            LocalDateTime nextFollowUpAt, LocalDateTime lastActivityAt,
            LocalDateTime unsubscribedAt, LocalDateTime bouncedAt, LocalDateTime complainedAt,
            LocalDateTime createdAt, Set<String> tags) {}

    /**
     * Một dòng của dòng thời gian khách. {@code kind}: MESSAGE_OUT, MESSAGE_IN, NOTE, STAGE, TASK.
     * {@code detail} của thư IN là chữ thuần (đã bỏ HTML) để FE không phải render HTML của người lạ.
     */
    public record TimelineItem(
            String kind, LocalDateTime at, String title, String detail, Integer actorUserId,
            String status) {}

    public record TemplateView(
            Integer id, String name, CrmTemplateKind kind, String subject, String bodyMarkdown,
            LocalDateTime updatedAt) {}

    public record RenderedPreview(String subject, String html) {}

    public record MessageQueued(Integer messageId, CrmMessageStatus status) {}

    public record NoteView(Integer id, CrmNoteType type, String content, Integer authorUserId, LocalDateTime occurredAt) {}

    public record TaskView(Integer id, Integer contactId, String title, LocalDateTime dueAt,
                           Integer assigneeUserId, LocalDateTime doneAt) {}

    public record SyncResult(int created, int existing, int skippedNoEmail) {}
}
