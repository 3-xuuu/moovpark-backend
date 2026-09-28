package com.moovpark.moovparkbackend.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * CacheConfig — Caffeine in-memory cache cho public tenant endpoints.
 *
 * WHY Caffeine (vs Redis)?
 *   → Single instance MVP: latency ~µs (Redis ~ms), không cần extra infra.
 *     Khi scale-out multi-pod, swap sang Redis chỉ đổi CacheManager bean —
 *     contract @Cacheable giữ nguyên (Strategy Pattern qua Spring Cache abstraction).
 *
 * WHY TTL 5 phút (expireAfterWrite)?
 *   → Public tenant data (branding, programs, teachers, tickets) đổi infrequent.
 *     5 phút là balance giữa "fresh enough for marketing" và "đủ giảm tải DB".
 *     Là safety net: nếu admin update mà chưa wire @CacheEvict đầy đủ,
 *     visitor cũng chỉ thấy stale data tối đa 5 phút.
 *
 * WHY 3 cache khác nhau (không 1 cache chung)?
 *   → Tách boundary để evict granular: update Course chỉ evict PUBLIC_COURSES,
 *     không quật cả PUBLIC_TENANT (vốn chứa branding theme nặng resolve).
 *
 * WHY maximumSize giới hạn?
 *   → Tránh OOM khi nhiều slug/lang combination. 1000 entries × ~5KB DTO = 5MB,
 *     đủ cho ~500 tenant × 2 lang. Caffeine LRU tự evict entry cũ nhất.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    public static final String PUBLIC_TENANT = "publicTenant";
    public static final String PUBLIC_COURSES = "publicCourses";
    public static final String PUBLIC_TEACHERS = "publicTeachers";
    public static final String PUBLIC_LANDING = "publicLanding";
    public static final String VN_BANKS = "vnBanks";
    public static final String EXECUTIVE_BRANCH_MATRIX = "executiveBranchMatrix";

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager(
                PUBLIC_TENANT,
                PUBLIC_COURSES,
                PUBLIC_TEACHERS,
                PUBLIC_LANDING,
                EXECUTIVE_BRANCH_MATRIX
        );
        manager.setCaffeine(Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofMinutes(5))
                .maximumSize(1000)
                .recordStats());
        // WHY allowNullValues=false: tenant không tồn tại → throw 404, không cache null
        // (tránh attacker spam slug random làm cache fill).
        manager.setAllowNullValues(false);

        // WHY registerCustomCache thay vì @Bean CacheManager thứ 2?
        //   → @EnableCaching resolve @Cacheable qua "primary" CacheManager bean;
        //     2 bean CacheManager cùng lúc mà không đánh dấu @Primary sẽ
        //     NoUniqueBeanDefinitionException lúc Spring cố tự động wire. Đăng
        //     ký thêm 1 cache CÓ SPEC RIÊNG (TTL 24h khác 5' ở trên) vào CHUNG
        //     manager là cách Caffeine hỗ trợ sẵn cho đúng nhu cầu này.
        // WHY TTL 24h riêng cho VN_BANKS?
        //   → Dữ liệu external (VietQR API danh sách ngân hàng), không phải DB
        //     tự có — gần như không đổi trong ngày. TTL 5' như nhóm trên chỉ
        //     tốn thêm lệnh gọi mạng vô ích. Xem VnBankDirectoryService.
        manager.registerCustomCache(VN_BANKS, Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofHours(24))
                .maximumSize(1)
                .recordStats()
                .build());
        return manager;
    }
}
