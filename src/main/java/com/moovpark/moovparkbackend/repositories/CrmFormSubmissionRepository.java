package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmFormSubmission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.Optional;

public interface CrmFormSubmissionRepository extends JpaRepository<CrmFormSubmission, Long> {

    Optional<CrmFormSubmission> findByFormIdAndIdempotencyKey(Integer formId, String idempotencyKey);

    long countByFormId(Integer formId);

    Optional<CrmFormSubmission> findByTicketToken(String ticketToken);

    /** Id khách của các vé ở một trạng thái, để gắn tag đi/vắng sau sự kiện. */
    @Query("SELECT s.contactId FROM CrmFormSubmission s WHERE s.formId = :formId AND s.status = :status")
    java.util.List<Integer> contactIdsByStatus(@Param("formId") Integer formId,
            @Param("status") com.moovpark.moovparkbackend.models.enums.CrmFormTicketStatus status);

    /**
     * Ghi mốc đã giao thư xác nhận cho hàng đợi gửi thư (gửi @Async nên đây là "đã giao đi", không phải "đã tới").
     * WHY REQUIRES_NEW: được gọi trong afterCommit, lúc giao dịch của người gọi đã commit xong nhưng vẫn còn gắn vào luồng.
     * Với REQUIRED, câu UPDATE nhập vào giao dịch đã xong đó và bị bỏ khi nhả kết nối, nên mốc không bao giờ được lưu.
     */
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE CrmFormSubmission s SET s.confirmationSentAt = :at WHERE s.id = :id")
    int markConfirmationSent(@org.springframework.data.repository.query.Param("id") Long id,
                             @org.springframework.data.repository.query.Param("at") java.time.LocalDateTime at);

    Optional<CrmFormSubmission> findByFormIdAndTicketCode(Integer formId, String ticketCode);

    boolean existsByFormIdAndTicketCode(Integer formId, String ticketCode);

    Optional<CrmFormSubmission> findFirstByFormIdAndContactIdAndStatusIn(Integer formId, Integer contactId,
            Collection<com.moovpark.moovparkbackend.models.enums.CrmFormTicketStatus> statuses);

    long countByFormIdAndStatusIn(Integer formId, Collection<com.moovpark.moovparkbackend.models.enums.CrmFormTicketStatus> statuses);

    long countByFormIdAndStatus(Integer formId, com.moovpark.moovparkbackend.models.enums.CrmFormTicketStatus status);

    java.util.List<CrmFormSubmission> findByFormIdAndStatusOrderBySubmittedAtAscIdAsc(Integer formId,
            com.moovpark.moovparkbackend.models.enums.CrmFormTicketStatus status, Pageable pageable);

    Page<CrmFormSubmission> findByFormIdAndStatus(Integer formId, com.moovpark.moovparkbackend.models.enums.CrmFormTicketStatus status, Pageable pageable);

    long countByFormIdAndContactIdIn(Integer formId, Collection<Integer> contactIds);

    Page<CrmFormSubmission> findByFormId(Integer formId, Pageable pageable);

    Page<CrmFormSubmission> findByFormIdAndContactIdIn(Integer formId, Collection<Integer> contactIds, Pageable pageable);

    java.util.List<CrmFormSubmission> findByContactIdOrderBySubmittedAt(Integer contactId);

    @Query("SELECT COUNT(s) > 0 FROM CrmFormSubmission s WHERE s.formId = :formId AND s.contactId = :contactId")
    boolean existsForContact(@Param("formId") Integer formId, @Param("contactId") Integer contactId);

    /** Form sự kiện mà khách này đang giữ chỗ (để đôn người chờ sau khi xoá GDPR giải phóng chỗ). */
    @Query("SELECT DISTINCT s.formId FROM CrmFormSubmission s WHERE s.contactId = :contactId AND s.status IN "
            + "(com.moovpark.moovparkbackend.models.enums.CrmFormTicketStatus.REGISTERED, com.moovpark.moovparkbackend.models.enums.CrmFormTicketStatus.ATTENDED)")
    java.util.List<Integer> seatedFormIds(@Param("contactId") Integer contactId);

    /**
     * GDPR: xoá nội dung câu trả lời của một khách; dòng vẫn còn để đếm số lượt. Vé còn hiệu lực bị huỷ và mất token, mã: vé
     * của người đã xoá không còn xem, huỷ hay check-in được. Mọi vế phải đọc giá trị CŨ của dòng nên viết trong một câu UPDATE.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE crm_form_submissions SET answers = '[]', utm = NULL, referrer = NULL, erased_at = now(),
                cancelled_at = CASE WHEN status IN ('REGISTERED', 'WAITLISTED', 'ATTENDED') THEN now() ELSE cancelled_at END,
                cancelled_by = CASE WHEN status IN ('REGISTERED', 'WAITLISTED', 'ATTENDED') THEN 'ERASE' ELSE cancelled_by END,
                status = CASE WHEN status IS NULL THEN NULL ELSE 'CANCELLED' END,
                ticket_token = NULL, ticket_code = NULL
            WHERE contact_id = :contactId
            """, nativeQuery = true)
    int eraseForContact(@Param("contactId") Integer contactId);
}
