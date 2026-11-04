package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CrmSequenceRepository extends JpaRepository<CrmSequence, Integer> {

    /**
     * Khoá chuỗi cho enroll/update/archive. Archive và enroll chạy tuần tự: không có lượt mới lọt vào sau khi archive
     * đã quét xong, và hai lần sửa cùng version không cùng lọt qua check.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM CrmSequence s WHERE s.id = :id")
    Optional<CrmSequence> lockById(@Param("id") Integer id);
}
