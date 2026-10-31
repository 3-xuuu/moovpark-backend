package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmResponses.DeliverabilityHealth;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Cầu dao: dừng gửi CHIẾN DỊCH khi tỷ lệ bounce hoặc khiếu nại spam gần chạm ngưỡng Resend cho phép.
 *
 * <p>WHY cần: chính sách sử dụng của Resend ghi tỷ lệ khiếu nại phải dưới 0,08% và bounce dưới 4%, vượt thì "tài khoản có
 * thể bị khoá không báo trước". Tài khoản Resend này cũng gửi mã đăng nhập Talent và thông báo của app — một chiến dịch
 * xấu có thể làm mất luôn đường đăng nhập. Ngưỡng của ta đặt thấp hơn ngưỡng của họ để còn dư địa phản ứng.</p>
 *
 * <p>Chỉ chiến dịch bị dừng; thư 1-1 và thư hệ thống không bị ảnh hưởng. Tự mở lại khi tỷ lệ tụt xuống dưới ngưỡng
 * (cửa sổ trượt 7 ngày). Chưa đủ mẫu ({@code min-sample}) thì không đánh giá, vì vài thư đầu tỷ lệ nhảy rất mạnh.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmDeliverabilityGuard {

    private static final int WINDOW_DAYS = 7;
    /** Thư đã rời hệ thống ta: mẫu số của tỷ lệ bounce/khiếu nại, và cũng là thứ {@code CrmCampaignThrottle} đếm. */
    static final List<CrmMessageStatus> SENT_FAMILY = List.of(
            CrmMessageStatus.SENT, CrmMessageStatus.DELIVERED, CrmMessageStatus.BOUNCED, CrmMessageStatus.COMPLAINED);

    private final CrmMessageRepository messageRepository;

    @Value("${app.crm.mail.guard.enabled:true}")
    private boolean enabled;

    @Value("${app.crm.mail.guard.bounce-rate-max:0.03}")
    private double bounceRateMax;

    @Value("${app.crm.mail.guard.complaint-rate-max:0.0005}")
    private double complaintRateMax;

    @Value("${app.crm.mail.guard.min-sample:50}")
    private int minSample;

    public DeliverabilityHealth health() {
        LocalDateTime since = LocalDateTime.now().minusDays(WINDOW_DAYS);
        long sent = messageRepository.countCampaignMailSince(since, SENT_FAMILY);
        long bounced = messageRepository.countCampaignMailSince(since, List.of(CrmMessageStatus.BOUNCED));
        long complained = messageRepository.countCampaignMailSince(since, List.of(CrmMessageStatus.COMPLAINED));
        double bounceRate = sent == 0 ? 0 : (double) bounced / sent;
        double complaintRate = sent == 0 ? 0 : (double) complained / sent;

        boolean enoughSample = sent >= minSample;
        boolean bounceTooHigh = enoughSample && bounceRate > bounceRateMax;
        boolean complaintTooHigh = enoughSample && complaintRate > complaintRateMax;
        boolean paused = enabled && (bounceTooHigh || complaintTooHigh);

        String reason = !paused ? null : complaintTooHigh && bounceTooHigh ? "BOUNCE_AND_COMPLAINT"
                : complaintTooHigh ? "COMPLAINT_RATE" : "BOUNCE_RATE";
        return new DeliverabilityHealth(sent, bounced, complained, bounceRate, complaintRate,
                bounceRateMax, complaintRateMax, paused, reason);
    }

    /** Có được gửi thư chiến dịch lúc này không. */
    public boolean campaignSendingAllowed() {
        return !health().paused();
    }
}
