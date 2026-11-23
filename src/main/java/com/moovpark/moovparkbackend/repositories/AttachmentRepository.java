package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Attachment;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface AttachmentRepository extends JpaRepository<Attachment, Integer> {

    List<Attachment> findByAttachableTypeAndAttachableId(AttachableType attachableType, Integer attachableId);

    List<Attachment> findByAttachableType(AttachableType attachableType);

    /** Tra ngược đính kèm từ URL private (/api/files/private/{token}) để kiểm quyền người đọc. */
    List<Attachment> findByFileUrl(String fileUrl);

    /**
     * File đào tạo "bắt buộc đọc" — phục vụ onboarding gate.
     * Lọc ngôn ngữ làm ở service layer (partnerLang + 'all') để giữ query đơn giản.
     */
    List<Attachment> findByAttachableTypeAndMandatoryTrue(AttachableType attachableType);

    /**
     * Batch fetch attachments cho nhiều attachable IDs cùng type.
     *
     * <p><b>WHY:</b> Tránh N+1 query khi map list domain (vd: nhiều Lesson)
     * sang DTO có attachments. Caller collect IDs trước, gọi 1 lần duy nhất,
     * rồi groupBy {@code attachableId} ở service layer cho lookup O(1).</p>
     *
     * <p><b>WHY {@code Collection} thay vì {@code List}:</b> Caller có thể đã
     * gom IDs vào {@code Set} (distinct) — nhận Collection để không bắt
     * caller .toList() vô ích.</p>
     */
    List<Attachment> findByAttachableTypeAndAttachableIdIn(
            AttachableType attachableType,
            Collection<Integer> attachableIds);

    void deleteByAttachableTypeAndAttachableId(AttachableType attachableType, Integer attachableId);

    /** File bài học trong Chương trình đào tạo, tính chung root và chi nhánh. */
    @Query("""
            SELECT COALESCE(SUM(a.fileSize), 0)
            FROM Attachment a, Lesson l, Course c
            WHERE a.attachableType = :type
              AND a.fileSize IS NOT NULL
              AND a.attachableId = l.id
              AND l.courseId = c.id
              AND (c.partnerId = :rootId
                   OR c.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :rootId))
            """)
    long sumAcademicLessonBytesByRootScope(@Param("type") AttachableType type,
                                            @Param("rootId") Integer rootId);

    /** Ảnh/video/PDF trong các bài Academy nội bộ của tenant. */
    @Query("""
            SELECT COALESCE(SUM(a.fileSize), 0)
            FROM Attachment a, AcademyLesson l, AcademyModule m, AcademyCourse c
            WHERE a.attachableType = :type
              AND a.fileSize IS NOT NULL
              AND a.attachableId = l.id
              AND l.moduleId = m.id
              AND m.courseId = c.id
              AND (c.partnerId = :rootId
                   OR c.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :rootId))
            """)
    long sumTenantAcademyLessonBytesByRootScope(@Param("type") AttachableType type,
                                                 @Param("rootId") Integer rootId);
}
