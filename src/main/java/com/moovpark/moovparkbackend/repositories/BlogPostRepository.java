package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.BlogPost;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public interface BlogPostRepository extends JpaRepository<BlogPost, Integer> {

    /** Public: bai da publish cua 1 partner, moi nhat truoc (displayOrder roi publishedAt). */
    List<BlogPost> findByPartnerIdAndIsPublishedOrderByDisplayOrderAscPublishedAtDesc(
            Integer partnerId, Boolean isPublished);

    /** Admin: tat ca bai cua partner. */
    List<BlogPost> findByPartnerIdOrderByDisplayOrderAscCreatedAtDesc(Integer partnerId);

    Optional<BlogPost> findByPartnerIdAndSlug(Integer partnerId, String slug);

    boolean existsByPartnerIdAndSlug(Integer partnerId, String slug);

    // Partial i18n update — chi cham 1 cot, tranh race giua 3 listener thread
    // (title/excerpt/content). Xem FaqRepository de biet ly do clearAutomatically.
    @Modifying(clearAutomatically = true)
    @Query("UPDATE BlogPost b SET b.titleI18n = :i18n WHERE b.id = :id")
    int updateTitleI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE BlogPost b SET b.excerptI18n = :i18n WHERE b.id = :id")
    int updateExcerptI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE BlogPost b SET b.contentI18n = :i18n WHERE b.id = :id")
    int updateContentI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
