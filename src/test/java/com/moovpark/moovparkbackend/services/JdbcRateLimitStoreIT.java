package com.moovpark.moovparkbackend.services;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class JdbcRateLimitStoreIT {

    @Autowired JdbcTemplate jdbc;

    @Test
    void concurrentHitsAreCountedExactlyOnceEach() throws Exception {
        var store = new JdbcRateLimitStore(jdbc);
        String key = "it-concurrent-" + System.nanoTime();
        var pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < 40; i++) results.add(pool.submit(() -> store.increment(key, Duration.ofMinutes(10))));

            Set<Integer> seen = new HashSet<>();
            for (var result : results) seen.add(result.get(15, TimeUnit.SECONDS));

            assertEquals(40, seen.size(), "every increment must see a distinct count");
            assertEquals(40, seen.stream().max(Integer::compare).orElseThrow());
        } finally {
            pool.shutdownNow();
            jdbc.update("DELETE FROM public_intake_rate_counters WHERE bucket = ?", JdbcRateLimitStore.hash(key));
        }
    }

    @Test
    void windowRestartsAfterItExpires() throws Exception {
        var store = new JdbcRateLimitStore(jdbc);
        String key = "it-window-" + System.nanoTime();
        try {
            assertEquals(1, store.increment(key, Duration.ofMillis(300)));
            assertEquals(2, store.increment(key, Duration.ofMillis(300)));

            Thread.sleep(450);

            assertEquals(1, store.increment(key, Duration.ofMillis(300)));
        } finally {
            jdbc.update("DELETE FROM public_intake_rate_counters WHERE bucket = ?", JdbcRateLimitStore.hash(key));
        }
    }

    @Test
    void storesOnlyAHashOfTheKey() {
        var store = new JdbcRateLimitStore(jdbc);
        String key = "form|203.0.113.77|moov-" + System.nanoTime();
        store.increment(key, Duration.ofMinutes(10));
        try {
            Integer rawRows = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM public_intake_rate_counters WHERE bucket LIKE '%203.0.113.77%'", Integer.class);
            assertEquals(0, rawRows);
        } finally {
            jdbc.update("DELETE FROM public_intake_rate_counters WHERE bucket = ?", JdbcRateLimitStore.hash(key));
        }
    }
}
