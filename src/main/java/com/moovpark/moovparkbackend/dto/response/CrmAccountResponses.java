package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactSummary;
import com.moovpark.moovparkbackend.models.enums.CrmStage;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Phản hồi Account / Deal (Phase B). */
public final class CrmAccountResponses {

    private CrmAccountResponses() {
    }

    public record DealView(
            Integer id, Integer accountId, Integer primaryContactId, Integer ownerUserId, String country,
            CrmStage stage, BigDecimal value, String currency, LocalDate expectedCloseOn,
            String lostReasonCode, String lostNote, LocalDateTime stageEnteredAt, LocalDateTime closedAt,
            LocalDateTime createdAt) {}

    public record DealStageEventView(CrmStage fromStage, CrmStage toStage, Integer actorUserId, LocalDateTime createdAt) {}

    public record DealDetail(DealView deal, List<DealStageEventView> history) {}

    /** Hoá đơn MoovOS: chỉ số liệu, không có email, địa chỉ hay mã giao dịch của người trả. */
    public record InvoiceBrief(String orderId, String planName, BigDecimal totalAmount, String currency,
                               String paymentStatus, LocalDateTime paymentDate) {}

    /** MoovOS qua {@code partner_id}; null khi trung tâm chưa dùng nền tảng. */
    public record MoovOsBlock(Integer partnerId, String partnerName, String planName, LocalDateTime subscriptionExpiry,
                              List<InvoiceBrief> recentInvoices, UsageBrief usage) {}

    /** Mức sử dụng tính sẵn hằng đêm; null cho tới lần tính đầu tiên. {@code lastActivityAt} là request gần nhất, không phải đăng nhập. */
    public record UsageBrief(int activeStudents, int openClasses, LocalDateTime lastActivityAt, LocalDateTime computedAt) {}

    public record InquiryBrief(Integer inquiryId, String status, LocalDateTime createdAt) {}

    /** Talent: yêu cầu tuyển dụng của các người liên hệ trong trung tâm, và số placement đang chạy qua partner. */
    public record TalentBlock(List<InquiryBrief> inquiries, long activePlacements) {}

    /** Một gợi ý up-sell / cross-sell tính từ dữ liệu MoovOS + quota. Mã để web dịch, không trả chữ tiếng Việt. */
    public record SuggestedAction(
            String code, String kind, int priority,
            /** Gói đang dùng, nếu biết. */
            String planName,
            /** Tài nguyên gần trần: STUDENT, TEACHER, CLASS, STAFF; null với gợi ý khác. */
            String resource,
            Integer used, Integer limit, Integer percent,
            /** Số ngày còn lại tới hạn gói/trial; âm = đã quá hạn. */
            Long daysLeft,
            /** Tên PlanFeature còn thiếu (RECRUITMENT, ADVANCED_REPORTS...); null với gợi ý khác. */
            String feature) {}

    public record AccountDetail(
            Integer id, String name, String country, String subdivisionCode, Integer partnerId, Integer ownerUserId,
            LocalDateTime createdAt, List<ContactSummary> contacts, List<DealView> deals,
            MoovOsBlock moovos, TalentBlock talent, List<SuggestedAction> suggestions) {}

    /**
     * Kết quả backfill. {@code dryRun} = true thì chưa ghi gì, các số là số SẼ tạo; plan yêu cầu in số liệu này trước khi
     * chạy thật.
     */
    public record BackfillResult(boolean dryRun, long contactsWithoutAccount, long accountsFromPartners,
                                 long accountsFromNames, long accountsSingleContact, long dealsToCreate) {}
}
