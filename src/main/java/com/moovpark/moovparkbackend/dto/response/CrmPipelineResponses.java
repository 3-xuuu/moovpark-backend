package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.CrmStage;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Phản hồi phễu deal (Phase 4). */
public final class CrmPipelineResponses {

    private CrmPipelineResponses() {
    }

    /** Tiền theo MỘT loại tiền; không bao giờ cộng VND với USD. {@code weighted} = tổng giá trị × xác suất của giai đoạn. */
    public record CurrencyTotal(String currency, BigDecimal total, BigDecimal weighted) {}

    public record StageSummary(CrmStage stage, int probability, Integer rottingDays, long deals, List<CurrencyTotal> totals,
                               long rotting, long noNextStep) {}

    public record PipelineSummary(List<StageSummary> stages) {}

    /**
     * Một dòng của bảng deal. {@code nextStepAt}: việc mở sớm nhất hoặc hẹn liên hệ lại, cái nào sớm hơn; null = chưa có bước tiếp
     * theo ({@code noNextStep}). {@code rotting}: deal mở đã ở giai đoạn quá số ngày của giai đoạn đó mà khách chính không có
     * hoạt động nào.
     */
    public record DealRow(Integer dealId, Integer accountId, String accountName, Integer primaryContactId, String contactName,
                          Integer ownerUserId, String country, CrmStage stage, BigDecimal value, String currency,
                          LocalDate expectedCloseOn, LocalDateTime stageEnteredAt, long daysInStage,
                          LocalDateTime lastActivityAt, LocalDateTime nextStepAt, boolean noNextStep, boolean rotting,
                          /** Phase C: SLA phản hồi của khách chính. */
                          String slaStatus, LocalDateTime slaDueAt) {}
}
