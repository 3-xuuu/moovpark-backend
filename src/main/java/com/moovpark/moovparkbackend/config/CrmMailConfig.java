package com.moovpark.moovparkbackend.config;

import com.moovpark.moovparkbackend.services.crm.CrmBusinessCalendar;
import com.moovpark.moovparkbackend.services.crm.CrmMarkets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
@EnableConfigurationProperties(CrmProperties.class)
public class CrmMailConfig {

    /**
     * Một luồng riêng để gửi thư CRM.
     *
     * <p>WHY không chạy thẳng trên luồng {@code @Scheduled}: 47 job của app dùng chung một pool lập lịch (kích thước bằng
     * số CPU, do {@code @EnableWebSocketMessageBroker} dựng). Một lần gửi thư treo vài chục giây vì Resend chậm sẽ chiếm
     * một luồng của pool đó và làm các job khác trễ. Job CRM chỉ đẩy việc sang đây rồi trả luồng ngay.</p>
     *
     * <p>WHY không khai báo thêm bean {@code TaskScheduler}: sẽ làm scheduler mặc định của cả app thành mơ hồ. Một
     * {@code TaskExecutor} có tên thì an toàn (cùng mẫu với các executor trong {@code AppConfig}).</p>
     *
     * <p>Chỉ 1 luồng vì thứ tự và tốc độ gửi do {@code CrmCampaignThrottle} kiểm soát; thêm luồng chỉ làm vượt trần.
     * Hàng đợi 1 chỗ: job đã tự bỏ tick khi lần trước chưa xong nên hàng đợi gần như luôn trống.</p>
     */
    @Bean(name = "crmMailExecutor")
    public TaskExecutor crmMailExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(1);
        executor.setThreadNamePrefix("crm-mail-");
        // Tắt app giữa lúc đang gửi: đợi thư hiện tại xong để không bỏ lửng giữa "đã gọi Resend" và "ghi SENT".
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    /**
     * Executor riêng cho job nhận lead (Phase L). WHY không dùng chung {@code crmMailExecutor}: gửi thư có thể chiếm luồng
     * hàng chục giây khi Resend chậm, và hạn nhận lead không được trễ theo hàng đợi thư.
     */
    @Bean(name = "crmLeadExecutor")
    public TaskExecutor crmLeadExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        // 2 luồng: quét lead ngâm có thể kéo dài, không được làm job quá hạn (hạn nhận) phải xếp hàng sau nó. Mỗi job có cờ
        // running riêng nên vẫn không chồng lên chính nó.
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(2);
        executor.setThreadNamePrefix("crm-lead-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    /**
     * Executor riêng cho runner chuỗi (Phase 7). Tách khỏi nhận lead và gửi thư: runner giữ transaction ngắn nhưng có
     * thể chạy 100 lượt mỗi tick; xếp sau outbox sẽ làm việc của sales trễ.
     */
    @Bean(name = "crmSequenceExecutor")
    public TaskExecutor crmSequenceExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(1);
        executor.setThreadNamePrefix("crm-seq-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    /**
     * Executor riêng cho thông báo ngoài (Slack/Teams). Một luồng, hàng đợi nhỏ: webhook chậm không được giữ luồng request và
     * cũng không chen vào executor gửi thư/lead. Hàng đợi đầy thì bỏ thông báo ngoài, chuông trong app vẫn còn.
     */
    @Bean(name = "crmNotifyExecutor")
    public TaskExecutor crmNotifyExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(20);
        executor.setThreadNamePrefix("crm-notify-");
        // Hàng đợi đầy thì bỏ thông báo ngoài, không ném lỗi ngược vào request đã commit; chuông trong app vẫn còn.
        executor.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.DiscardPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(false);
        executor.initialize();
        return executor;
    }

    /**
     * Đồng hồ nghiệp vụ CRM: mọi "hôm nay"/năm của báo giá tính theo {@code app.crm.zone}, không theo múi giờ máy chủ.
     * Job chạy 01:15 VN không được coi là hôm trước chỉ vì server đang UTC.
     */
    @Bean
    public Clock crmClock(@Value("${app.crm.zone:Asia/Ho_Chi_Minh}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }

    @Bean
    public CrmMarkets crmMarkets(CrmProperties properties, Clock crmClock) {
        return new CrmMarkets(properties, crmClock);
    }

    /**
     * Lịch của nước mặc định. WHY vẫn là một bean riêng: throttle, nút Hiện và các job hiện có chỉ cần "hôm nay theo giờ
     * CRM" và không biết đến nước; chúng giữ nguyên, còn mọi hạn theo khách phải hỏi {@link CrmMarkets#calendarFor}.
     */
    @Bean
    public CrmBusinessCalendar crmBusinessCalendar(CrmMarkets markets) {
        return markets.defaultCalendar();
    }
}
