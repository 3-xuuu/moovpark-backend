package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.config.CacheConfig;
import com.moovpark.moovparkbackend.services.RevalidationService.TenantCacheInvalidationEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

/**
 * PublicTenantCacheEvictor — nuke Caffeine BE cache khi domain emit
 * {@link TenantCacheInvalidationEvent}.
 *
 * WHY piggyback Domain Event thay vì @CacheEvict trên từng write method?
 *   → Codebase đã có sẵn pattern Domain Event + AFTER_COMMIT cho FE webhook
 *     (RevalidationService). Tất cả write service quan trọng (Partner,
 *     CourseData, Event, TeacherManagement...) đều đã gọi
 *     revalidationService.invalidate(...). Tận dụng → chỉ cần thêm 1 listener,
 *     KHÔNG sửa 8 write service. DRY tuyệt đối.
 *
 * WHY tách listener riêng (không gộp vào RevalidationService.onTenantChanged)?
 *   → Single Responsibility: RevalidationService chỉ lo HTTP webhook ra Vercel.
 *     Cache evict là concern khác (in-process Caffeine). Tách → swap CacheManager
 *     không ảnh hưởng webhook, ngược lại tắt webhook không tắt evict.
 *
 * WHY AFTER_COMMIT (giống RevalidationService)?
 *   → Nếu transaction rollback → event không fire → cache giữ nguyên data đúng.
 *     Nếu evict trước commit → cache miss → next read query DB → đọc data CHƯA commit
 *     → load lại data CŨ trước transaction → cache lại data cũ → vĩnh viễn stale.
 *     AFTER_COMMIT đảm bảo evict chỉ chạy khi DB đã có data mới.
 *
 * WHY KHÔNG @Async (khác với RevalidationService.onTenantChanged)?
 *   → Webhook HTTP ~50-200ms, async để không block API response.
 *     Cache evict trên Caffeine in-memory ~µs, sync luôn — đơn giản, không tốn thread pool.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PublicTenantCacheEvictor {

    private final CacheManager cacheManager;

    private static final List<String> CACHE_NAMES = List.of(
            CacheConfig.PUBLIC_TENANT,
            CacheConfig.PUBLIC_COURSES,
            CacheConfig.PUBLIC_TEACHERS,
            CacheConfig.PUBLIC_LANDING
    );

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTenantChanged(TenantCacheInvalidationEvent event) {
        if (event.slug() == null || event.slug().isBlank()) return;
        evictBySlug(event.slug());
    }

    /**
     * Public method để admin tool/test gọi trực tiếp (vd: endpoint /admin/cache/evict).
     */
    public void evictBySlug(String slug) {
        if (slug == null || slug.isBlank()) return;
        String prefix = slug + ":";
        for (String cacheName : CACHE_NAMES) {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache == null) continue;
            // PUBLIC_TEACHERS dùng key = slug (không có lang) → match exact luôn.
            if (CacheConfig.PUBLIC_TEACHERS.equals(cacheName)) {
                cache.evictIfPresent(slug);
                continue;
            }
            // 3 cache còn lại dùng key "slug:lang" — iterate native cache để evict prefix.
            Object native_ = cache.getNativeCache();
            if (native_ instanceof com.github.benmanes.caffeine.cache.Cache<?, ?> caffeine) {
                caffeine.asMap().keySet().removeIf(k -> k instanceof String s && s.startsWith(prefix));
            }
        }
        log.debug("Evicted public tenant cache for slug={}", slug);
    }

    /** Last-resort: nuke toàn bộ. Dùng cho admin tool / tests. */
    public void evictAll() {
        for (String cacheName : CACHE_NAMES) {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) cache.clear();
        }
        log.info("Evicted ALL public tenant caches");
    }
}
