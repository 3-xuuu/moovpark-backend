package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.integration.resend.MailGateway.OutboundMail;
import com.moovpark.moovparkbackend.integration.resend.MailGatewayException;
import com.moovpark.moovparkbackend.models.CrmCampaign;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.repositories.CrmCampaignRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Xử lý hàng đợi gửi thư CRM (outbox). {@code CrmMessageService.queueOneToOne} và {@code CrmCampaignService.create}
 * chỉ GHI hàng QUEUED; class này mới gọi Resend, nên Resend chậm hay sập không làm treo màn hình của nhân viên.
 *
 * <p>Hai luồng, luồng ưu tiên chạy trước: (1) thư không thuộc chiến dịch ({@code campaign_id IS NULL}: thư 1-1, sau này
 * là chuỗi tự động) gửi ngay, không phải xếp sau cả nghìn thư chiến dịch; (2) thư chiến dịch đi theo
 * {@link CrmCampaignThrottle} (trần mỗi phút và mỗi ngày). Cầu dao deliverability chỉ chặn luồng (2).</p>
 *
 * <p>Không dùng {@code @Transactional} cho cả lần chạy: gọi HTTP bên trong transaction DB sẽ giữ kết nối DB suốt thời
 * gian chờ mạng. Mỗi bước DB dùng {@link TransactionTemplate} riêng, việc gọi Resend nằm ngoài transaction.</p>
 */
@Slf4j
@Service
public class CrmOutboxService {

    /** Thời gian "thuê" một thư khi bắt đầu gửi; quá hạn mà chưa xong (tiến trình chết) thì thư được lấy lại. */
    static final Duration LEASE = Duration.ofMinutes(5);
    private static final Duration BACKOFF_BASE = Duration.ofMinutes(1);
    private static final Duration BACKOFF_MAX = Duration.ofHours(1);
    private static final int ERROR_MAX = 500;

    /** Mã lý do thư FAILED (cột {@code crm_messages.failure_code}); {@code last_error} giữ câu chữ cho người đọc. */
    public enum FailureCode {
        /** Hết lượt thử vì lỗi tạm (mạng, 429, 5xx, lỗi không lường trước). */
        MAX_ATTEMPTS,
        /** Nhà cung cấp từ chối vĩnh viễn (sai khoá, domain chưa xác thực, địa chỉ không hợp lệ). */
        PROVIDER_REJECTED,
        CAMPAIGN_CANCELLED,
        /** Khách bị chặn (huỷ đăng ký với thư chiến dịch, bounce, báo spam) sau khi thư đã xếp hàng. */
        SUPPRESSED
    }

    /** Kết quả xử lý một thư, để vòng lặp biết khi nào nên dừng luồng chiến dịch. */
    private enum Outcome { SENT, SKIPPED, PROVIDER_TROUBLE }

    private final CrmContactService contactService;
    private final CrmMessageRepository messageRepository;
    private final CrmCampaignRepository campaignRepository;
    private final MailGateway mailGateway;
    private final UnsubscribeTokenService unsubscribeTokens;
    private final CrmDeliverabilityGuard deliverabilityGuard;
    private final CrmCampaignThrottle throttle;
    private final TransactionTemplate tx;

    private final String replyDomain;
    private final int batchSize;
    private final int maxAttempts;
    /**
     * Một lần chạy dừng sau chừng này thời gian dù còn việc (mặc định 45 giây). WHY: lần chạy giữ luồng gửi và một kết nối
     * DB (khoá advisory); nếu để chạy mãi, một hàng đợi dài sẽ chặn luôn lần chạy sau. Việc còn lại để tick kế tiếp làm.
     */
    private final Duration runBudget;
    private final CrmOneToOneEffects oneToOneEffects;
    private final com.moovpark.moovparkbackend.integration.zalo.ZaloGateway zaloGateway;
    private final int zaloWindowHours;

    public CrmOutboxService(CrmContactService contactService, CrmMessageRepository messageRepository,
                            CrmCampaignRepository campaignRepository, MailGateway mailGateway,
                            UnsubscribeTokenService unsubscribeTokens, CrmDeliverabilityGuard deliverabilityGuard,
                            CrmCampaignThrottle throttle, CrmOneToOneEffects oneToOneEffects, PlatformTransactionManager transactionManager,
                            com.moovpark.moovparkbackend.integration.zalo.ZaloGateway zaloGateway,
                            @Value("${app.crm.zalo.window-hours:48}") int zaloWindowHours,
                            @Value("${app.crm.mail.reply-domain}") String replyDomain,
                            @Value("${app.crm.mail.outbox-batch-size:20}") int batchSize,
                            @Value("${app.crm.mail.max-attempts:5}") int maxAttempts,
                            @Value("${app.crm.mail.outbox-run-budget-ms:45000}") long runBudgetMs) {
        this.contactService = contactService;
        this.oneToOneEffects = oneToOneEffects;
        this.zaloGateway = zaloGateway;
        this.zaloWindowHours = zaloWindowHours;
        this.messageRepository = messageRepository;
        this.campaignRepository = campaignRepository;
        this.mailGateway = mailGateway;
        this.unsubscribeTokens = unsubscribeTokens;
        this.deliverabilityGuard = deliverabilityGuard;
        this.throttle = throttle;
        this.tx = new TransactionTemplate(transactionManager);
        this.replyDomain = replyDomain;
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
        this.runBudget = Duration.ofMillis(runBudgetMs);
    }

    /** Gửi các thư đến hạn. Trả về số thư gửi thành công. Gọi bởi {@code CrmOutboxJob}; test gọi trực tiếp. */
    public int processOutbox() {
        long deadline = System.nanoTime() + runBudget.toNanos();

        tx.executeWithoutResult(s -> releaseExpiredLeases(LocalDateTime.now()));
        int sent = drainPriority(deadline);
        // Cầu dao: tỷ lệ bounce/khiếu nại cao thì CHỈ thư chiến dịch bị giữ lại; thư 1-1 vẫn đi bình thường.
        if (deliverabilityGuard.campaignSendingAllowed()) {
            sent += drainCampaigns(deadline);
        }
        // WHY ở đây chứ không ở API đọc như bản cũ: chiến dịch không ai mở xem thì sẽ kẹt mãi, và GET không nên ghi dữ liệu.
        tx.executeWithoutResult(s -> campaignRepository.completeFinished(LocalDateTime.now()));
        return sent;
    }

    private int drainPriority(long deadline) {
        Set<Integer> attempted = new HashSet<>();
        int sent = 0;
        while (System.nanoTime() < deadline) {
            List<Integer> due = notYetAttempted(
                    messageRepository.findDuePriorityIds(LocalDateTime.now(), PageRequest.of(0, batchSize)), attempted);
            if (due.isEmpty()) break;
            for (Integer id : due) {
                // Kiểm hạn TỪNG thư, không chỉ giữa các lô: Resend treo thì mỗi thư chờ tới 25 giây (5 kết nối + 20 đọc),
                // một lô 20 thư sẽ vượt hạn 45 giây hàng chục lần và giữ khoá advisory cùng kết nối DB suốt thời gian đó.
                if (System.nanoTime() >= deadline) return sent;
                Outcome outcome = sendGuarded(id);
                if (outcome == Outcome.SENT) sent++;
                // Nhà cung cấp đang lỗi thì thư sau cũng sẽ lỗi: dừng lượt này, các thư còn lại để tick sau (đã có hẹn thử lại).
                if (outcome == Outcome.PROVIDER_TROUBLE) return sent;
            }
        }
        return sent;
    }

    private int drainCampaigns(long deadline) {
        Set<Integer> attempted = new HashSet<>();
        int sent = 0;
        while (System.nanoTime() < deadline) {
            LocalDateTime now = LocalDateTime.now();
            int allowance = throttle.allowance(now);
            if (allowance <= 0) break;
            List<Integer> due = notYetAttempted(
                    messageRepository.findDueCampaignIds(now, PageRequest.of(0, Math.min(batchSize, allowance))), attempted);
            if (due.isEmpty()) break;

            tx.executeWithoutResult(s -> campaignRepository.markStarted(due, now));
            for (Integer id : due) {
                if (System.nanoTime() >= deadline) return sent; // xem giải thích ở drainPriority
                Outcome outcome = sendGuarded(id);
                if (outcome == Outcome.SENT) sent++;
                // Nhà cung cấp đang lỗi: dừng luồng chiến dịch tới tick sau. Nếu cứ duyệt tiếp, cả hàng nghìn thư sẽ
                // mỗi thư tốn một lượt thử trong vài giây và cùng chạm MAX_ATTEMPTS chỉ vì một sự cố vài phút.
                if (outcome == Outcome.PROVIDER_TROUBLE) return sent;
            }
        }
        return sent;
    }

    /**
     * Bỏ các id đã xử lý trong lần chạy này. WHY: nếu một thư không rời khỏi tập "đến hạn" sau khi xử lý (lỗi DB lúc
     * ghi kết quả chẳng hạn), vòng lặp sẽ lấy lại đúng thư đó mãi mãi.
     */
    private static List<Integer> notYetAttempted(List<Integer> ids, Set<Integer> attempted) {
        return ids.stream().filter(attempted::add).toList();
    }

    /** Một thư lỗi bất ngờ không được chặn các thư còn lại. */
    private Outcome sendGuarded(Integer id) {
        try {
            return sendOne(id);
        } catch (RuntimeException ex) {
            // Chỉ ghi tên lớp lỗi: thông điệp của Hibernate/JDBC có thể chứa giá trị cột như email người nhận.
            log.error("[CRM-MAIL] outbox: lỗi không lường trước ở thư {}: {}", id, ex.getClass().getSimpleName());
            log.debug("[CRM-MAIL] chi tiết lỗi thư {}", id, ex);
            return Outcome.SKIPPED;
        }
    }

    private Outcome sendOne(Integer id) {
        LocalDateTime now = LocalDateTime.now();
        // Bước 1 (transaction ngắn): giành quyền gửi. 0 dòng = node khác đã lấy thư này.
        Integer claimed = tx.execute(s -> messageRepository.claimForSending(id, now, now.plus(LEASE)));
        if (claimed == null || claimed == 0) return Outcome.SKIPPED;
        // Kênh Zalo đi đường riêng (gateway khác, không có tiêu đề/HTML); email giữ nguyên bên dưới.
        String channel = tx.execute(s -> messageRepository.findById(id).map(CrmMessage::getChannel).orElse("EMAIL"));
        if ("ZALO".equals(channel)) return sendZaloOne(id);

        try {
            // Bước 2 (transaction ngắn): đọc dữ liệu cần gửi và kiểm tra LẠI điều kiện gửi.
            Prepared prepared = tx.execute(s -> prepare(id));
            if (prepared == null) return Outcome.SKIPPED;

            // Bước 3 (không transaction): gọi Resend.
            MailGateway.SendResult result = mailGateway.send(prepared.mail());

            // Nếu bước ghi này lỗi sau khi thư đã đi, thư được thử lại; Idempotency-Key "crm-msg-<id>" của Resend (giữ
            // 24 giờ) làm lần gửi lại trả về cùng một thư thay vì tạo thư thứ hai.
            tx.executeWithoutResult(s -> markSent(id, result.providerId()));
            return Outcome.SENT;
        } catch (MailGatewayException ex) {
            recordFailure(id, ex.getMessage(), ex.isRetryable());
            return ex.isRetryable() ? Outcome.PROVIDER_TROUBLE : Outcome.SKIPPED;
        } catch (RuntimeException ex) {
            // Lỗi lạ (khách đã bị xoá, chiến dịch mất dòng, thiếu khoá huỷ đăng ký, NPE...) cũng phải đi qua đường lỗi để
            // thư không kẹt QUEUED mãi mà không bao giờ chạm MAX_ATTEMPTS. Không đưa ex.getMessage() vào last_error vì
            // có thể chứa PII.
            recordFailure(id, "Lỗi không lường trước: " + ex.getClass().getSimpleName(), true);
            log.debug("[CRM-MAIL] chi tiết lỗi thư {}", id, ex);
            // SKIPPED chứ không phải PROVIDER_TROUBLE: lỗi này gắn với MỘT thư (và Resend lỗi đã thành MailGatewayException ở
            // trên). Coi nó là sự cố nhà cung cấp thì mỗi thư hỏng dừng cả luồng chiến dịch một tick, và các thư lành
            // phía sau phải chờ qua từng thư hỏng.
            return Outcome.SKIPPED;
        }
    }

    private record Prepared(OutboundMail mail) {}

    /**
     * Trả null nếu thư không được gửi nữa (đã tự đánh dấu FAILED). WHY kiểm lại ngay trước khi gửi: giữa lúc xếp hàng
     * và lúc gửi, chiến dịch có thể bị huỷ, khách có thể huỷ đăng ký hay bị bounce. Người đã huỷ thì không bao giờ được
     * gửi tiếp (Gmail/Yahoo và NĐ 91/2020).
     */
    private Prepared prepare(Integer id) {
        CrmMessage m = messageRepository.findById(id).orElseThrow();
        if (m.getStatus() != CrmMessageStatus.QUEUED) return null;
        CrmContact c = contactService.require(m.getContactId());
        Map<String, String> headers = Map.of();
        if (c.getErasedAt() != null) {
            // Khách xoá dữ liệu (GDPR) giữa lúc xếp hàng và lúc gửi: không gửi, kể cả thư hẹn giờ còn sót.
            fail(m, FailureCode.SUPPRESSED, "Khách đã xoá dữ liệu theo yêu cầu");
            return null;
        }

        if (m.getCampaignId() != null) {
            CrmCampaign campaign = campaignRepository.findById(m.getCampaignId()).orElseThrow();
            if (campaign.getStatus() == CrmCampaignStatus.CANCELLED) {
                // Thư này được giành ngay trước lúc huỷ nên lệnh huỷ đã để yên; ta tự đóng nó ở đây.
                fail(m, FailureCode.CAMPAIGN_CANCELLED, "Chiến dịch đã bị huỷ");
                return null;
            }
            if (!c.canReceiveCampaign()) {
                fail(m, FailureCode.SUPPRESSED, "Khách đã huỷ đăng ký hoặc bị chặn trước khi gửi");
                return null;
            }
            // RFC 8058: nút "Huỷ đăng ký" một chạm của Gmail/Yahoo gọi POST vào đúng link này.
            headers = Map.of("List-Unsubscribe", "<" + unsubscribeTokens.url(c.getId(), m.getCampaignId()) + ">",
                    "List-Unsubscribe-Post", "List-Unsubscribe=One-Click");
        } else if (c.getBouncedAt() != null || c.getComplainedAt() != null) {
            // Thư 1-1 vẫn gửi được cho khách đã huỷ đăng ký marketing (do nhân viên chủ động viết), nhưng không gửi
            // tới địa chỉ đã bounce/báo spam: chỉ làm hỏng uy tín domain.
            fail(m, FailureCode.SUPPRESSED, "Địa chỉ email đã bị trả về hoặc báo spam trước khi gửi");
            return null;
        }
        if (m.getCampaignId() == null && m.getInReplyTo() != null) {
            // Thư 1-1 trả lời trong luồng: In-Reply-To và References để Gmail/Outlook gom đúng cuộc trò chuyện.
            Map<String, String> threading = new java.util.LinkedHashMap<>();
            threading.put("In-Reply-To", m.getInReplyTo());
            if (m.getReferencesHeader() != null) threading.put("References", m.getReferencesHeader());
            headers = threading;
        }
        return new Prepared(new OutboundMail("crm-msg-" + m.getId(), m.getFromAddress(), c.getEmail(),
                "r+" + m.getReplyToken() + "@" + replyDomain, m.getSubject(), m.getHtml(), m.getTextBody(),
                headers, Map.of("crm_message_id", String.valueOf(m.getId()))));
    }

    /** Gửi một tin Zalo đã giành được: kiểm lại điều kiện, gọi Zalo ngoài transaction, rồi ghi SENT. */
    private Outcome sendZaloOne(Integer id) {
        try {
            record ZaloPrepared(String zaloUserId, String text) {}
            ZaloPrepared prepared = tx.execute(s -> {
                CrmMessage m = messageRepository.findById(id).orElseThrow();
                if (m.getStatus() != CrmMessageStatus.QUEUED) return null;
                if (m.getProviderId() != null) {
                    // Tin đã được Zalo nhận ở lần trước nhưng lúc ghi SENT bị lỗi: chỉ ghi nốt, TUYỆT ĐỐI không gửi lại
                    // (Zalo không có khoá chống trùng, gửi lại là khách nhận hai tin).
                    markSent(id, m.getProviderId());
                    return null;
                }
                CrmContact c = contactService.require(m.getContactId());
                if (c.getErasedAt() != null || c.getZaloUserId() == null) {
                    fail(m, FailureCode.SUPPRESSED, "Khách đã xoá dữ liệu hoặc không còn liên kết Zalo");
                    return null;
                }
                LocalDateTime lastIn = messageRepository.lastZaloInboundAt(c.getId());
                if (lastIn == null || lastIn.isBefore(LocalDateTime.now().minusHours(zaloWindowHours))) {
                    // Cửa sổ có thể đóng giữa lúc xếp hàng (thư hẹn giờ): Zalo sẽ từ chối, nên đóng ngay thay vì gọi vô ích.
                    fail(m, FailureCode.SUPPRESSED, "Hết cửa sổ trả lời Zalo trước khi gửi");
                    return null;
                }
                return new ZaloPrepared(c.getZaloUserId(), m.getTextBody());
            });
            if (prepared == null) return Outcome.SKIPPED;
            var result = zaloGateway.sendText(prepared.zaloUserId(), prepared.text());
            String providerId = result.messageId() == null || result.messageId().isBlank() ? "zalo-sent" : result.messageId();
            // Ghi dấu "đã gửi" NGAY, độc lập với phần còn lại: nếu markSent bên dưới lỗi, lần sau thấy providerId và chỉ ghi nốt.
            tx.executeWithoutResult(s -> messageRepository.recordProviderId(id, providerId));
            try {
                tx.executeWithoutResult(s -> markSent(id, providerId));
            } catch (RuntimeException ex) {
                // Tin ĐÃ đi. Không đi qua recordFailure (thử lại = gửi lần hai); để QUEUED có providerId, lần chạy sau ghi nốt.
                log.error("[CRM-ZALO] tin {} đã gửi nhưng ghi trạng thái lỗi: {}", id, ex.getClass().getSimpleName());
            }
            return Outcome.SENT;
        } catch (com.moovpark.moovparkbackend.integration.zalo.ZaloGatewayException ex) {
            recordFailure(id, ex.getMessage(), ex.isRetryable());
            // SKIPPED chứ không phải PROVIDER_TROUBLE: recordFailure đã đặt backoff cho tin này; coi sự cố Zalo là sự cố nhà
            // cung cấp thì drainPriority dừng cả lượt và giữ lại mọi thư email đến hạn dù Resend vẫn khoẻ.
            return Outcome.SKIPPED;
        } catch (RuntimeException ex) {
            recordFailure(id, "Lỗi không lường trước: " + ex.getClass().getSimpleName(), true);
            log.debug("[CRM-ZALO] chi tiết lỗi tin {}", id, ex);
            return Outcome.SKIPPED;
        }
    }

    private void markSent(Integer id, String providerId) {
        CrmMessage m = messageRepository.findById(id).orElseThrow();
        m.setStatus(CrmMessageStatus.SENT);
        m.setProviderId(providerId);
        m.setSentAt(LocalDateTime.now());
        m.setNextAttemptAt(null);
        m.setClaimedAt(null);
        m.setLastError(null);
        messageRepository.save(m);
        oneToOneEffects.onSent(m);
    }

    private void recordFailure(Integer id, String error, boolean retryable) {
        tx.executeWithoutResult(s -> {
            CrmMessage m = messageRepository.findById(id).orElseThrow();
            boolean exhausted = m.getAttempts() >= maxAttempts;
            if (!retryable) {
                fail(m, FailureCode.PROVIDER_REJECTED, error);
            } else if (exhausted) {
                fail(m, FailureCode.MAX_ATTEMPTS, error);
            } else {
                m.setLastError(truncate(error));
                m.setClaimedAt(null);
                m.setNextAttemptAt(LocalDateTime.now().plus(backoff(m.getAttempts())));
                messageRepository.save(m);
            }
            log.warn("[CRM-MAIL] thư {} gửi lỗi (lần {}), {}", id, m.getAttempts(),
                    !retryable || exhausted ? "bỏ cuộc" : "sẽ thử lại");
        });
    }

    private void fail(CrmMessage m, FailureCode code, String error) {
        m.setStatus(CrmMessageStatus.FAILED);
        m.setFailedAt(LocalDateTime.now());
        m.setFailureCode(code.name());
        m.setLastError(truncate(error));
        m.setNextAttemptAt(null);
        m.setClaimedAt(null);
        messageRepository.save(m);
    }

    private void releaseExpiredLeases(LocalDateTime now) {
        LocalDateTime cutoff = now.minus(LEASE);
        int released = messageRepository.releaseExpiredLeases(cutoff, maxAttempts);
        int failed = messageRepository.failExpiredLeases(cutoff, maxAttempts, "Quá hạn gửi: tiến trình gửi bị ngắt giữa chừng");
        if (released + failed > 0) {
            log.warn("[CRM-MAIL] outbox: {} thư quá hạn thuê được nhả lại, {} thư hết lượt thử", released, failed);
        }
    }

    /** 1, 2, 4, 8 phút... tối đa 1 giờ. */
    static Duration backoff(int attempts) {
        long multiplier = 1L << Math.min(Math.max(attempts - 1, 0), 10);
        Duration d = BACKOFF_BASE.multipliedBy(multiplier);
        return d.compareTo(BACKOFF_MAX) > 0 ? BACKOFF_MAX : d;
    }

    private static String truncate(String s) {
        if (s == null) return null;
        return s.length() <= ERROR_MAX ? s : s.substring(0, ERROR_MAX);
    }
}
