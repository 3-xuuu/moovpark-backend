package com.moovpark.moovparkbackend.dto.response;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class WinbackResponses {
    private WinbackResponses() {}

    public record Candidate(Integer parentId, String parentName, Integer studentId, String studentName, LocalDate lastEndedOn) {}

    /**
     * Xem trước người nhận. {@code reachable} = phụ huynh nhận được tin (đồng ý nhận tin, có tài khoản app, chưa nhận chiến dịch
     * nào trong 30 ngày); các số còn lại là cựu học viên trong điều kiện mà KHÔNG gửi được và vì sao.
     */
    public record Preview(int reachable, int withoutConsent, int withoutApp, int recentlyContacted, List<Candidate> sample) {}

    public record CampaignDto(Integer id, String name, String status, JsonNode audience, JsonNode messages, int recipientCount,
                              long returnedCount, LocalDateTime createdAt, LocalDateTime sentAt) {}

    public record SendResult(CampaignDto campaign, int sent) {}

    public record ConsentDto(boolean consent, LocalDateTime at, String source) {}
}
