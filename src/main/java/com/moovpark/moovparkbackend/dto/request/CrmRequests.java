package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.CrmNoteType;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.Set;

/** Request DTO của CRM email nội bộ (/api/admin/crm/**). */
public final class CrmRequests {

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

    public record UpdateContact(
            @Size(max = 255) String centerName,
            @Size(max = 255) String contactName,
            @Size(max = 40) String phone,
            @Size(max = 120) String province,
            @Size(max = 10) String country) {}

    public record SetTags(@NotNull Set<@NotBlank @Size(max = 60) String> tags) {}

    public record ChangeStage(
            @NotNull CrmStage stage,
            /** Bắt buộc khi stage = LOST. */
            @Size(max = 500) String lostReason) {}

    /** ownerUserId null = bỏ gán. */
    public record AssignOwner(Integer ownerUserId) {}

    public record AddNote(
            @NotNull CrmNoteType type,
            @NotBlank @Size(max = 5000) String content,
            /** Null = bây giờ. Không được ở tương lai. */
            LocalDateTime occurredAt,
            /** Hẹn liên hệ lại; null = giữ nguyên. */
            LocalDateTime nextFollowUpAt) {}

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
            @Size(max = 20000) String bodyMarkdown) {}

    public record SaveTemplate(
            @NotBlank @Size(max = 120) String name,
            @NotNull CrmTemplateKind kind,
            @NotBlank @Size(max = 255) String subject,
            @NotBlank @Size(max = 20000) String bodyMarkdown) {}

    public record PreviewTemplate(
            @NotBlank @Size(max = 255) String subject,
            @NotBlank @Size(max = 20000) String bodyMarkdown,
            /** Khách dùng để điền biến xem trước; null = dữ liệu mẫu. */
            Integer contactId) {}

    /** Bộ lọc người nhận chiến dịch. Mọi trường tuỳ chọn; để trống hết = mọi khách đủ điều kiện nhận. */
    public record CampaignFilter(
            CrmStage stage,
            CrmSource source,
            @Size(max = 120) String province,
            Integer minScore,
            Integer silentDays,
            @Size(max = 60) String tag,
            @Size(max = 100) String q) {}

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
}
