package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.CrmNoteType;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmConsent;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/** Request DTO của CRM email nội bộ (/api/admin/crm/**). */
public final class CrmRequests {

    /** Số khách tối đa mỗi lần thao tác hàng loạt: bằng cỡ trang lớn nhất của danh sách. */
    public static final int BULK_MAX_IDS = 100;

    private CrmRequests() {}

    public record CreateContact(
            @NotBlank @Email @Size(max = 254) String email,
            @Size(max = 255) String centerName,
            @Size(max = 255) String contactName,
            @Size(max = 40) String phone,
            @Size(max = 120) String province,
            @Size(max = 10) String country,
            /** Nguồn/đồng ý nhận thư — bắt buộc để truy vết theo NĐ 13/2023. */
            @NotBlank @Size(max = 500) String consentNote) {}

    /**
     * Đổi trạng thái đồng ý nhận thư marketing. GRANTED cần căn cứ ({@code basis}, từ 10 ký tự: khách đồng ý ở đâu,
     * khi nào, bằng cách nào) và chỉ marketing/admin được ghi nhận.
     */
    public record ChangeConsent(@NotNull CrmConsent status, @Size(max = 500) String basis) {}

    public record SetTags(@NotNull Set<@NotBlank @Size(max = 60) String> tags) {}

    /**
     * Thêm và/hoặc gỡ tag cho nhiều khách đã chọn. Tối đa 100 khách mỗi lần, bằng cỡ trang lớn nhất của danh sách:
     * người dùng chỉ đổi được những khách họ đang nhìn thấy trên một trang.
     */
    public record BulkTags(
            @NotEmpty @Size(max = BULK_MAX_IDS) List<@NotNull Integer> contactIds,
            Set<@NotBlank @Size(max = 60) String> add,
            Set<@NotBlank @Size(max = 60) String> remove) {}

    /** Lý do mở lại gửi chiến dịch; ghi vào nhật ký. */
    public record ResumeSending(@NotBlank @Size(min = 10, max = 500) String reason) {}

    public record ChangeStage(
            @NotNull CrmStage stage,
            /** Bắt buộc khi stage = LOST. */
            @Size(max = 500) String lostReason,
            /**
             * Tuỳ chọn. Giai đoạn client đang thấy: nếu khách đã ở giai đoạn khác (người khác vừa kéo thẻ) thì trả 409
             * CRM_CONFLICT thay vì ghi đè lặng lẽ. Vắng = không kiểm tra.
             */
            CrmStage expectedStage) {

        public ChangeStage(CrmStage stage, String lostReason) {
            this(stage, lostReason, null);
        }
    }

    /**
     * ownerUserId null = bỏ gán. {@code expectedOwnerUserId} / {@code expectUnassigned} (tuỳ chọn, chọn một) là người
     * phụ trách client đang thấy; khác với hiện tại thì trả 409 CRM_CONFLICT. Cần cờ riêng cho "đang chưa gán" vì JSON
     * không phân biệt được null với vắng mặt trong record.
     */
    public record AssignOwner(Integer ownerUserId, Integer expectedOwnerUserId, Boolean expectUnassigned) {

        public AssignOwner(Integer ownerUserId) {
            this(ownerUserId, null, null);
        }
    }

    public record AddNote(
            @NotNull CrmNoteType type,
            @NotBlank @Size(max = 5000) String content,
            /** Null = bây giờ. Không được ở tương lai. */
            LocalDateTime occurredAt,
            /** Hẹn liên hệ lại; null = giữ nguyên. */
            LocalDateTime nextFollowUpAt,
            /** Kết quả cuộc gọi/Zalo (ví dụ ANSWERED, NO_ANSWER, WRONG_NUMBER); null với ghi chú thường. */
            @Size(max = 30) String outcome,
            @Min(0) @Max(86_400) Integer durationSeconds,
            /** Khoá chống ghi hai lần (bấm đúp, mạng chập); duy nhất theo người viết. */
            @Size(max = 64) String clientRequestId) {

        public AddNote(CrmNoteType type, String content, LocalDateTime occurredAt, LocalDateTime nextFollowUpAt) {
            this(type, content, occurredAt, nextFollowUpAt, null, null, null);
        }
    }

    public record CreateTask(
            @NotBlank @Size(max = 255) String title,
            @NotNull LocalDateTime dueAt,
            /** Null = chính người tạo. */
            Integer assigneeUserId) {}

    /**
     * Gửi thư 1-1. Hoặc chọn {@code templateId}, hoặc tự soạn {@code subject} + {@code bodyMarkdown}.
     */
    public record SendMessage(
            Integer templateId,
            @Size(max = 255) String subject,
            @Size(max = 20000) String bodyMarkdown,
            /** Khoá chống gửi hai lần (bấm đúp, mạng chập); duy nhất theo người gửi. */
            @Size(max = 64) String clientRequestId,
            /** Hẹn giờ gửi, từ 1 phút đến 30 ngày sau; null = gửi sau cửa sổ Hoàn tác. */
            LocalDateTime scheduledAt,
            /** Thư đến mà thư này trả lời: để thư đi vào đúng luồng (In-Reply-To, References, "Re:"). */
            Integer replyToMessageId) {

        public SendMessage(Integer templateId, String subject, String bodyMarkdown) {
            this(templateId, subject, bodyMarkdown, null, null, null);
        }
    }

    public record SaveTemplate(
            @NotBlank @Size(max = 120) String name,
            @NotNull CrmTemplateKind kind,
            @NotBlank @Size(max = 255) String subject,
            @NotBlank @Size(max = 20000) String bodyMarkdown,
            /** Null = khung mặc định theo loại mẫu (chiến dịch là bản tin, 1-1 là thư tay). */
            com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout layout,
            @Size(max = 10) String locale,
            @Size(max = 60) String groupKey,
            @Size(max = 160) String preheader,
            @Size(max = 500) String heroImageUrl,
            @Size(max = 200) String heroAlt,
            @Size(max = 80) String ctaLabel,
            @Size(max = 500) String ctaUrl,
            /** Revision client đang thấy; null = client cũ, không kiểm tra xung đột. */
            @Min(0) Integer expectedRevision,
            /** Khối của khung BLOCKS (chỉ mẫu chiến dịch); null với khung khác. Được kiểm bởi {@code CrmBlocks.validate}. */
            java.util.List<com.moovpark.moovparkbackend.services.crm.CrmBlocks.Block> blocks) {

        /** Dạng 13 tham số có trước khối; giữ để code/test cũ không phải sửa. */
        public SaveTemplate(String name, CrmTemplateKind kind, String subject, String bodyMarkdown,
                            com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout layout, String locale,
                            String groupKey, String preheader, String heroImageUrl, String heroAlt,
                            String ctaLabel, String ctaUrl, Integer expectedRevision) {
            this(name, kind, subject, bodyMarkdown, layout, locale, groupKey, preheader, heroImageUrl, heroAlt,
                    ctaLabel, ctaUrl, expectedRevision, null);
        }

        /** Dạng 12 tham số có trước revision; giữ để code/test cũ không phải sửa. */
        public SaveTemplate(String name, CrmTemplateKind kind, String subject, String bodyMarkdown,
                            com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout layout, String locale,
                            String groupKey, String preheader, String heroImageUrl, String heroAlt,
                            String ctaLabel, String ctaUrl) {
            this(name, kind, subject, bodyMarkdown, layout, locale, groupKey, preheader, heroImageUrl, heroAlt,
                    ctaLabel, ctaUrl, null, null);
        }

        /** Dạng 4 tham số có trước khi mẫu thư có khung thương hiệu: các trường khung để trống. */
        public SaveTemplate(String name, CrmTemplateKind kind, String subject, String bodyMarkdown) {
            this(name, kind, subject, bodyMarkdown, null, null, null, null, null, null, null, null);
        }
    }

    public record PreviewTemplate(
            @NotBlank @Size(max = 255) String subject,
            @NotBlank @Size(max = 20000) String bodyMarkdown,
            /** Khách dùng để điền biến xem trước; null = dữ liệu mẫu. */
            Integer contactId,
            // Các trường khung (tuỳ chọn): xem trước mẫu đang soạn đúng như khi lưu rồi gửi.
            com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout layout,
            @Size(max = 10) String locale,
            @Size(max = 160) String preheader,
            @Size(max = 500) String heroImageUrl,
            @Size(max = 200) String heroAlt,
            @Size(max = 80) String ctaLabel,
            @Size(max = 500) String ctaUrl,
            /**
             * Loại mẫu đang soạn. Chỉ CAMPAIGN có chân thư huỷ đăng ký; thư 1-1 gửi đi không có, nên xem trước 1-1 cũng không
             * được hiện. Null (client cũ) = CAMPAIGN, đúng hành vi trước đây.
             */
            CrmTemplateKind kind,
            /** Khối đang soạn khi {@code layout == BLOCKS}; xem trước dựng từ đây chứ không từ {@code bodyMarkdown}. */
            java.util.List<com.moovpark.moovparkbackend.services.crm.CrmBlocks.Block> blocks) {

        public PreviewTemplate(String subject, String bodyMarkdown, Integer contactId,
                               com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout layout, String locale,
                               String preheader, String heroImageUrl, String heroAlt, String ctaLabel, String ctaUrl,
                               CrmTemplateKind kind) {
            this(subject, bodyMarkdown, contactId, layout, locale, preheader, heroImageUrl, heroAlt, ctaLabel, ctaUrl, kind, null);
        }

        public PreviewTemplate(String subject, String bodyMarkdown, Integer contactId,
                               com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout layout, String locale,
                               String preheader, String heroImageUrl, String heroAlt, String ctaLabel, String ctaUrl) {
            this(subject, bodyMarkdown, contactId, layout, locale, preheader, heroImageUrl, heroAlt, ctaLabel, ctaUrl, null, null);
        }

        public PreviewTemplate(String subject, String bodyMarkdown, Integer contactId) {
            this(subject, bodyMarkdown, contactId, null, null, null, null, null, null, null, null, null);
        }
    }

    /**
     * Bộ lọc khách DUY NHẤT của CRM: danh sách, bộ lọc đã lưu, người nhận chiến dịch và các thao tác hàng loạt đều dựng
     * điều kiện từ {@code CrmContactSpecs#fromFilter}, nên cùng một bộ lọc luôn ra cùng một tập khách ở mọi nơi. Mọi
     * trường tuỳ chọn; để trống hết = mọi khách.
     *
     * @param mine        chỉ khách của người đang gọi (đường tắt của {@code ownerId}, thắng {@code ownerId} nếu có cả hai)
     * @param silentDays  chưa có hoạt động trong chừng này ngày (≥ 0)
     * @param minScore    điểm tối thiểu (≥ 0)
     * @param createdWithinDays chỉ khách tạo trong chừng này ngày gần đây (≥ 0); tab "Mới" của danh sách dùng
     */
    public record ContactFilter(
            @Size(max = 100) String q,
            CrmStage stage,
            CrmSource source,
            Integer ownerId,
            Boolean mine,
            Boolean unassigned,
            @Size(max = 120) String province,
            Integer minScore,
            Integer silentDays,
            @Size(max = 60) String tag,
            Integer createdWithinDays,
            /** Chỉ khách ở các nước này (ISO-2); null/rỗng = mọi nước. Web đổi "khu vực" thành danh sách nước trước khi gọi. */
            java.util.Set<String> countries,
            /** Phase C: NONE / RUNNING / MET / BREACHED; null = mọi trạng thái. */
            @Size(max = 12) String sla,
            /**
             * Phase 7a: true = khách đang có lượt ACTIVE/PAUSED; false = không có lượt mở; null = bỏ lọc.
             * Thắng {@link #sequenceId} khi cả hai có mặt. Đây là chip "Trong chuỗi" của danh sách khách.
             */
            Boolean inSequence,
            /** Chỉ khách có lượt ACTIVE/PAUSED trong đúng chuỗi này; null = mọi chuỗi. */
            Integer sequenceId) {

        /** Dạng 13 tham số trước khi thêm bộ lọc chuỗi; giữ cho caller cũ. */
        public ContactFilter(String q, CrmStage stage, CrmSource source, Integer ownerId, Boolean mine,
                             Boolean unassigned, String province, Integer minScore, Integer silentDays, String tag,
                             Integer createdWithinDays, java.util.Set<String> countries, String sla) {
            this(q, stage, source, ownerId, mine, unassigned, province, minScore, silentDays, tag, createdWithinDays,
                    countries, sla, null, null);
        }

        /**
         * Dạng 12 tham số có trước khi thêm {@code sla}. Giữ lại để bộ lọc đã lưu, chiến dịch và test cũ không phải sửa
         * từng chỗ gọi; thiếu nghĩa là không lọc theo SLA.
         */
        public ContactFilter(String q, CrmStage stage, CrmSource source, Integer ownerId, Boolean mine,
                             Boolean unassigned, String province, Integer minScore, Integer silentDays, String tag,
                             Integer createdWithinDays, java.util.Set<String> countries) {
            this(q, stage, source, ownerId, mine, unassigned, province, minScore, silentDays, tag, createdWithinDays,
                    countries, null);
        }

        /**
         * Dạng 11 tham số có trước khi thêm {@code countries}. Giữ lại để bộ lọc đã lưu, chiến dịch và test cũ không phải
         * sửa từng chỗ gọi; thiếu nghĩa là không lọc theo nước.
         */
        public ContactFilter(String q, CrmStage stage, CrmSource source, Integer ownerId, Boolean mine,
                             Boolean unassigned, String province, Integer minScore, Integer silentDays, String tag,
                             Integer createdWithinDays) {
            this(q, stage, source, ownerId, mine, unassigned, province, minScore, silentDays, tag, createdWithinDays, null);
        }

        /**
         * Dạng 10 tham số có trước khi thêm {@code createdWithinDays}. Giữ lại để bộ lọc đã lưu, chiến dịch và test cũ
         * không phải sửa từng chỗ gọi; thiếu ngày tạo nghĩa là không lọc theo ngày tạo.
         */
        public ContactFilter(String q, CrmStage stage, CrmSource source, Integer ownerId, Boolean mine,
                             Boolean unassigned, String province, Integer minScore, Integer silentDays, String tag) {
            this(q, stage, source, ownerId, mine, unassigned, province, minScore, silentDays, tag, null, null);
        }

        /** Số ngày mà cờ "im lặng" của bộ lọc đã lưu đời cũ (chỉ có true/false) từng có nghĩa. */
        public static final int LEGACY_SILENT_DAYS = 7;
    }

    /** Bộ lọc người nhận chiến dịch. Mọi trường tuỳ chọn; để trống hết = mọi khách đủ điều kiện nhận. */
    public record CampaignFilter(
            CrmStage stage,
            CrmSource source,
            @Size(max = 120) String province,
            Integer minScore,
            Integer silentDays,
            @Size(max = 60) String tag,
            @Size(max = 100) String q) {

        public ContactFilter toContactFilter() {
            return new ContactFilter(q, stage, source, null, null, null, province, minScore, silentDays, tag);
        }
    }

    public record PreviewCampaign(
            @NotNull Integer templateId,
            @NotNull @Valid CampaignFilter filter) {}

    /**
     * {@code expectedCount} là số người nhận mà người dùng đã thấy ở bước xem trước. Lệch với số thật lúc tạo
     * (danh sách đổi giữa chừng, hoặc bấm từ trang cũ) thì từ chối thay vì âm thầm gửi cho nhóm khác.
     */
    public record CreateCampaign(
            @NotBlank @Size(max = 160) String name,
            @NotNull Integer templateId,
            @NotNull @Valid CampaignFilter filter,
            @NotNull Integer expectedCount) {}

    // ───────────────────────── Phase 5: chiến dịch v2 ─────────────────────────

    /**
     * Lưu nháp chiến dịch. Người nhận lấy từ {@code filter} HOẶC {@code audienceSavedViewId} (đúng một nguồn);
     * {@code country} là thị trường duy nhất của chiến dịch. Nháp KHÔNG tạo thư và KHÔNG gửi.
     */
    public record SaveCampaignDraft(
            @NotBlank @Size(max = 160) String name,
            @NotNull Integer templateId,
            @Valid CampaignFilter filter,
            Integer audienceSavedViewId,
            @NotBlank @Size(max = 10) String country,
            @Min(0) Integer expectedCount,
            @Size(max = 64) String clientRequestId) {}

    /** Sửa nháp: thay toàn bộ nội dung như {@link SaveCampaignDraft}, không nhận khoá tạo lặp. */
    public record UpdateCampaignDraft(
            @NotBlank @Size(max = 160) String name,
            @NotNull Integer templateId,
            @Valid CampaignFilter filter,
            Integer audienceSavedViewId,
            @NotBlank @Size(max = 10) String country,
            @Min(0) Integer expectedCount) {}

    /**
     * Hẹn giờ gửi theo giờ của thị trường chiến dịch. {@code expectedCount} (tuỳ chọn) là con số người dùng vừa xác
     * nhận; lệch với thực tế thì từ chối và bỏ lịch. {@code scheduleRequestId} chống đặt lịch hai lần.
     */
    public record ScheduleCampaign(
            @NotNull LocalDateTime scheduledAt,
            @NotNull @Min(0) Integer expectedCount,
            @Size(max = 64) String scheduleRequestId) {}

    /** Gửi thử tới email của người bấm; {@code contactId} (tuỳ chọn) để cá nhân hoá như khách thật. */
    public record TestCampaign(Integer contactId) {}

    /**
     * Gửi thử một mẫu đã lưu; {@code contactId} null = dữ liệu mẫu/biến rỗng. {@code toEmail} (tuỳ chọn, UAT 10.4.1):
     * một địa chỉ nhận thư thử; trống = email của người bấm.
     */
    public record TestTemplate(Integer contactId, @Size(max = 254) String toEmail) {
        public TestTemplate(Integer contactId) {
            this(contactId, null);
        }
    }
}
