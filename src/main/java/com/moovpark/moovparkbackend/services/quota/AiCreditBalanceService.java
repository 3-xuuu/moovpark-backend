package com.moovpark.moovparkbackend.services.quota;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.dto.response.AiCreditResponses.CreditBalance;
import com.moovpark.moovparkbackend.dto.response.AiCreditResponses.PartnerSlice;
import com.moovpark.moovparkbackend.dto.response.AiCreditResponses.PurposeSlice;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.utils.TimeZoneResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Ghép hai nửa của ví credit: hạn mức ĐƯỢC CẤP (backend) + số ĐÃ TIÊU (ai-service).
 *
 * <p>Không nửa nào tự trả lời được "còn bao nhiêu". Backend không biết đã tiêu bao
 * nhiêu (sổ nằm ở DB của ai-service); ai-service không biết được cấp bao nhiêu
 * (plan_limits + ai_addon_subscriptions ở đây). Để một bên tự đoán nửa còn lại là
 * tạo ra nguồn sự thật thứ hai — và nó sẽ lệch với hoá đơn mà không ai biết lệch từ
 * lúc nào.</p>
 *
 * <h3>ai-service chết thì vẫn trả số, kèm cờ {@code stale}</h3>
 * Ném lỗi ở đây sẽ làm hỏng cả màn quản trị AI chỉ vì không lấy được một con số phụ.
 * Nhưng trả 0 lặng lẽ thì thanh tiến trình vẽ ra 0% — trông y hệt "còn nguyên hạn
 * mức", tức là nói dối theo đúng hướng nguy hiểm. Nên trả kèm cờ để FE nói rõ là
 * chưa lấy được.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AiCreditBalanceService {

    private final PartnerRepository partnerRepository;
    private final AiCreditEntitlementResolver entitlement;
    private final AiServiceClient aiServiceClient;
    private final com.moovpark.moovparkbackend.repositories.AiCreditTopUpGrantRepository topUpGrants;

    @Transactional(readOnly = true)
    public CreditBalance forRoot(Integer rootId) {
        Partner root = partnerRepository.findById(rootId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy trung tâm " + rootId));

        int granted = entitlement.monthlyCreditsFor(root);
        boolean unlimited = granted == AiCreditEntitlementResolver.UNLIMITED;
        LocalDate today = LocalDate.now(TimeZoneResolver.fromCountry(root.getCountry()));
        String monthStart = entitlement.creditPeriodStartFor(root, today).toString();

        int spent = 0;
        int held = 0;
        int kbChunksUsed = 0;
        List<PurposeSlice> byPurpose = List.of();
        List<PartnerSlice> byPartner = List.of();
        boolean stale = false;

        try {
            JsonNode j = aiServiceClient.credits(rootId, monthStart);
            spent = j.path("spent").asInt(0);
            held = j.path("held").asInt(0);
            kbChunksUsed = j.path("kbChunksUsed").asInt(0);
            monthStart = j.path("monthStart").asText(monthStart);
            byPurpose = readPurposes(j);
            byPartner = readPartners(j);
        } catch (Exception e) {
            // Không ném: mất một con số phụ không được làm sập cả màn quản trị AI.
            log.warn("Không lấy được credit đã tiêu của root {} từ ai-service: {}", rootId, e.getMessage());
            stale = true;
        }

        int used = spent + held;
        Integer remaining = unlimited ? null : Math.max(0, granted - used);
        // granted = 0 (AI tắt) thì % vô nghĩa — chia cho 0, và cũng không có gì để cảnh báo.
        Integer percentUsed = (unlimited || granted <= 0) ? null : (int) Math.min(100, Math.round(used * 100.0 / granted));
        int topUpRemaining = Math.toIntExact(topUpGrants.availableCredits(rootId, java.time.LocalDateTime.now()));
        Integer totalRemaining = unlimited ? null : remaining + topUpRemaining;

        return new CreditBalance(
                rootId, monthStart, granted, spent, held, used,
                remaining, percentUsed, unlimited,
                entitlement.aiEnabledFor(root), kbChunksUsed,
                byPurpose, byPartner, stale, topUpRemaining, totalRemaining);
    }

    private List<PurposeSlice> readPurposes(JsonNode j) {
        JsonNode arr = j.path("byPurpose");
        if (!arr.isArray()) return List.of();
        List<PurposeSlice> out = new ArrayList<>(arr.size());
        arr.forEach(n -> out.add(new PurposeSlice(
                n.path("purpose").asText(""),
                n.path("credits").asInt(0),
                n.path("costUsd").asDouble(0))));
        return out;
    }

    private List<PartnerSlice> readPartners(JsonNode j) {
        JsonNode arr = j.path("byPartner");
        if (!arr.isArray()) return List.of();
        List<PartnerSlice> out = new ArrayList<>(arr.size());
        arr.forEach(n -> out.add(new PartnerSlice(
                n.path("partnerId").isNumber() ? n.path("partnerId").asInt() : null,
                n.path("credits").asInt(0))));
        return out;
    }
}
