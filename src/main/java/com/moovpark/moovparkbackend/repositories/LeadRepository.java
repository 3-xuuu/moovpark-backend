package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface LeadRepository extends JpaRepository<Lead, Integer> {

    @Query("""
            SELECT COUNT(l) FROM Lead l
            WHERE (l.assignedPartnerId = :rootId OR l.assignedPartnerId IN
                  (SELECT p.id FROM Partner p WHERE p.parentId = :rootId))
              AND l.createdAt >= :from AND l.createdAt < :to
            """)
    long countCreatedInRoot(@Param("rootId") Integer rootId,
                            @Param("from") LocalDateTime from,
                            @Param("to") LocalDateTime to);

    /**
     * Toàn bộ lead của tenant (root + zone con) — chủ trường xem cả phòng.
     * Gom zone con giống {@code FranchiseInquiryRepository}.
     */
    @Query("""
            SELECT l FROM Lead l
            WHERE l.assignedPartnerId = :partnerId
               OR l.assignedPartnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)
            ORDER BY l.updatedAt DESC
            """)
    List<Lead> findAllByRootScope(@Param("partnerId") Integer partnerId);

    /** Lead của một SALES cụ thể (trong phạm vi tenant) — SALES chỉ thấy của mình. */
    @Query("""
            SELECT l FROM Lead l
            WHERE (l.assignedPartnerId = :partnerId
                   OR l.assignedPartnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND l.assignedStaffId = :staffId
            ORDER BY l.updatedAt DESC
            """)
    List<Lead> findAllByRootScopeAndStaff(@Param("partnerId") Integer partnerId,
                                          @Param("staffId") Integer staffId);

    /**
     * Lead CHƯA GÁN trong phạm vi tenant — nguồn cho cột "Chưa gán" ở kanban.
     *
     * <p>WHY: lead từ intake public có {@code assignedStaffId = null} nên không lọt
     * vào {@link #findAllByRootScopeAndStaff} → SALES không bao giờ thấy. Thiếu query
     * này thì lead public nằm chết chờ chủ trường gán tay.</p>
     */
    @Query("""
            SELECT l FROM Lead l
            WHERE (l.assignedPartnerId = :partnerId
                   OR l.assignedPartnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND l.assignedStaffId IS NULL
            ORDER BY l.createdAt DESC
            """)
    List<Lead> findUnassignedByRootScope(@Param("partnerId") Integer partnerId);

    /** Pool chưa gán của ĐÚNG một node — SALES root không được nhìn pool các branch con. */
    @Query("""
            SELECT l FROM Lead l
            WHERE l.assignedPartnerId = :partnerId
              AND l.assignedStaffId IS NULL
            ORDER BY l.createdAt DESC
            """)
    List<Lead> findUnassignedByAssignedPartnerId(@Param("partnerId") Integer partnerId);

    /**
     * Lead đến hạn liên hệ trong cả phạm vi tenant, tính cả lead đã quá hạn — chủ
     * sở hữu xem việc của cả phòng.
     *
     * <p>Loại WON/LOST: lead đã đóng thì lịch hẹn còn sót lại chỉ là rác. Sắp theo
     * hạn tăng dần → quá hạn lâu nhất nằm trên cùng.</p>
     *
     * <p>WHY hai method thay vì một {@code (:staffId IS NULL OR ...)}: PostgreSQL
     * không suy được kiểu của tham số bind đứng một mình trong {@code IS NULL} và
     * ném {@code could not determine data type of parameter}.</p>
     */
    @Query("""
            SELECT l FROM Lead l
            WHERE (l.assignedPartnerId = :partnerId
                   OR l.assignedPartnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND l.nextFollowUpAt IS NOT NULL
              AND l.nextFollowUpAt <= :until
              AND l.stage NOT IN (com.moovpark.moovparkbackend.models.enums.LeadStage.WON,
                                  com.moovpark.moovparkbackend.models.enums.LeadStage.LOST)
            ORDER BY l.nextFollowUpAt ASC
            """)
    List<Lead> findDueFollowUps(@Param("partnerId") Integer partnerId,
                                @Param("until") LocalDateTime until);

    /** Như trên nhưng chỉ lead của một staff — SALES không thấy việc của đồng nghiệp. */
    @Query("""
            SELECT l FROM Lead l
            WHERE (l.assignedPartnerId = :partnerId
                   OR l.assignedPartnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND l.assignedStaffId = :staffId
              AND l.nextFollowUpAt IS NOT NULL
              AND l.nextFollowUpAt <= :until
              AND l.stage NOT IN (com.moovpark.moovparkbackend.models.enums.LeadStage.WON,
                                  com.moovpark.moovparkbackend.models.enums.LeadStage.LOST)
            ORDER BY l.nextFollowUpAt ASC
            """)
    List<Lead> findDueFollowUpsForStaff(@Param("partnerId") Integer partnerId,
                                        @Param("staffId") Integer staffId,
                                        @Param("until") LocalDateTime until);

    /**
     * Lead NGUỘI: còn sống, KHÔNG ai hẹn liên hệ lại, và im lặng đã lâu.
     *
     * <p>Khác {@link #findDueFollowUps}: ở đó lead có hẹn và hẹn đã tới. Ở đây lead
     * rơi khỏi radar — không hẹn, không ai đụng tới. Đó mới là cách phễu chảy máu:
     * không phải vì SALES lỡ hẹn, mà vì chẳng ai từng đặt hẹn.</p>
     *
     * <p>{@code COALESCE(lastActivityAt, createdAt)} — lead chưa từng được chăm sóc
     * thì tính tuổi từ lúc vào phễu, nếu không nó vĩnh viễn không nguội.</p>
     */
    @Query("""
            SELECT l FROM Lead l
            WHERE (l.assignedPartnerId = :partnerId
                   OR l.assignedPartnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND l.nextFollowUpAt IS NULL
              AND COALESCE(l.lastActivityAt, l.createdAt) < :since
              AND l.stage NOT IN (com.moovpark.moovparkbackend.models.enums.LeadStage.WON,
                                  com.moovpark.moovparkbackend.models.enums.LeadStage.LOST)
            ORDER BY COALESCE(l.lastActivityAt, l.createdAt) ASC
            """)
    List<Lead> findStaleLeads(@Param("partnerId") Integer partnerId,
                              @Param("since") LocalDateTime since);

    /** Như trên nhưng chỉ lead của một staff. Xem ghi chú kiểu tham số ở {@link #findDueFollowUps}. */
    @Query("""
            SELECT l FROM Lead l
            WHERE (l.assignedPartnerId = :partnerId
                   OR l.assignedPartnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND l.assignedStaffId = :staffId
              AND l.nextFollowUpAt IS NULL
              AND COALESCE(l.lastActivityAt, l.createdAt) < :since
              AND l.stage NOT IN (com.moovpark.moovparkbackend.models.enums.LeadStage.WON,
                                  com.moovpark.moovparkbackend.models.enums.LeadStage.LOST)
            ORDER BY COALESCE(l.lastActivityAt, l.createdAt) ASC
            """)
    List<Lead> findStaleLeadsForStaff(@Param("partnerId") Integer partnerId,
                                      @Param("staffId") Integer staffId,
                                      @Param("since") LocalDateTime since);

    /**
     * Lead khác của cùng một phụ huynh, khớp theo email HOẶC số điện thoại.
     *
     * <p>Một phụ huynh hỏi hai lần cách nhau ba tháng sẽ tạo hai lead. SALES cần thấy
     * lần trước đã tư vấn gì rồi, kẻo hỏi lại từ đầu.</p>
     *
     * <p>Cả hai khoá đều nullable trên {@link Lead}, nên phải chặn NULL tường minh —
     * `NULL = NULL` là UNKNOWN chứ không phải true, nhưng để hở thì một lead thiếu cả
     * hai trường sẽ khớp với mọi lead khác cũng thiếu.</p>
     */
    @Query("""
            SELECT l FROM Lead l
            WHERE (l.assignedPartnerId = :partnerId
                   OR l.assignedPartnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND l.id <> :excludeLeadId
              AND ((:emailHash <> '' AND (l.parentEmailHash = :emailHash OR LOWER(l.parentEmail) = LOWER(:email)))
                OR (:phoneHash <> '' AND (l.parentPhoneHash = :phoneHash OR l.parentPhone = :phone)))
            ORDER BY l.createdAt DESC
            """)
    List<Lead> findSiblingLeadsByHash(@Param("partnerId") Integer partnerId,
                                      @Param("excludeLeadId") Integer excludeLeadId,
                                      @Param("email") String email,
                                      @Param("emailHash") String emailHash,
                                      @Param("phone") String phone,
                                      @Param("phoneHash") String phoneHash);

    /**
     * parentEmail/parentPhone da MA HOA -> so qua hash (ve plain giu cho row cu chua
     * backfill, xem UserRepository). Giu chu ky cu cho caller.
     */
    default List<Lead> findSiblingLeads(Integer partnerId, Integer excludeLeadId, String email, String phone) {
        return findSiblingLeadsByHash(partnerId, excludeLeadId,
                email == null ? "" : email, com.moovpark.moovparkbackend.utils.IdentityBlindIndex.searchHashOrEmpty(email),
                phone == null ? "" : phone, com.moovpark.moovparkbackend.utils.PhoneBlindIndex.hashOrEmpty(phone));
    }

    @Query("""
            SELECT l FROM Lead l
            WHERE l.assignedPartnerId = :partnerId
              AND l.id <> :excludeLeadId
              AND ((:emailHash <> '' AND (l.parentEmailHash = :emailHash OR LOWER(l.parentEmail) = LOWER(:email)))
                OR (:phoneHash <> '' AND (l.parentPhoneHash = :phoneHash OR l.parentPhone = :phone)))
            ORDER BY l.createdAt DESC
            """)
    List<Lead> findSiblingLeadsAtNodeByHash(@Param("partnerId") Integer partnerId,
                                            @Param("excludeLeadId") Integer excludeLeadId,
                                            @Param("email") String email,
                                            @Param("emailHash") String emailHash,
                                            @Param("phone") String phone,
                                            @Param("phoneHash") String phoneHash);

    default List<Lead> findSiblingLeadsAtNode(Integer partnerId, Integer excludeLeadId, String email, String phone) {
        return findSiblingLeadsAtNodeByHash(partnerId, excludeLeadId,
                email == null ? "" : email, com.moovpark.moovparkbackend.utils.IdentityBlindIndex.searchHashOrEmpty(email),
                phone == null ? "" : phone, com.moovpark.moovparkbackend.utils.PhoneBlindIndex.hashOrEmpty(phone));
    }

    /** Đếm theo stage cho 1 SALES — nguồn convert-rate KPI (Phase 3). */
    long countByAssignedStaffIdAndStage(Integer assignedStaffId, LeadStage stage);

    /**
     * Nhận một lead CHƯA GÁN. Trả về số dòng đã đổi: {@code 1} = nhận được,
     * {@code 0} = người khác vừa nhận trước.
     *
     * <p>WHY một câu UPDATE có điều kiện, thay vì đọc-rồi-kiểm-rồi-ghi: hai SALES bấm
     * "Nhận lead" cùng lúc thì cả hai đều đọc thấy {@code NULL}, cả hai đều đi qua phép
     * kiểm trong Java, và cả hai đều ghi. Người ghi sau đè lên người ghi trước, nhưng
     * CẢ HAI đều nhận 200 và tin lead là của mình — rồi cùng gọi cho một phụ huynh.
     * Chỉ database mới phân xử được cuộc đua này: {@code WHERE assigned_staff_id IS
     * NULL} khoá dòng, nên đúng một câu UPDATE thấy điều kiện còn đúng.</p>
     */
    /*
     * clearAutomatically: câu UPDATE đi thẳng xuống DB, không qua persistence context.
     * Không dọn context thì `findById` ngay sau đó trả về thực thể cũ trong cache cấp
     * một — vẫn mang `assignedStaffId = null` — và response nói lead chưa ai nhận.
     * flushAutomatically: đẩy mọi thay đổi đang chờ xuống trước, kẻo chúng ghi đè lại
     * sau khi UPDATE chạy.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Lead l SET l.assignedStaffId = :staffId
            WHERE l.id = :leadId
              AND l.assignedPartnerId = :partnerId
              AND l.assignedStaffId IS NULL
            """)
    int claimIfUnassigned(@Param("leadId") Integer leadId,
                          @Param("staffId") Integer staffId,
                          @Param("partnerId") Integer partnerId);
}
