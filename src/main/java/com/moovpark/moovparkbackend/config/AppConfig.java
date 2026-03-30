package com.moovpark.moovparkbackend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * AppConfig — misc infrastructure beans.
 *
 * WHY RestTemplate @Bean:
 *   NotificationController cần RestTemplate để gọi OneSignal.
 *   Khai báo @Bean để Spring quản lý lifecycle và dễ mock trong test.
 */
@Configuration
public class AppConfig {

    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}
