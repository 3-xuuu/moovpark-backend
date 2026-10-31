package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmResponses.DeliverabilityHealth;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Cầu dao: dừng gửi CHIẾN DỊCH khi tỷ lệ bounce hoặc khiếu nại spam gần chạm ngưỡng Resend cho phép.
 *
 * <p>WHY cần: chính sách sử dụng của Resend ghi tỷ lệ khiếu nại phải dưới 0,08% và bounce dưới 4%, vượt thì "tài khoản có
 * thể bị khoá không báo trước". Tài khoản Resend này cũng gửi mã đăng nhập Talent và thông báo của app: một chiến dịch
 * xấu có thể làm mất luôn đường đăng nhập. Ngưỡng của ta đặt thấp hơn ngưỡng của họ để còn dư địa phản ứng.</p>
 *
 * <p>Cách tính (đo giống cách Resend đo, nên mẫu số là MỌI thư ta gửi, không riêng chiến dịch):</p>
 * <ul>
 *   <li>cửa sổ trượt 7 ngày, gồm cả thư 1-1;</li>
 *   <li>chỉ bounce VĨNH VIỄN (địa chỉ không tồn tại) tính vào tử số: hộp thư đầy hay lỗi tạm không làm hỏng uy tín domain;</li>
 *   <li>ba mức: OK, WARN (đã quá {@code warn-ratio} của ngưỡng, chỉ cảnh báo), PAUSED (vượt ngưỡng, giữ chiến dịch);</li>
 *   <li>chưa đủ mẫu ({@code min-sample}) thì không đánh giá, vì vài thư đầu tỷ lệ nhảy rất mạnh.</li>
 * </ul>
 *
 * <p>Chỉ chiến dịch bị dừng; thư 1-1 và thư hệ thống không bị ảnh hưởng. Tự mở lại khi tỷ lệ tụt dưới ngưỡng, hoặc khi
 * admin bấm mở lại ({@link #resume}): lúc đó cửa sổ tính lại từ mốc mở lại, nên cầu dao chỉ đóng lại nếu có đủ mẫu xấu
 * MỚI. Kết quả được nhớ {@code cache-ms} (mặc định 60 giây) vì outbox hỏi mỗi vài giây.</p>
 */
@Service
public class CrmDeliverabilityGuard {

    /** Thư đã rời hệ thống ta: mẫu số của tỷ lệ bounce/khiếu nại, và cũng là thứ {@code CrmCampaignThrottle} đếm. */
    static final List<CrmMessageStatus> SENT_FAMILY = List.of(
            CrmMessageStatus.SENT, CrmMessageStatus.DELIVERED, CrmMessageStatus.BOUNCED, CrmMessageStatus.COMPLAINED);

    static final int WINDOW_DAYS = 7;
    static final int MIN_REASON_LENGTH = 10;

    public static final String LEVEL_OK = "OK";
    public static final String LEVEL_WARN = "WARN";
    public static final String LEVEL_PAUSED = "PAUSED";

    private record Cached(long expiresAtNanos, DeliverabilityHealth health) {}

    private final CrmMessageRepository messageRepository;
    private final CrmAuditEventRepository auditRepository;
    private final CrmAuditService auditService;

    private final boolean enabled;
    private final double bounceRateMax;
    private final double complaintRateMax;
    private final int minSample;
    private final double warnRatio;
    private final long cacheNanos;

    private volatile Cached cached;

    public CrmDeliverabilityGuard(CrmMessageRepository messageRepository, CrmAuditEventRepository auditRepository,
                                  CrmAuditService auditService,
                                  @Value("${app.crm.mail.guard.enabled:true}") boolean enabled,
                                  @Value("${app.crm.mail.guard.bounce-rate-max:0.03}") double bounceRateMax,
                                  @Value("${app.crm.mail.guard.complaint-rate-max:0.0005}") double complaintRateMax,
                                  @Value("${app.crm.mail.guard.min-sample:50}") int minSample,
                                  @Value("${app.crm.mail.guard.warn-ratio:0.6}") double warnRatio,
                                  @Value("${app.crm.mail.guard.cache-ms:60000}") long cacheMs) {
        this.messageRepository = messageRepository;
        this.auditRepository = auditRepository;
        this.auditService = auditService;
        this.enabled = enabled;
        this.bounceRateMax = bounceRateMax;
        this.complaintRateMax = complaintRateMax;
        this.minSample = minSample;
        this.warnRatio = warnRatio;
        this.cacheNanos = cacheMs * 1_000_000L;
    }

    public DeliverabilityHealth health() {
        Cached snapshot = cached;
        if (snapshot != null && System.nanoTime() < snapshot.expiresAtNanos()) return snapshot.health();
        DeliverabilityHealth fresh = compute(null);
        cached = new Cached(System.nanoTime() + cacheNanos, fresh);
        return fresh;
    }

    /**
     * Tính từ DB, không ghi vào bộ nhớ đệm.
     *
     * @param resumedAtOverride mốc mở lại để dùng thay cho mốc trong nhật ký; chỉ {@link #resume} truyền (lúc đó dòng nhật ký
     *                          vừa ghi chưa commit nên chưa đọc được)
     */
    private DeliverabilityHealth compute(LocalDateTime resumedAtOverride) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime resumedAt = resumedAtOverride != null ? resumedAtOverride
                : auditRepository.latestAt(CrmAuditService.GUARD_RESUME).orElse(null);
        LocalDateTime windowStart = now.minusDays(WINDOW_DAYS);
        LocalDateTime since = resumedAt != null && resumedAt.isAfter(windowStart) ? resumedAt : windowStart;

        var counts = messageRepository.windowCounts(since, SENT_FAMILY);
        long sent = counts.getSent();
        long bounced = counts.getHardBounced();
        long complained = counts.getComplained();
        double bounceRate = sent == 0 ? 0 : (double) bounced / sent;
        double complaintRate = sent == 0 ? 0 : (double) complained / sent;

        boolean enoughSample = sent >= minSample;
        boolean bounceOver = enoughSample && bounceRate > bounceRateMax;
        boolean complaintOver = enoughSample && complaintRate > complaintRateMax;
        boolean bounceNear = enoughSample && bounceRate > bounceRateMax * warnRatio;
        boolean complaintNear = enoughSample && complaintRate > complaintRateMax * warnRatio;

        boolean paused = enabled && (bounceOver || complaintOver);
        boolean warn = !paused && (bounceNear || complaintNear);
        String level = paused ? LEVEL_PAUSED : warn ? LEVEL_WARN : LEVEL_OK;
        // Lý do cũng được nêu ở mức WARN: người xem cần biết chỉ số nào đang tiến gần ngưỡng.
        boolean bounceFlag = paused ? bounceOver : bounceNear;
        boolean complaintFlag = paused ? complaintOver : complaintNear;
        String reason = level.equals(LEVEL_OK) ? null : bounceFlag && complaintFlag ? "BOUNCE_AND_COMPLAINT"
                : complaintFlag ? "COMPLAINT_RATE" : "BOUNCE_RATE";
        return new DeliverabilityHealth(sent, bounced, complained, bounceRate, complaintRate,
                bounceRateMax, complaintRateMax, paused, reason, level, WINDOW_DAYS, resumedAt);
    }

    /** Có được gửi thư chiến dịch lúc này không. */
    public boolean campaignSendingAllowed() {
        return !health().paused();
    }

    /**
     * Admin mở lại việc gửi chiến dịch sau khi đã tìm ra và xử lý nguyên nhân (ví dụ lọc danh sách xấu).
     *
     * <p>WHY bắt buộc lý do và chỉ cho mở khi đang bị dừng: đây là lần duy nhất con người ghi đè một biện pháp bảo vệ
     * tài khoản Resend, nên phải để lại dấu vết ai, khi nào, vì sao (cùng transaction, xem {@link CrmAuditService}).
     * Mở khi chưa bị dừng chỉ làm nhiễu nhật ký và xoá mất mẫu số đang tích luỹ.</p>
     */
    @Transactional
    public DeliverabilityHealth resume(Integer actorUserId, String reason) {
        String trimmed = reason == null ? "" : reason.trim();
        if (trimmed.length() < MIN_REASON_LENGTH) {
            throw new BusinessException("CRM_RESUME_REASON_REQUIRED",
                    "Cần ghi lý do mở lại gửi chiến dịch (ít nhất " + MIN_REASON_LENGTH + " ký tự)");
        }
        // Đọc số liệu mới, không dùng bản đã nhớ: quyết định mở lại phải dựa trên trạng thái hiện tại.
        DeliverabilityHealth before = compute(null);
        if (!before.paused()) {
            throw new BusinessException("CRM_NOT_PAUSED", "Chiến dịch không đang bị tạm dừng nên không cần mở lại");
        }
        auditService.record(CrmAuditService.GUARD_RESUME, actorUserId, null, null, Map.of(
                "reason", trimmed, "pausedBy", before.reason(),
                "sent", before.sent(), "bounced", before.bounced(), "complained", before.complained()));

        // WHY xoá bộ nhớ đệm SAU khi commit, và không ghi gì vào nó trong transaction: dòng nhật ký chỉ có hiệu lực khi
        // commit. Xoá/ghi đệm trước đó thì (a) nếu commit lỗi, node này vẫn nhớ "không dừng" tới 60 giây mà không có dấu
        // vết mở lại; (b) luồng outbox đọc xen giữa sẽ thấy DB chưa có dòng mở lại, tính ra PAUSED rồi nhớ kết quả đó,
        // và node vẫn dừng thêm tới 60 giây dù admin vừa mở xong.
        clearCacheAfterCommit();
        // Trả trạng thái SAU khi mở lại: cửa sổ bắt đầu từ bây giờ nên chưa có thư nào, mức OK.
        return compute(LocalDateTime.now());
    }

    private void clearCacheAfterCommit() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cached = null;
                }
            });
        } else {
            cached = null; // không có transaction (gọi trực tiếp, ví dụ test đơn vị): không có gì để chờ commit
        }
    }
}
