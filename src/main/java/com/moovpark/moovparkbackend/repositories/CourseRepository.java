package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Course;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CourseRepository extends JpaRepository<Course, Integer> {

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Course c SET c.titleI18n = :i18n WHERE c.id = :id")
    int updateTitleI18n(@Param("id") Integer id, @Param("i18n") java.util.Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Course c SET c.levelI18n = :i18n WHERE c.id = :id")
    int updateLevelI18n(@Param("id") Integer id, @Param("i18n") java.util.Map<String, String> i18n);

    @Query("SELECT c FROM Course c WHERE c.partnerId = :partnerId OR c.partner.parentId = :partnerId")
    List<Course> findByPartnerId(@Param("partnerId") Integer partnerId);
    List<Course> findByPartnerIdIn(List<Integer> partnerIds);

    List<Course> findByProgramId(Integer programId);

    /** Khoá còn lớp đang mở (chưa đóng) dùng không? Dùng để chặn xoá khoá đang dạy. */
    @Query("SELECT COUNT(c) > 0 FROM ClassEntity c WHERE c.courseId = :courseId AND c.closedAt IS NULL")
    boolean hasOpenClasses(@Param("courseId") Integer courseId);

    /** Số khoá theo chương trình — thay {@code findByProgramId(id).size()} trong vòng lặp: [programId, count]. */
    @org.springframework.data.jpa.repository.Query(
            "SELECT c.programId, COUNT(c) FROM Course c WHERE c.programId IN :ids GROUP BY c.programId")
    List<Object[]> countGroupedByProgramIdIn(
            @org.springframework.data.repository.query.Param("ids") java.util.Collection<Integer> ids);

    @Query("SELECT c FROM Course c WHERE c.programId = :programId AND (c.partnerId = :partnerId OR c.partner.parentId = :partnerId)")
    List<Course> findByPartnerIdAndProgramId(@Param("partnerId") Integer partnerId, @Param("programId") Integer programId);

    @Query("SELECT c FROM Course c WHERE c.programId = :programId AND (c.partnerId = :partnerId OR c.partner.parentId = :partnerId)")
    List<Course> findByProgramIdAndPartnerId(@Param("programId") Integer programId, @Param("partnerId") Integer partnerId);

    @Query("SELECT c FROM Course c WHERE c.id = :id AND (c.partnerId = :partnerId OR c.partner.parentId = :partnerId)")
    Optional<Course> findByIdAndPartnerId(@Param("id") Integer id, @Param("partnerId") Integer partnerId);

    // ── Membership THUẦN (KHÔNG cascade cha→con) — teacher scope {root ∪ zone-assigned} ──
    // findByPartnerIdIn đã có ở trên. Hai cái dưới cho list-by-program + detail.
    List<Course> findByProgramIdAndPartnerIdIn(Integer programId, List<Integer> partnerIds);
    Optional<Course> findByIdAndPartnerIdIn(Integer id, List<Integer> partnerIds);

    /**
     * Dem khoa hoc trong pham vi 1 tenant root (root + zone con) — quota enforcement.
     * Mirror scope cua findByPartnerId.
     */
    @Query("""
            SELECT COUNT(c) FROM Course c
            WHERE c.partnerId = :rootId
               OR c.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :rootId)
            """)
    long countByRootScope(@Param("rootId") Integer rootId);

    /**
     * Batch count courses cho nhieu partner trong 1 query (GROUP BY).
     *
     * WHY: Thay the loop N lan goi findByPartnerId(...).size() trong toSubPartnerBrief.
     *      Voi COMPLEX 10 zones: 10 query → 1 query.
     *
     * Return Object[]{partnerId, count}; service layer build Map<Integer, Long>.
     * Khong dung interface projection vi:
     *   - Project nho, native types (Integer, Long) du dung.
     *   - Tranh extra interface boilerplate cho mot use case.
     */
    // isVisible = true: caller duy nhat la SubPartnerBrief tren TRANG PUBLIC. Dem ca khoa
    // dang an se hien "12 khoa" trong khi khach bam vao chi thay 9.
    @Query("SELECT c.partnerId AS partnerId, COUNT(c) AS cnt FROM Course c " +
           "WHERE c.partnerId IN :partnerIds AND c.isVisible = true GROUP BY c.partnerId")
    List<Object[]> countGroupedByPartnerIdIn(@Param("partnerIds") List<Integer> partnerIds);
}
