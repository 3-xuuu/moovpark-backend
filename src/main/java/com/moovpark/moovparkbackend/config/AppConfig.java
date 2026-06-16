package com.moovpark.moovparkbackend.config;

import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * AppConfig — misc infrastructure beans.
 *
 * WHY RestTemplate @Bean:
 *   NotificationController cần RestTemplate để gọi OneSignal.
 *   Khai báo @Bean để Spring quản lý lifecycle và dễ mock trong test.
 *
 * WHY JdkClientHttpRequestFactory (khong dung default):
 *   Factory mac dinh (SimpleClientHttpRequestFactory → HttpURLConnection) KHONG
 *   ho tro HTTP PATCH → nem "Invalid HTTP method: PATCH". Vercel Edge Config API
 *   bat buoc PATCH → moi lan ghi map domain→slug fail. java.net.http.HttpClient
 *   (Java 11+) ho tro PATCH + HTTP/2, co san trong JDK 21, khong them dependency.
 *   Ap dung cho moi caller RestTemplate (OneSignal/Azure/Vercel...) — chi tot hon.
 */
@Configuration
@EnableAsync
@RequiredArgsConstructor
public class AppConfig {

    private final UserRepository userRepository;

    @Bean
    public RestTemplate restTemplate() {
        // JDK HttpClient factory → ho tro PATCH (Vercel Edge Config) + HTTP/2.
        return new RestTemplate(new JdkClientHttpRequestFactory());
    }

    /**
     * Thread pool danh rieng cho revalidation webhook FE.
     *
     * WHY tach pool rieng?
     *   → Pool default cua Spring (SimpleAsyncTaskExecutor) tao thread moi cho moi task,
     *     khong reuse → leak resource. Pool nay nho (2-4 thread) vi webhook fire-and-forget,
     *     latency Vercel ~50-200ms, du cho hang chuc admin update song song.
     *
     * WHY queue 50?
     *   → Burst protection: neu Vercel tam thoi cham, queue giu task thay vi reject.
     *     50 du cho moi peak admin → tac vu khac khong bi anh huong.
     */
    @Bean(name = "revalidateExecutor")
    public TaskExecutor revalidateExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("revalidate-");
        executor.initialize();
        return executor;
    }

    /**
     * Thread pool danh rieng cho translation listener (Azure auto-translate).
     *
     * WHY tach pool rieng?
     *   → SimpleAsyncTaskExecutor default cua Spring tao thread moi cho moi task,
     *     leak resource khi traffic burst. Pool nay co bound → chi co toi da
     *     8 task chay song song du admin spam save 100 lan.
     *   → Tach voi revalidate pool de translation cham (1-2s) khong an het slot
     *     cua webhook revalidate (50-200ms).
     *
     * WHY core=4, max=8, queue=200?
     *   → 1 admin save thuong fan-out 1-3 event (introduction + slogan + ...).
     *     5 admin save cung luc → 15 event → 8 thread du. Queue 200 hap thu
     *     burst trong khi Azure rate-limit (Azure Free F0 = 2M chars/month;
     *     Standard S1 unlimited rate). Task chay xong < 2s nen queue rarely sat.
     */
    @Bean(name = "translationExecutor")
    public TaskExecutor translationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("translate-");
        executor.initialize();
        return executor;
    }

    @Bean
    public UserDetailsService userDetailsService(InvestmentRepository investmentRepository) {
        return username -> {
            var user = userRepository.findByUsername(username);
            if (user.isPresent()) return user.get();
            
            var investor = investmentRepository.findByEmail(username);
            if (investor.isPresent()) {
                return org.springframework.security.core.userdetails.User.builder()
                        .username(investor.get().getEmail())
                        .password(investor.get().getPassword())
                        .roles("INVESTOR")
                        .build();
            }
            throw new UsernameNotFoundException("User not found: " + username);
        };
    }

    @Bean
    public AuthenticationProvider authenticationProvider(UserDetailsService userDetailsService) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config)
            throws Exception {
        return config.getAuthenticationManager();
    }

    /**
     * BCrypt strength = 12 (default 10).
     * WHY 12: Cân bằng security vs performance.
     *   Strength 10 ≈ 100ms, strength 12 ≈ 400ms — chấp nhận được cho login flow.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
