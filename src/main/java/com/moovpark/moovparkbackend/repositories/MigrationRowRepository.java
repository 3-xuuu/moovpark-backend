package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MigrationRow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MigrationRowRepository extends JpaRepository<MigrationRow, Long> {

    Page<MigrationRow> findByJobIdAndPhaseOrderByIdAsc(Long jobId, MigrationRow.Phase phase, Pageable pageable);

    Page<MigrationRow> findByJobIdAndPhaseAndStatusOrderByIdAsc(Long jobId, MigrationRow.Phase phase,
                                                                MigrationRow.Status status, Pageable pageable);

    Page<MigrationRow> findByJobIdAndPhaseAndCodeOrderByIdAsc(Long jobId, MigrationRow.Phase phase, String code, Pageable pageable);

    Page<MigrationRow> findByJobIdAndPhaseAndStatusAndCodeOrderByIdAsc(Long jobId, MigrationRow.Phase phase,
                                                                       MigrationRow.Status status, String code, Pageable pageable);

    /** Dòng ghi trước khi có cột code (code NULL) — vẫn lọc/gom được dưới nhãn "chưa phân loại". */
    Page<MigrationRow> findByJobIdAndPhaseAndCodeIsNullOrderByIdAsc(Long jobId, MigrationRow.Phase phase, Pageable pageable);

    Page<MigrationRow> findByJobIdAndPhaseAndStatusAndCodeIsNullOrderByIdAsc(Long jobId, MigrationRow.Phase phase,
                                                                             MigrationRow.Status status, Pageable pageable);

    List<MigrationRow> findByJobIdAndPhaseOrderByIdAsc(Long jobId, MigrationRow.Phase phase);

    /** Mẫu vài dòng của một nhóm lỗi (hiện dưới "37 dòng thiếu SĐT phụ huynh"). */
    List<MigrationRow> findTop3ByJobIdAndPhaseAndStatusAndCodeAndEntityTypeOrderByIdAsc(
            Long jobId, MigrationRow.Phase phase, MigrationRow.Status status, String code, String entityType);

    List<MigrationRow> findTop3ByJobIdAndPhaseAndStatusAndCodeIsNullAndEntityTypeOrderByIdAsc(
            Long jobId, MigrationRow.Phase phase, MigrationRow.Status status, String entityType);

    long countByJobIdAndPhaseAndStatusAndCodeIn(Long jobId, MigrationRow.Phase phase, MigrationRow.Status status, java.util.Collection<String> codes);

    /** Gom theo nguyên nhân: (code, thực thể, số dòng), nhiều nhất trước. */
    @Query("SELECT r.code, r.entityType, COUNT(r) FROM MigrationRow r "
            + "WHERE r.jobId = :jobId AND r.phase = :phase AND r.status = :status "
            + "GROUP BY r.code, r.entityType ORDER BY COUNT(r) DESC, r.code ASC")
    List<Object[]> countByCodeAndEntity(@Param("jobId") Long jobId, @Param("phase") MigrationRow.Phase phase,
                                        @Param("status") MigrationRow.Status status);

    /** Bản ghi ĐÃ TẠO trong pha COMMIT, mới nhất trước → rollback đi ngược thứ tự tạo. */
    List<MigrationRow> findByJobIdAndPhaseAndStatusAndTargetIdIsNotNullOrderByIdDesc(
            Long jobId, MigrationRow.Phase phase, MigrationRow.Status status);

    List<MigrationRow> findByJobIdAndPhaseAndSheetAndRowNoOrderByIdAsc(Long jobId, MigrationRow.Phase phase, String sheet, int rowNo);

    /** Xoá kết quả cũ của MỘT dòng nguồn (trước khi ghi kết quả kiểm lại sau khi người dùng sửa). */
    @Modifying
    @Query("DELETE FROM MigrationRow r WHERE r.jobId = :jobId AND r.phase = :phase AND r.sheet = :sheet AND r.rowNo = :rowNo")
    int deleteSourceRow(@Param("jobId") Long jobId, @Param("phase") MigrationRow.Phase phase,
                        @Param("sheet") String sheet, @Param("rowNo") int rowNo);

    /** Xoá mọi kết quả của job (cả hai pha) — dùng khi xoá job nháp. */
    @Modifying
    @Query("DELETE FROM MigrationRow r WHERE r.jobId = :jobId")
    int deleteAllByJobId(@Param("jobId") Long jobId);

    @Modifying
    @Query("DELETE FROM MigrationRow r WHERE r.jobId = :jobId AND r.phase = :phase")
    int deleteByJobIdAndPhase(@Param("jobId") Long jobId, @Param("phase") MigrationRow.Phase phase);

    @Query("SELECT r.entityType, r.status, COUNT(r) FROM MigrationRow r WHERE r.jobId = :jobId AND r.phase = :phase GROUP BY r.entityType, r.status")
    List<Object[]> countByEntityAndStatus(@Param("jobId") Long jobId, @Param("phase") MigrationRow.Phase phase);
}
