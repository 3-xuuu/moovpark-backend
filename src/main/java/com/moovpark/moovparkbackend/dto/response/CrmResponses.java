package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmNoteType;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
import com.moovpark.moovparkbackend.models.enums.CrmConsent;
import com.moovpark.moovparkbackend.models.enums.CrmLifecycle;
import com.moovpark.moovparkbackend.models.enums.CrmSlaStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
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
            Set<String> tags, LocalDateTime createdAt, String country, String subdivisionCode,
            LocalDateTime ownerAssignedAt, String assignmentStatus, LocalDateTime acceptExpiresAt,
            Integer accountId, CrmLifecycle lifecycle,
            /** Phase C: SLA phản hồi. */
            CrmSlaStatus slaStatus, LocalDateTime slaStartedAt, LocalDateTime slaDueAt,
            LocalDateTime firstResponseAt, LocalDateTime slaBreachedAt) {}

    /** Số khách ở từng tab của danh sách: Mới, Chưa gán, Của tôi, Tất cả. */
    public record ContactCounts(long fresh, long unassigned, long mine, long all) {}

    public record ContactDetail(
            Integer id, String centerName, String contactName, String emailMasked, String phoneMasked,
            String province, String country, CrmSource source, Integer partnerId, String consentNote,
            /** Nội dung form nguồn (Lead Ads): form/campaign/ad + câu hỏi tuỳ biến. Null với nguồn khác. */
            String sourceNote,
            Integer ownerUserId, CrmStage stage, String lostReason, BigDecimal expectedValue, int score,
            LocalDateTime nextFollowUpAt, LocalDateTime lastActivityAt,
            LocalDateTime unsubscribedAt, LocalDateTime bouncedAt, LocalDateTime complainedAt,
            LocalDateTime createdAt, Set<String> tags,
            CrmConsent marketingConsent, String consentBasis, LocalDateTime consentAt,
            String subdivisionCode, LocalDateTime ownerAssignedAt, LocalDateTime erasedAt,
            String assignmentStatus, LocalDateTime acceptExpiresAt,
            /** Đã gắn id Zalo (chỉ cờ, không trả id). */
            boolean zaloLinked,
            /** Đã gắn số WhatsApp (chỉ cờ, không trả số). */
            boolean whatsappLinked,
            Integer accountId, CrmLifecycle lifecycle,
            /** Tên người phụ trách (web khỏi tra thêm); null khi chưa gán. */
            String ownerName,
            /** Người gửi chưa xác minh: thư lạ gửi tới hoặc người lạ nhắn Zalo. Hiện nhãn cảnh báo trước khi trả lời. */
            boolean unverified,
            /** Phase C: SLA phản hồi. */
            CrmSlaStatus slaStatus, LocalDateTime slaStartedAt, LocalDateTime slaDueAt,
            LocalDateTime firstResponseAt, LocalDateTime slaBreachedAt,
            /** Chỉ có ở {@code GET /contacts/{id}}; null trong phản hồi của các lệnh ghi (đỡ 3 câu đếm mỗi lần ghi). */
            ScoreBreakdown scoreBreakdown) {}

    /**
     * Thông tin liên hệ đầy đủ của một khách, trả về cho đúng người bấm "Hiện" (đã ghi nhật ký). {@code phoneE164} chỉ
     * chữ số kèm mã nước (không dấu +), null nếu số không chuẩn hoá được; {@code telUri} và {@code zaloUri} dựng từ nó.
     */
    public record RevealedContact(String email, String phone, String phoneE164, String telUri, String zaloUri) {}

    /**
     * Một dòng của dòng thời gian khách. {@code kind}: MESSAGE_OUT, MESSAGE_IN, NOTE, STAGE, TASK.
     * {@code detail} của thư IN là chữ thuần (đã bỏ HTML) để FE không phải render HTML của người lạ.
     */
    public record TimelineItem(
            String kind, LocalDateTime at, String title, String detail, Integer actorUserId,
            String status, Integer messageId,
            /** EMAIL hoặc ZALO với dòng thư/tin; null với ghi chú, giai đoạn, việc. */
            String channel,
            /** Phase 3: {@code loại:id} ổn định để web làm khoá danh sách và con trỏ phân trang ({@code NOTE:12}). */
            String id,
            /** Trường cấu trúc thay cho việc web tách chữ của {@code title}: giai đoạn đổi (STAGE). */
            String stageFrom, String stageTo,
            /** Kết quả và thời lượng cuộc gọi (NOTE kiểu CALL). */
            String outcome, Integer durationSeconds,
            /** Do hệ thống sinh (đổi giai đoạn tự động, thư chiến dịch, thư tự động) thay vì một người làm. */
            boolean isSystem) {

        /** Dạng cũ (trước Phase 3): web cũ chỉ đọc {@code title}; các trường mới để trống. */
        public TimelineItem(String kind, LocalDateTime at, String title, String detail, Integer actorUserId,
                            String status, Integer messageId, String channel) {
            this(kind, at, title, detail, actorUserId, status, messageId, channel, null, null, null, null, null, false);
        }

        public TimelineItem(String kind, LocalDateTime at, String title, String detail, Integer actorUserId,
                            String status, Integer messageId) {
            this(kind, at, title, detail, actorUserId, status, messageId, null);
        }
    }

    /** Một lát dòng thời gian theo con trỏ: {@code nextBefore} null khi hết lịch sử. */
    public record TimelineSlice(java.util.List<TimelineItem> items, String nextBefore) {}

    /** Điểm của khách theo từng nguồn: số lần và điểm cộng, để sales thấy vì sao khách có điểm này. */
    public record ScoreBreakdown(int clicks, int forms, int replies, int clickPoints, int formPoints, int replyPoints, int total) {}

    /** Thư chiến dịch khách đã nhận. Cờ đọc từ mốc thời gian của thư; không có chi tiết địa chỉ người nhận. */
    public record CampaignReceived(Integer campaignId, String campaignName, LocalDateTime sentAt, String status,
                                   boolean opened, boolean clicked, boolean bounced, boolean unsubscribed, String reasonCode) {}

    /** Thư khách gửi tới mà ta chưa trả lời. */
    public record AwaitingReply(Integer messageId, String channel, LocalDateTime receivedAt, String subject) {}

    /**
     * Khối Focus: việc đáng làm tiếp theo với khách này. {@code suggestion}: ACCEPT_LEAD, REPLY, FOLLOW_UP_OVERDUE,
     * TASK_DUE, NONE (mã ổn định, web dịch nhãn).
     */
    public record FocusView(String suggestion, java.util.List<TaskView> openTasks, LocalDateTime nextFollowUpAt,
                            boolean followUpOverdue, AwaitingReply awaitingReply, String assignmentStatus,
                            LocalDateTime acceptExpiresAt, LocalDateTime scheduledMailAt) {}

    public record TemplateView(
            Integer id, String name, CrmTemplateKind kind, String subject, String bodyMarkdown,
            LocalDateTime updatedAt,
            com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout layout, String locale, String groupKey,
            String preheader, String heroImageUrl, String heroAlt, String ctaLabel, String ctaUrl,
            /** Null = đang dùng; có mốc = đã lưu trữ. */
            LocalDateTime archivedAt,
            /** Số revision hiện tại; client gửi lại khi update. */
            Integer revision,
            /** Số liệu dùng mẫu, tính sẵn cho từng dòng để web không N+1. */
            TemplateStats stats,
            /** Khối của khung BLOCKS; null với khung khác. */
            java.util.List<com.moovpark.moovparkbackend.services.crm.CrmBlocks.Block> blocks) {}

    /** Một biến dùng được trong mẫu thư, cho chip biến ở trình soạn. */
    public record TemplateVariable(String name, String group, String description, String example, boolean required) {}

    /**
     * Thống kê dùng mẫu. {@code campaignUses} đếm chiến dịch khác nhau (kể cả nháp), {@code campaignMessages} đếm thư
     * chiến dịch đã tạo, {@code oneToOneUses} đếm thư 1:1. {@code activeCampaigns} chỉ QUEUED/SENDING.
     */
    public record TemplateStats(long campaignUses, long campaignMessages, long oneToOneUses,
                                LocalDateTime lastUsedAt, long activeCampaigns) {}

    /** @param missing tên các biến không có giá trị và không có chữ dự phòng: nên điền hoặc thêm chữ dự phòng trước khi gửi */
    public record RenderedPreview(String subject, String html, java.util.List<String> missing) {}

    /** Xem trước thư 1-1 với dữ liệu của chính khách này. Cùng dạng với {@link RenderedPreview}. */
    public record MessagePreview(String subject, String html, java.util.List<String> missing) {}

    /** Kết quả cài bộ mẫu khởi đầu: {@code skipped} là số mẫu đã có (cùng nhóm và ngôn ngữ) nên bỏ qua. */
    public record StarterPackResult(int created, int skipped) {}

    /** @param realMail false khi hệ thống đang ở chế độ ghi log (chưa gửi thật): thư thử chỉ được ghi vào log */
    public record TestSent(String to, boolean realMail) {}

    /**
     * {@code sendAfter}: sớm nhất lúc nào thư mới được gửi (hết cửa sổ Hoàn tác, hoặc giờ hẹn). {@code replayed}: yêu cầu
     * trùng khoá {@code clientRequestId} nên đây là thư đã xếp hàng từ trước.
     */
    public record MessageQueued(Integer messageId, CrmMessageStatus status, LocalDateTime sendAfter, boolean replayed) {

        public MessageQueued(Integer messageId, CrmMessageStatus status) {
            this(messageId, status, null, false);
        }
    }

    public record NoteView(Integer id, CrmNoteType type, String content, Integer authorUserId, LocalDateTime occurredAt) {}

    public record TaskView(Integer id, Integer contactId, String title, LocalDateTime dueAt,
                           Integer assigneeUserId, LocalDateTime doneAt) {}

    /** Việc cần làm kèm tên khách, để màn "việc của tôi" không phải gọi thêm từng khách. */
    public record TaskWithContact(Integer taskId, Integer contactId, String centerName, String contactName,
                                  String title, LocalDateTime dueAt) {}

    public record SyncResult(int created, int existing, int skippedNoEmail) {}

    /** Số khách thật sự được đổi tag. Id không tồn tại bị bỏ qua, nên có thể nhỏ hơn số id gửi lên. */
    public record BulkTagResult(int updated) {}

    /** Một dòng file nhập bị bỏ qua. {@code row} đánh số như trong Excel (dòng tiêu đề là 1). */
    public record ImportRowError(int row, String reason) {}

    /**
     * Kết quả nhập file. {@code dryRun = true}: chỉ xem trước, chưa ghi gì; số liệu là số SẼ xảy ra.
     * {@code errors} bị cắt ở 50 dòng đầu, {@code errorCount} là tổng thật.
     */
    public record ImportReport(boolean dryRun, int totalRows, int created, int existing, int errorCount,
                               List<ImportRowError> errors) {}

    /** Một người nhận mẫu trong bản xem trước chiến dịch; email luôn che. */
    public record SampleRecipient(String centerName, String contactName, String emailMasked) {}

    /**
     * Bản xem trước chiến dịch. {@code matching} = khớp bộ lọc; {@code eligible} = thực sự được gửi;
     * {@code blocked} = bị loại vì đã huỷ đăng ký/bounce/báo spam; {@code noConsent} = bị loại vì chưa đồng ý nhận bản tin.
     */
    public record CampaignPreview(int matching, int eligible, int blocked, int noConsent, int maxRecipients,
                                  List<SampleRecipient> sample,
                                  /** Khách đủ điều kiện khác nhưng đã nhận/đang chờ thư chiến dịch trong 7 ngày. */
                                  int frequencyCapped) {}

    public record CampaignStats(long total, long queued, long sent, long delivered, long bounced, long complained,
                                long failed, long opened, long clicked, long unsubscribed) {}

    public record CampaignView(Integer id, String name, Integer templateId, CrmCampaignStatus status,
                               LocalDateTime createdAt, LocalDateTime queuedAt, CampaignStats stats,
                               // Phase 5: nháp/hẹn giờ và thị trường. scheduledAt trả UTC (có offset) ở biên API.
                               java.time.OffsetDateTime scheduledAt, String country, Integer expectedCount,
                               Integer audienceSavedViewId) {}

    /** Kết quả xem trước người nhận của chiến dịch nháp: đếm theo lý do loại và biến còn thiếu. */
    public record CampaignAudiencePreview(int matching, int eligible, int outOfMarket, int blocked, int noConsent,
                                          int frequencyCapped,
                                          /** Chính xác khi quét đủ (≤5001 người); trên mức đó chỉ đếm phần đã quét vì campaign bị chặn. */
                                          int missingVariables, int maxRecipients,
                                          Integer expectedCount, boolean stale, boolean overLimit,
                                          java.util.Map<String, Integer> excludedByReason,
                                          java.util.Map<String, Integer> missingByVariable,
                                          List<SampleRecipient> sample) {}

    /**
     * Sức khoẻ gửi thư trong cửa sổ trượt 7 ngày (mọi thư đã gửi, kể cả 1:1; chỉ bounce vĩnh viễn được đếm vào
     * {@code bounced}). {@code level}: OK, WARN (đã quá 60% ngưỡng) hoặc PAUSED. {@code paused = true}: chiến dịch tạm
     * dừng gửi vì tỷ lệ vượt ngưỡng an toàn (thấp hơn ngưỡng khoá tài khoản của Resend). {@code reason}: BOUNCE_RATE,
     * COMPLAINT_RATE hoặc BOUNCE_AND_COMPLAINT; null ở mức OK. {@code resumedAt}: lần admin mở lại gần nhất, nếu có;
     * cửa sổ tính từ mốc đó khi nó mới hơn 7 ngày trước.
     */
    public record DeliverabilityHealth(long sent, long bounced, long complained, double bounceRate, double complaintRate,
                                       double bounceRateMax, double complaintRateMax, boolean paused, String reason,
                                       String level, int windowDays, LocalDateTime resumedAt) {}

    /** Bộ lọc danh sách khách đã lưu của một người dùng. */
    public record SavedViewItem(Integer id, String name, SavedFilter filter,
                                /** Chia sẻ cho cả đội. */
                                boolean shared,
                                /** Của chính người xem (sửa/xoá được); false = của đồng nghiệp chia sẻ. */
                                boolean owned,
                                LocalDateTime updatedAt) {}

    /** Hình dạng bộ lọc lưu được — khớp các ô lọc trên màn danh sách khách. Mọi trường tuỳ chọn. */
    public record SavedFilter(String q, CrmStage stage, CrmSource source, String province, String tag,
                              Boolean mine, Boolean unassigned, Boolean silent) {

        /** {@code silent: true} của bộ lọc đã lưu đời cũ nghĩa là "im lặng {@value ContactFilter#LEGACY_SILENT_DAYS} ngày". */
        public ContactFilter toContactFilter() {
            return new ContactFilter(q, stage, source, null, mine, unassigned, province, null,
                    Boolean.TRUE.equals(silent) ? ContactFilter.LEGACY_SILENT_DAYS : null, tag);
        }
    }

    // ───────── siêu dữ liệu cho web ─────────

    /** Một giai đoạn của phễu: cơ hội chốt (%) và số ngày ở lại tối đa trước khi bị coi là nguội (null nếu đã đóng). */
    public record StageInfo(CrmStage stage, int probability, Integer rottingDays, boolean closed) {}

    public record CrmLimits(int maxCampaignRecipients, int revealPerDay, int bulkMaxContacts, int pageSizeMax) {}

    /**
     * Cấu hình CRM cho web. {@code zone}: múi giờ nghiệp vụ (ngày "hôm nay" của web phải cùng múi giờ với backend).
     * {@code features}: cờ bật từng tính năng; web chỉ hiện menu/nút của tính năng mà backend đã sẵn sàng, nên deploy
     * lệch nhau giữa web và backend không làm vỡ màn hình.
     */
    public record CrmConfigView(String zone, List<StageInfo> stages, List<String> lostReasons, List<String> callOutcomes,
                                int undoSeconds, CrmLimits limits, Map<String, Boolean> features,
                                String defaultCountry, List<CrmScopeResponses.MarketView> markets,
                                Map<String, List<String>> regions, List<String> gdprCountries) {}

    /** Người đang đăng nhập và những việc họ được làm trong CRM, để web ẩn nút thay vì để người dùng bấm rồi nhận 403. */
    public record CrmMeView(Integer id, String fullName, List<String> roles, boolean canViewTeam, boolean canReveal,
                            boolean canExport, boolean canResume, boolean canGrantConsent, boolean canOwn,
                            CrmScopeResponses.CrmScopeView scope,
                            /** Múi giờ IANA của người xem, cùng nguồn với kỳ báo cáo ({@code period.zone}). */
                            String viewerZone) {}

    /** Một người trong danh bạ CRM (để chọn người phụ trách, người nhận việc). {@code canOwn}: được giao khách/việc. */
    public record CrmUserView(Integer id, String fullName, List<String> roles, boolean canOwn) {}
}
