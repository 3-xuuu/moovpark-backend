package com.moovpark.moovparkbackend.config;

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
import org.springframework.web.client.RestTemplate;

/**
 * AppConfig — misc infrastructure beans.
 *
 * WHY RestTemplate @Bean:
 *   NotificationController cần RestTemplate để gọi OneSignal.
 *   Khai báo @Bean để Spring quản lý lifecycle và dễ mock trong test.
 */
@Configuration
@EnableAsync
@RequiredArgsConstructor
public class AppConfig {

    private final UserRepository userRepository;

    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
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

    @Bean
    public UserDetailsService userDetailsService() {
        return username -> userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService());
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
