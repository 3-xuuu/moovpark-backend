package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.BlogPost;
import com.moovpark.moovparkbackend.repositories.BlogPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.BlogService;
import com.moovpark.moovparkbackend.services.RevalidationService;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * BlogServiceImpl — mirror {@link FaqServiceImpl}: gate COMPLEX khi ghi, clone-localize
 * khi doc cong khai, fanout dich title/excerpt/content qua TranslationListener.
 */
@Service
@RequiredArgsConstructor
public class BlogServiceImpl implements BlogService {

    private final BlogPostRepository blogPostRepository;
    private final PartnerRepository partnerRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TenantService tenantService;
    private final RevalidationService revalidationService;

    @Override
    @Transactional(readOnly = true)
    public List<BlogPost> getPublicPosts(Integer partnerId, String lang) {
        String targetLang = (lang == null || lang.isBlank()) ? LocalizationHelper.DEFAULT_LANG : lang;
        String sourceLang = resolveSourceLang(partnerId);
        return blogPostRepository
                .findByPartnerIdAndIsPublishedOrderByDisplayOrderAscPublishedAtDesc(partnerId, true)
                .stream()
                .map(b -> toLocalized(b, targetLang, sourceLang, false))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BlogPost getPublicPostBySlug(Integer partnerId, String slug, String lang) {
        String targetLang = (lang == null || lang.isBlank()) ? LocalizationHelper.DEFAULT_LANG : lang;
        String sourceLang = resolveSourceLang(partnerId);
        BlogPost b = blogPostRepository.findByPartnerIdAndSlug(partnerId, slug)
                .filter(p -> Boolean.TRUE.equals(p.getIsPublished()))
                .orElseThrow(() -> new ResourceNotFoundException("Blog post not found"));
        return toLocalized(b, targetLang, sourceLang, true);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BlogPost> getAdminPosts(Integer partnerId) {
        tenantService.assertCanManageTenantPage(partnerId);
        return blogPostRepository.findByPartnerIdOrderByDisplayOrderAscCreatedAtDesc(partnerId);
    }

    @Override
    @Transactional
    public BlogPost createPost(BlogPost post) {
        // Tenant-page gate: chi COMPLEX duoc dang blog len trang public.
        tenantService.assertCanManageTenantPage(post.getPartnerId());

        post.setSlug(ensureUniqueSlug(post.getPartnerId(), post.getSlug(), post.getTitle(), null));
        // Set publishedAt lan dau publish.
        if (Boolean.TRUE.equals(post.getIsPublished()) && post.getPublishedAt() == null) {
            post.setPublishedAt(LocalDateTime.now());
        }
        BlogPost saved = blogPostRepository.save(post);

        String srcLang = resolveSourceLang(saved.getPartnerId());
        publishTranslate(saved.getId(), "title", saved.getTitle(), srcLang, saved.getPartnerId());
        publishTranslate(saved.getId(), "excerpt", saved.getExcerpt(), srcLang, saved.getPartnerId());
        publishTranslate(saved.getId(), "content", saved.getContent(), srcLang, saved.getPartnerId());
        invalidateBlogCache(saved.getPartnerId());
        return saved;
    }

    @Override
    @Transactional
    public BlogPost updatePost(Integer id, BlogPost post) {
        BlogPost existing = blogPostRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Blog post not found"));
        tenantService.assertCanManageTenantPage(existing.getPartnerId());

        boolean titleChanged = changed(post.getTitle(), existing.getTitle());
        boolean excerptChanged = changed(post.getExcerpt(), existing.getExcerpt());
        boolean contentChanged = changed(post.getContent(), existing.getContent());

        if (post.getTitle() != null) existing.setTitle(post.getTitle());
        if (post.getExcerpt() != null) existing.setExcerpt(post.getExcerpt());
        if (post.getContent() != null) existing.setContent(post.getContent());
        if (post.getCoverImageUrl() != null) existing.setCoverImageUrl(post.getCoverImageUrl());
        if (post.getCategory() != null) existing.setCategory(post.getCategory());
        if (post.getDisplayOrder() != null) existing.setDisplayOrder(post.getDisplayOrder());
        if (post.getSlug() != null && !post.getSlug().isBlank()) {
            existing.setSlug(ensureUniqueSlug(existing.getPartnerId(), post.getSlug(), existing.getTitle(), id));
        }
        if (post.getIsPublished() != null) {
            // Lan dau bat publish → stamp publishedAt.
            if (Boolean.TRUE.equals(post.getIsPublished()) && existing.getPublishedAt() == null) {
                existing.setPublishedAt(LocalDateTime.now());
            }
            existing.setIsPublished(post.getIsPublished());
        }

        BlogPost saved = blogPostRepository.save(existing);
        String srcLang = resolveSourceLang(saved.getPartnerId());
        if (titleChanged) publishTranslate(saved.getId(), "title", saved.getTitle(), srcLang, saved.getPartnerId());
        if (excerptChanged) publishTranslate(saved.getId(), "excerpt", saved.getExcerpt(), srcLang, saved.getPartnerId());
        if (contentChanged) publishTranslate(saved.getId(), "content", saved.getContent(), srcLang, saved.getPartnerId());
        invalidateBlogCache(saved.getPartnerId());
        return saved;
    }

    @Override
    @Transactional
    public void deletePost(Integer id) {
        BlogPost existing = blogPostRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Blog post not found"));
        tenantService.assertCanManageTenantPage(existing.getPartnerId());
        blogPostRepository.delete(existing);
        invalidateBlogCache(existing.getPartnerId());
    }

    // ──────────────────── helpers ────────────────────

    /**
     * Xa cache FE sau khi ghi blog.
     *
     * WHY can ham nay: fetch blog o FE gan tag "tenant:{slug}" + "blog:{partnerId}".
     * Truoc day BlogServiceImpl khong he goi RevalidationService, nen bai viet sua
     * xong van phai cho het TTL 300s moi doi tren trang cong khai — nguoi dung tuong
     * la luu that bai. invalidateByPartnerId tu walk len tenant root de lay slug.
     *
     * Tag "blog:{partnerId}" dung partnerId GOC (khong walk len root) vi FE tag theo
     * dung partnerId ma no fetch.
     */
    private void invalidateBlogCache(Integer partnerId) {
        if (partnerId == null) return;
        revalidationService.invalidateByPartnerId(partnerId, List.of("blog:" + partnerId));
    }

    /**
     * Clone detached + localize. WHY clone (xem FaqServiceImpl): mutate entity
     * managed trong @Transactional → dirty-checking ghi de DB ban localized.
     * includeContent=false cho list → khong tra body nang.
     */
    private BlogPost toLocalized(BlogPost b, String targetLang, String sourceLang, boolean includeContent) {
        BlogPost dto = new BlogPost();
        dto.setId(b.getId());
        dto.setPartnerId(b.getPartnerId());
        dto.setSlug(b.getSlug());
        dto.setTitle(LocalizationHelper.pick(b.getTitleI18n(), b.getTitle(), targetLang, sourceLang));
        dto.setExcerpt(LocalizationHelper.pick(b.getExcerptI18n(), b.getExcerpt(), targetLang, sourceLang));
        if (includeContent) {
            dto.setContent(LocalizationHelper.pick(b.getContentI18n(), b.getContent(), targetLang, sourceLang));
        }
        dto.setCoverImageUrl(b.getCoverImageUrl());
        dto.setCategory(b.getCategory());
        dto.setDisplayOrder(b.getDisplayOrder());
        dto.setIsPublished(b.getIsPublished());
        dto.setPublishedAt(b.getPublishedAt());
        return dto;
    }

    private boolean changed(String incoming, String current) {
        return incoming != null && !incoming.isBlank() && !incoming.equals(current);
    }

    private String resolveSourceLang(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(p -> p.getSourceLang()).orElse(null);
    }

    private void publishTranslate(Integer postId, String field, String text, String sourceLang, Integer partnerId) {
        if (text == null || text.isBlank()) return;
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                "blog", postId, field, text, sourceLang, partnerId));
    }

    // --- slug ---

    private static final Pattern NON_SLUG = Pattern.compile("[^a-z0-9]+");

    /**
     * Sinh slug unique trong pham vi partner. Input blank → slugify tu title.
     * Trung → them hau to -2, -3... excludeId cho phep update giu slug cua chinh no.
     */
    private String ensureUniqueSlug(Integer partnerId, String rawSlug, String title, Integer excludeId) {
        String base = slugify((rawSlug != null && !rawSlug.isBlank()) ? rawSlug : title);
        if (base.isBlank()) base = "post";
        String candidate = base;
        int n = 2;
        while (true) {
            var found = blogPostRepository.findByPartnerIdAndSlug(partnerId, candidate);
            boolean taken = found.isPresent() && !found.get().getId().equals(excludeId);
            if (!taken) return candidate;
            candidate = base + "-" + n++;
        }
    }

    private String slugify(String input) {
        if (input == null) return "";
        String n = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT);
        return NON_SLUG.matcher(n).replaceAll("-").replaceAll("^-+|-+$", "");
    }
}
