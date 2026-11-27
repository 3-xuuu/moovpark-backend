package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.SessionLedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SessionLedgerRepository extends JpaRepository<SessionLedgerEntry, Integer> {

    /** Include historical students/cards; current enrollment and card state must not rewrite earned revenue. */
    @Query("SELECT e FROM SessionLedgerEntry e WHERE e.classId=:classId AND e.createdAt<:until ORDER BY e.studentId,e.createdAt,e.id")
    List<SessionLedgerEntry> classHistoryBefore(@Param("classId") Integer classId,@Param("until") java.time.LocalDateTime until);

    /** Như {@link #classHistoryBefore} cho nhiều lớp một lượt: gom theo lớp rồi theo học viên để dựng báo cáo cả đơn vị. */
    @Query("SELECT e FROM SessionLedgerEntry e WHERE e.classId IN :classIds AND e.createdAt<:until ORDER BY e.classId,e.studentId,e.createdAt,e.id")
    List<SessionLedgerEntry> classesHistoryBefore(@Param("classIds") java.util.Collection<Integer> classIds,@Param("until") java.time.LocalDateTime until);

    List<SessionLedgerEntry> findByStudentIdAndClassIdOrderByCreatedAtAscIdAsc(Integer studentId, Integer classId);

    List<SessionLedgerEntry> findByStudentIdOrderByCreatedAtAscIdAsc(Integer studentId);

    /** Số dư của một thẻ. */
    @Query("SELECT COALESCE(SUM(e.quantity), 0) FROM SessionLedgerEntry e WHERE e.moovPassKeyId = :keyId")
    long balanceOfKey(@Param("keyId") Integer keyId);

    /** Học viên có được cấp buổi (mua / nhận chuyển) ở lớp này không — chỉ khi có mới áp giới hạn nợ buổi. */
    boolean existsByStudentIdAndClassIdAndEntryTypeIn(Integer studentId, Integer classId,
                                                      java.util.Collection<com.moovpark.moovparkbackend.models.enums.LedgerEntryType> types);

    /** Số dư của học viên ở một lớp, mọi thẻ cộng lại (kể cả bút toán không gắn thẻ). */
    @Query("SELECT COALESCE(SUM(e.quantity), 0) FROM SessionLedgerEntry e WHERE e.studentId = :studentId AND e.classId = :classId")
    long balanceOfEnrollment(@Param("studentId") Integer studentId, @Param("classId") Integer classId);

    /** Tổng buổi mua / nạp (PURCHASE) trên các thẻ, chỉ tính những nguồn có tiền đứng sau ({@code refType}). */
    @Query("""
            SELECT COALESCE(SUM(e.quantity), 0) FROM SessionLedgerEntry e
            WHERE e.moovPassKeyId IN :keyIds
              AND e.entryType = com.moovpark.moovparkbackend.models.enums.LedgerEntryType.PURCHASE
              AND e.refType IN :refTypes
            """)
    long purchasedSessions(@Param("keyIds") java.util.Collection<Integer> keyIds,
                           @Param("refTypes") java.util.Collection<String> refTypes);

    /** Số buổi học viên đã tiêu ở một lớp (dương). Dùng để biết "đã bắt đầu học chưa" khi rút lớp. */
    @Query("""
            SELECT COALESCE(-SUM(e.quantity), 0) FROM SessionLedgerEntry e
            WHERE e.studentId = :studentId AND e.classId = :classId
              AND e.entryType IN (com.moovpark.moovparkbackend.models.enums.LedgerEntryType.CONSUME,
                                  com.moovpark.moovparkbackend.models.enums.LedgerEntryType.CONSUME_REVERSAL,
                                  com.moovpark.moovparkbackend.models.enums.LedgerEntryType.ABSENCE_CHARGED)
            """)
    long consumedForEnrollment(@Param("studentId") Integer studentId, @Param("classId") Integer classId);

    /**
     * Số buổi đang bị tiêu cho một (học viên, buổi): tổng CONSUME + CONSUME_REVERSAL + ABSENCE_CHARGED. Âm hoặc 0;
     * -1 nghĩa là buổi này đã tiêu một buổi.
     */
    @Query("""
            SELECT COALESCE(SUM(e.quantity), 0) FROM SessionLedgerEntry e
            WHERE e.studentId = :studentId AND e.classScheduleId = :scheduleId
              AND e.entryType IN (com.moovpark.moovparkbackend.models.enums.LedgerEntryType.CONSUME,
                                  com.moovpark.moovparkbackend.models.enums.LedgerEntryType.CONSUME_REVERSAL,
                                  com.moovpark.moovparkbackend.models.enums.LedgerEntryType.ABSENCE_CHARGED)
            """)
    long consumedForSchedule(@Param("studentId") Integer studentId, @Param("scheduleId") Integer scheduleId);

    /**
     * Thẻ mà số dư ghi trên thẻ lệch tổng bút toán — job đối chiếu / test. Mỗi dòng [keyId, remaining_sessions, tổng].
     * Chỉ xét thẻ theo buổi đã có bút toán; thẻ chưa từng có bút toán không thuộc sổ.
     */
    @Query(value = """
            SELECT k.id, k.remaining_sessions, SUM(e.quantity)
            FROM moov_pass_keys k JOIN session_ledger e ON e.moov_pass_key_id = k.id
            WHERE k.pass_type = 3
            GROUP BY k.id, k.remaining_sessions
            HAVING k.remaining_sessions <> SUM(e.quantity)
            """, nativeQuery = true)
    List<Object[]> findKeysOutOfBalance();
}
