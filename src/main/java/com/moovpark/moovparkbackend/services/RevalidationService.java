package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * RevalidationService — goi webhook FE Vercel sau khi commit thay doi tenant data.
 *
 * Tai sao tach service rieng?
 *   → Side-effect HTTP khong duoc dinh vao @Transactional cua nghiep vu DB chinh.
 *     Neu webhook fail (vd: Vercel 5xx) ma chung transaction, se rollback toan bo
 *     update — nguoi dung mat data vi cache invalidation hong. Tach + AFTER_COMMIT
 *     dam bao DB-first, cache-second.
 *
 * Tai sao @Async + AFTER_COMMIT?
 *   → AFTER_COMMIT: chi goi khi DB commit thanh cong (tranh invalidate cache khi
 *     transaction rollback → cache se refetch ra data cu, sai gap doi).
 *   → @Async: response API khong cho HTTP tay 3 di Vercel (~50-200ms). Fire-and-forget
 *     trong thread pool rieng → API tra ve ngay, webhook chay nen.
 *
 * Tai sao Spring event thay vi goi truc tiep service?
 *   → Decouple: PartnerService khong can biet RevalidationService ton tai. Mai sau
 *     them CourseService, TeacherService publish cung event → khong sua infra.
 *     Day la chuan Domain Events pattern.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RevalidationService {

    private final RestTemplate restTemplate;
    private final ApplicationEventPublisher eventPublisher;
    private final PartnerRepository partnerRepository;

    /**
     * Helper de caller goi mot dong duy nhat: revalidationService.invalidate(slug).
     * Behind: publish event → @TransactionalEventListener bat AFTER_COMMIT → goi webhook.
     */
    public void invalidate(String slug) {
        if (slug == null || slug.isBlank()) return;
        eventPublisher.publishEvent(new TenantCacheInvalidationEvent(slug));
    }

    public void invalidate(String slug, List<String> extraTags) {
        if (slug == null || slug.isBlank()) return;
        eventPublisher.publishEvent(new TenantCacheInvalidationEvent(slug, extraTags));
    }

    /**
     * Tu partnerId → resolve slug cua tenant root (CENTER/COMPLEX) roi invalidate.
     *
     * WHY phai walk up?
     *   → Trong COMPLEX, courses/teachers/events co the thuoc sub-Partner (zone).
     *     Landing aggregate goi resolveTenantRoot(slug) → chi nhan slug cua tenant root.
     *     Neu invalidate slug cua sub-Partner → tag khong khop voi tag fetch (vi sub-Partner
     *     khong phai tenant root → khong co landing page rieng) → cache van stale.
     *     Phai dung slug cua parent (tenant root) thi tag moi match.
     *
     * WHY readonly = false?
     *   → Phuong thuc nay duoc goi tu trong @Transactional cua caller. JPA cung session,
     *     khong tao transaction moi (PROPAGATION_REQUIRED default).
     */
    public void invalidateByPartnerId(Integer partnerId, List<String> extraTags) {
        if (partnerId == null) return;
        Partner partner = partnerRepository.findById(partnerId).orElse(null);
        if (partner == null) return;

        String rootSlug = resolveTenantRootSlug(partner);
        if (rootSlug != null) invalidate(rootSlug, extraTags);
    }

    public void invalidateByPartnerId(Integer partnerId) {
        invalidateByPartnerId(partnerId, List.of());
    }

    /**
     * Hang doi slug cho lan xa cache gop. Set concurrent vi nhieu thread dich chay song song.
     */
    private final Set<String> pendingSlugs = ConcurrentHashMap.newKeySet();

    /**
     * Xa cache kieu GOP — danh cho nhung nguon ban ra hang loat, dien hinh la pipeline dich.
     *
     * <p>WHY khong dung thang {@link #invalidateByPartnerId}? Mot lan tenant bam Luu trang
     * landing sinh vai chuc su kien dich, moi su kien ghi mot field. Goi webhook cho tung
     * field la vai chuc HTTP request lien tiep toi Vercel cho cung MOT tenant — vo nghia vi
     * cache xa theo tag ca tenant, lan dau da du.</p>
     *
     * <p>WHY gom rồi xa SAU (trailing) chu khong phai chan bot (leading)? Chan bot se bo mat
     * lan xa cuoi cung — dung lan ma noi dung da day du. Gom lai roi xa mot lan o cuoi dam
     * bao trang thai cuoi cung luon duoc phan anh, doi lai tre toi da vai giay.</p>
     */
    public void invalidateByPartnerIdCoalesced(Integer partnerId) {
        if (partnerId == null) return;
        Partner partner = partnerRepository.findById(partnerId).orElse(null);
        if (partner == null) return;
        String rootSlug = resolveTenantRootSlug(partner);
        if (rootSlug != null && !rootSlug.isBlank()) {
            pendingSlugs.add(rootSlug);
        }
    }

    /**
     * Xa cac slug dang cho. Chay dinh ky thay vi ngay lap tuc de gom ca cum su kien dich
     * cua mot lan luu vao dung mot webhook.
     */
    @Scheduled(fixedDelayString = "${app.revalidate.coalesce-ms:5000}")
    public void flushPendingRevalidations() {
        if (pendingSlugs.isEmpty()) return;
        // Copy roi xoa ngay: su kien dich den trong luc dang gui se vao lo ke tiep,
        // khong bi nuot mat.
        List<String> slugs = List.copyOf(pendingSlugs);
        pendingSlugs.removeAll(slugs);
        for (String slug : slugs) {
            postRevalidate(slug, List.of());
        }
    }

    private String resolveTenantRootSlug(Partner partner) {
        // Neu chinh no la CENTER/COMPLEX → dung slug cua chinh no.
        if (partner.getType() == PartnerType.CENTER || partner.getType() == PartnerType.COMPLEX) {
            return partner.getSlug();
        }
        // Sub-Partner (PARTNER thuoc COMPLEX, hoac child cua CENTER) → walk len parent.
        if (partner.getParentId() != null) {
            Partner parent = partnerRepository.findById(partner.getParentId()).orElse(null);
            if (parent != null && (parent.getType() == PartnerType.CENTER
                    || parent.getType() == PartnerType.COMPLEX)) {
                return parent.getSlug();
            }
        }
        return null;
    }

    @Value("${app.revalidate.url:}")
    private String revalidateUrl;

    @Value("${app.revalidate.secret:}")
    private String revalidateSecret;

    @Value("${app.revalidate.enabled:false}")
    private boolean enabled;

    /**
     * Domain event publish khi tenant data (branding/courses/teachers/...) thay doi.
     * Slug la khoa phan vung cache → moi tenant 1 namespace tag.
     */
    public record TenantCacheInvalidationEvent(String slug, List<String> extraTags) {
        public TenantCacheInvalidationEvent(String slug) {
            this(slug, List.of());
        }
    }

    /**
     * Lang nghe event AFTER_COMMIT — DB phai commit xong moi xa cache. Neu rollback,
     * event nay khong fire (do co phase = AFTER_COMMIT), nen cache giu nguyen — dung.
     */
    @Async("revalidateExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTenantChanged(TenantCacheInvalidationEvent event) {
        if (event.slug() == null || event.slug().isBlank()) {
            log.warn("Revalidation event missing slug — skip");
            return;
        }
        // Cac guard con lai (enabled, URL/secret) nam trong postRevalidate — dung chung
        // voi duong gop de hai duong khong bao gio lech dieu kien.
        postRevalidate(event.slug(), event.extraTags());
    }

    /**
     * Goi webhook that su. Dung chung cho ca duong su kien (AFTER_COMMIT) va duong gop
     * (scheduled) — tranh viet lai logic gui o hai noi roi lech nhau.
     */
    private void postRevalidate(String slug, List<String> extraTags) {
        if (!enabled) {
            log.debug("Revalidation disabled — skip slug={}", slug);
            return;
        }
        if (slug == null || slug.isBlank()) return;
        if (revalidateUrl.isBlank() || revalidateSecret.isBlank()) {
            log.warn("Revalidation enabled but URL/secret not configured — skip");
            return;
        }

        // Default tag = "tenant:{slug}" + bat ky tag con FE da mark trong fetch.
        // Caller co the bo sung tag rieng (vd: "tenant:{slug}:courses") de invalidate hat min.
        List<String> tags = new java.util.ArrayList<>();
        tags.add("tenant:" + slug);
        if (extraTags != null) tags.addAll(extraTags);

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("x-revalidate-secret", revalidateSecret);

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(
                    Map.of("tags", tags), headers);

            restTemplate.postForEntity(revalidateUrl, request, Void.class);
            log.info("Revalidated FE cache for tags={}", tags);
        } catch (Exception ex) {
            // Khong throw — webhook fail khong duoc lam fail flow nghiep vu.
            // Worst case: cache stale toi 60s, sau do TTL tu refresh. Acceptable.
            log.error("Revalidation webhook failed for tags={}: {}", tags, ex.getMessage());
        }
    }

}
