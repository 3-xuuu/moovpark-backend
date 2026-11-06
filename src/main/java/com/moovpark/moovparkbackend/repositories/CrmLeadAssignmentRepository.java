package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmLeadAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CrmLeadAssignmentRepository extends JpaRepository<CrmLeadAssignment, Long>, JpaSpecificationExecutor<CrmLeadAssignment> {

    Optional<CrmLeadAssignment> findFirstByContactIdAndStatus(Integer contactId, String status);

    List<CrmLeadAssignment> findByToUserIdAndStatus(Integer toUserId, String status);

    List<CrmLeadAssignment> findByContactIdOrderByCreatedAtDescIdDesc(Integer contactId);

    /**
     * Người đã từ chối hoặc để quá hạn lead này TRONG CHUỖI HIỆN TẠI. Chuỗi bắt đầu ở lần gán {@code attempt = 1} gần nhất
     * (giám đốc giao lại, chuyển, hoặc chia lần đầu); từ chối từ chuỗi cũ không chặn người đó mãi mãi.
     */
    @Query("""
            SELECT DISTINCT a.toUserId FROM CrmLeadAssignment a
            WHERE a.contactId = :contactId AND a.status IN ('DECLINED', 'EXPIRED')
              AND a.createdAt >= (SELECT MAX(b.createdAt) FROM CrmLeadAssignment b WHERE b.contactId = :contactId AND b.attempt = 1)
            """)
    List<Integer> refusedBy(@Param("contactId") Integer contactId);

    /** Số lần đã tự chia cho khách này (mọi dòng ROUTING hoặc có từ chối/quá hạn): gốc của {@code attempt}. */
    long countByContactIdAndStatusIn(Integer contactId, Collection<String> statuses);

    /** Lần gán PENDING đã quá hạn, cũ nhất trước: job xử lý theo lô nhỏ. */
    @Query("SELECT a FROM CrmLeadAssignment a WHERE a.status = 'PENDING' AND a.expiresAt <= :now ORDER BY a.expiresAt, a.id")
    List<CrmLeadAssignment> findExpired(@Param("now") LocalDateTime now, org.springframework.data.domain.Pageable page);

    /**
     * Đổi PENDING → trạng thái mới chỉ khi dòng vẫn đang PENDING. So sánh và ghi là một câu UPDATE: hai người bấm cùng
     * lúc (hoặc job và người dùng) thì chỉ một bên thắng, bên kia nhận 0 dòng.
     */
    // KHÔNG clearAutomatically: người gọi còn giữ CrmContact đang được quản lý (ví dụ CrmRoutingService trong transaction tạo
    // khách); xoá persistence context sẽ làm entity đó rời quản lý và mất các sửa đổi chưa flush.
    @Modifying(flushAutomatically = true)
    @Query("UPDATE CrmLeadAssignment a SET a.status = :to, a.decidedAt = :now, a.decidedBy = :by, a.reasonCode = COALESCE(:code, a.reasonCode), a.reasonText = COALESCE(:text, a.reasonText) "
            + "WHERE a.id = :id AND a.status = 'PENDING'")
    int decideIfPending(@Param("id") Long id, @Param("to") String to, @Param("now") LocalDateTime now, @Param("by") Integer by,
                        @Param("code") String code, @Param("text") String text);
}
