package com.moovpark.moovparkbackend.services.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
class PublicIntakeDeduplicationIT {

    @Autowired PublicIntakeDeduplicationService service;
    @Autowired JdbcTemplate jdbc;

    @Test
    void concurrentIdenticalClaimsAcceptExactlyOneRequest() throws Exception {
        String marker = "concurrent-" + System.nanoTime();
        String fingerprint = PublicIntakeDeduplicationService.fingerprint("contact", marker);
        jdbc.update("DELETE FROM public_intake_fingerprints WHERE fingerprint = ?", fingerprint);

        var pool = Executors.newFixedThreadPool(8);
        try {
            List<java.util.concurrent.Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                results.add(pool.submit(() -> service.claim("contact", Duration.ofHours(24), marker).accepted()));
            }

            int accepted = 0;
            for (var result : results) {
                if (result.get(10, TimeUnit.SECONDS)) accepted++;
            }
            assertEquals(1, accepted);
        } finally {
            pool.shutdownNow();
            jdbc.update("DELETE FROM public_intake_fingerprints WHERE fingerprint = ?", fingerprint);
        }
    }
}
