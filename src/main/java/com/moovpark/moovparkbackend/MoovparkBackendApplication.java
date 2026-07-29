package com.moovpark.moovparkbackend;

import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableJpaAuditing
@EnableScheduling // bật @Scheduled cho cleanup job log IPN  (PaymentIpnLogCleanupJob)
public class MoovparkBackendApplication {

    public static void main(String[] args) {
        // Load .env into System properties so Spring can resolve ${VARIABLE}
        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        dotenv.entries().forEach(entry -> {
            if (System.getProperty(entry.getKey()) == null) {
                System.setProperty(entry.getKey(), entry.getValue());
            }
        });
        
        SpringApplication.run(MoovparkBackendApplication.class, args);
    }

}
