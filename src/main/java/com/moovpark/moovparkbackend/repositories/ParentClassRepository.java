package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ParentClass;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * ParentClassRepository — membership phụ huynh ↔ lớp.
 * <p>Dùng cho group chat lớp: ai là phụ huynh của lớp (để build danh sách thành
 * viên / kiểm tra quyền) và 1 phụ huynh đang theo những lớp nào.</p>
 */
@Repository
public interface ParentClassRepository extends JpaRepository<ParentClass, ParentClass.ParentClassId> {

    /** Phụ huynh đang theo (chưa rút) của 1 lớp. */
    List<ParentClass> findByClassIdAndIsWithdrawnFalse(int classId);

    /** Các lớp 1 phụ huynh đang theo (chưa rút). */
    List<ParentClass> findByParentIdAndIsWithdrawnFalse(int parentId);

    /** Guard: phụ huynh này có thuộc lớp (chưa rút) không. */
    boolean existsByParentIdAndClassIdAndIsWithdrawnFalse(int parentId, int classId);
}
